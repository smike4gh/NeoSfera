package com.example.taskmanager.config;

import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Priority;
import com.example.taskmanager.model.Role;
import com.example.taskmanager.model.Task;
import com.example.taskmanager.model.TaskComment;
import com.example.taskmanager.model.TaskStatus;
import com.example.taskmanager.repository.AppUserRepository;
import com.example.taskmanager.repository.TaskCommentRepository;
import com.example.taskmanager.repository.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private static final String MANAGER_PASSWORD = "Manager2026!";
    private static final String EXECUTOR_PASSWORD = "Exec2026!";

    private final TaskRepository taskRepository;
    private final AppUserRepository userRepository;
    private final TaskCommentRepository commentRepository;
    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.username:admin}")
    private String adminUsername;

    @Value("${app.admin.password:}")
    private String adminPassword;

    public DataInitializer(TaskRepository taskRepository, AppUserRepository userRepository,
                           TaskCommentRepository commentRepository, JdbcTemplate jdbcTemplate,
                           PasswordEncoder passwordEncoder) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.commentRepository = commentRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        ensureTaskNumberIdentity();
        AppUser admin = userRepository.findByUsername(adminUsername).orElse(null);
        if (admin == null) {
            String password = adminPassword == null || adminPassword.isBlank()
                    ? randomPassword()
                    : adminPassword;
            admin = new AppUser(adminUsername, passwordEncoder.encode(password), Role.ADMIN);
            admin.setFullName("Администратор Системы");
            admin.setEmail("admin@neosfera.ru");
            admin.setStream("Управление");
            admin = userRepository.save(admin);
            log.info("Создан пользователь '{}'", adminUsername);
            if (adminPassword == null || adminPassword.isBlank()) {
                log.info("Сгенерированный пароль администратора: {}", password);
            }
        }
        // Backfill profile fields for the account created by an older version of the app.
        if (admin.getFullName() == null || admin.getRole() == null) {
            if (admin.getFullName() == null) admin.setFullName("Администратор Системы");
            if (admin.getEmail() == null) admin.setEmail("admin@neosfera.ru");
            if (admin.getStream() == null) admin.setStream("Управление");
            if (admin.getRole() == null) admin.setRole(Role.ADMIN);
            admin = userRepository.save(admin);
        }

        AppUser manager = ensureUser("manager", MANAGER_PASSWORD, Role.MANAGER,
                "Петров Пётр Петрович", "manager@neosfera.ru", "Продажи");
        AppUser executor1 = ensureUser("executor1", EXECUTOR_PASSWORD, Role.EXECUTOR,
                "Иванов Иван Иванович", "executor1@neosfera.ru", "Продажи");
        AppUser executor2 = ensureUser("executor2", EXECUTOR_PASSWORD, Role.EXECUTOR,
                "Сидорова Анна Сергеевна", "executor2@neosfera.ru", "Маркетинг");

        if (taskRepository.count() == 0) {
            saveTask("Подготовить квартальный отчёт",
                    "Свести цифры по продажам и отправить на согласование",
                    Priority.HIGH, LocalDate.now().plusDays(2), TaskStatus.ASSIGNED, admin, executor1, null);
            saveTask("Позвонить в сервисный центр", "Записаться на замену масла",
                    Priority.MEDIUM, LocalDate.now().plusDays(5), TaskStatus.ASSIGNED, admin, executor1, null);
            saveTask("Купить подарок Антону", "54 года, что-нибудь из инструментов",
                    Priority.HIGH, LocalDate.now().minusDays(1), TaskStatus.ASSIGNED, admin, executor2, null);
            saveTask("Разобрать почту", null, Priority.LOW, null, TaskStatus.DONE, admin, executor1, null);
            log.info("База задач пуста — добавлены демо-задачи");
        }

        // Backfill assignee/author for tasks created before these fields existed.
        List<Task> tasks = taskRepository.findAll();
        for (Task t : tasks) {
            boolean changed = false;
            if (t.getAssignee() == null) {
                t.setAssignee(executor1);
                changed = true;
            }
            if (t.getCreatedBy() == null) {
                t.setCreatedBy(admin);
                changed = true;
            }
            if (changed) {
                taskRepository.save(t);
            }
        }

        boolean hasChild = tasks.stream().anyMatch(t -> t.getParent() != null);
        if (!hasChild && !tasks.isEmpty()) {
            Task parent = tasks.stream().min(Comparator.comparing(Task::getId)).orElse(null);
            if (parent != null) {
                saveTask("Собрать цифры по регионам", "Дочерняя задача: детализация для отчёта",
                        Priority.MEDIUM, LocalDate.now().plusDays(3), TaskStatus.ASSIGNED, manager, executor1, parent);
                log.info("Добавлена демо-подзадача руководителя");
            }
        }

        if (commentRepository.count() == 0 && !taskRepository.findAll().isEmpty()) {
            Task parent = taskRepository.findAll().stream()
                    .min(Comparator.comparing(Task::getId)).orElse(null);
            if (parent != null) {
                commentRepository.save(new TaskComment(parent, manager,
                        "Взял в работу, разбил на подзадачи."));
                commentRepository.save(new TaskComment(parent, executor1,
                        "Цифры по регионам запросил, жду ответа."));
                log.info("Добавлены демо-комментарии");
            }
        }
    }

    /**
     * Older builds created tasks.task_number as a plain NOT NULL column (Hibernate cannot
     * generate identity for a non-@Id field), so inserts failed on fresh databases.
     * If the column exists without identity, turn it into an identity column in place.
     */
    private void ensureTaskNumberIdentity() {
        try {
            jdbcTemplate.execute("""
                    DO $$
                    BEGIN
                        IF EXISTS (SELECT 1 FROM information_schema.columns
                                   WHERE table_schema = current_schema() AND table_name = 'tasks'
                                     AND column_name = 'task_number')
                           AND NOT EXISTS (SELECT 1 FROM information_schema.columns
                                   WHERE table_schema = current_schema() AND table_name = 'tasks'
                                     AND column_name = 'task_number' AND is_identity = 'YES')
                        THEN
                            ALTER TABLE tasks ALTER COLUMN task_number ADD GENERATED BY DEFAULT AS IDENTITY;
                        END IF;
                    END $$;
                    """);
        } catch (Exception e) {
            log.warn("Не удалось включить автоинкремент task_number: {}", e.getMessage());
        }
    }

    private AppUser ensureUser(String username, String rawPassword, Role role,
                               String fullName, String email, String stream) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            AppUser u = new AppUser(username, passwordEncoder.encode(rawPassword), role);
            u.setFullName(fullName);
            u.setEmail(email);
            u.setStream(stream);
            log.info("Создан демо-пользователь '{}' ({})", username, role.getLabel());
            return userRepository.save(u);
        });
    }

    private void saveTask(String title, String description, Priority priority, LocalDate dueDate,
                          TaskStatus status, AppUser creator, AppUser assignee, Task parent) {
        Task t = new Task(null, title, description, priority, dueDate, status);
        t.setCreatedBy(creator);
        t.setAssignee(assignee);
        t.setParent(parent);
        taskRepository.save(t);
    }

    private static String randomPassword() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
        StringBuilder sb = new StringBuilder();
        SecureRandom rnd = new SecureRandom();
        for (int i = 0; i < 16; i++) {
            sb.append(chars.charAt(rnd.nextInt(chars.length())));
        }
        return sb.toString();
    }
}
