package com.example.taskmanager.config;

import com.example.taskmanager.model.AppRole;
import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Cluster;
import com.example.taskmanager.model.Division;
import com.example.taskmanager.model.Priority;
import com.example.taskmanager.model.Role;
import com.example.taskmanager.model.Stream;
import com.example.taskmanager.model.Task;
import com.example.taskmanager.model.TaskComment;
import com.example.taskmanager.model.TaskStatus;
import com.example.taskmanager.model.Team;
import com.example.taskmanager.model.TeamRole;
import com.example.taskmanager.model.UserOrgLink;
import com.example.taskmanager.repository.AppRoleRepository;
import com.example.taskmanager.repository.AppUserRepository;
import com.example.taskmanager.repository.ClusterRepository;
import com.example.taskmanager.repository.DivisionRepository;
import com.example.taskmanager.repository.StreamRepository;
import com.example.taskmanager.repository.TaskCommentRepository;
import com.example.taskmanager.repository.TaskRepository;
import com.example.taskmanager.repository.TeamRepository;
import com.example.taskmanager.repository.TeamRoleRepository;
import com.example.taskmanager.repository.UserOrgLinkRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.security.SecureRandom;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private static final String MANAGER_PASSWORD = "Manager2026!";
    private static final String EXECUTOR_PASSWORD = "Exec2026!";

    // Справочник «Управление»
    private static final String[] DIVISION_NAMES = {
            "Управление сопровождения и эксплуатации систем корпоративного бизнеса"
    };
    private static final String[] RETIRED_DIVISION_NAMES = {
            "Административное управление", "Управление продаж", "Управление маркетинга"
    };

    // Справочник «Стрим»
    private static final String STREAM_BROKER =
            "Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)";
    private static final String STREAM_KIB = "Сопровождение систем КИБ (УСиЭСКБ)";
    private static final String STREAM_SMB = "Сопровождение систем СМБ (УСиЭСКБ)";
    private static final String[] STREAM_NAMES = {STREAM_BROKER, STREAM_KIB, STREAM_SMB};

    // Справочник «Кластер»
    private static final String CLUSTER_BROKER = "Брокерское обслуживание";
    private static final String CLUSTER_INVEST = "Инвестиционный и кредитно-депозитный бизнес";
    private static final String CLUSTER_CRM =
            "Кластер корпоративного CRM и сервисов управления данными ЮЛ";
    private static final String[] CLUSTER_NAMES = {CLUSTER_BROKER, CLUSTER_INVEST, CLUSTER_CRM};

    // Устаревшие демо-значения, заменяемые миграцией
    private static final String[] RETIRED_STREAM_NAMES = {"Управление", "Продажи", "Маркетинг"};
    private static final String[] RETIRED_CLUSTER_NAMES = {
            "Кластер корпоративных продаж", "Кластер розничных продаж",
            "Кластер интернет-маркетинга", "Кластер административный"
    };

    // Справочник «Команда»
    private static final String[] TEAM_NAMES = {
            "Агентский канал и сервисы для бизнеса прикладное сопровождение",
            "АРМ КЦ и Лиды ЮЛ прикладное сопровождение",
            "ВРКО КИБ прикладное сопровождение",
            "Гарантии и кредитные процессы прикладное сопровождение",
            "Дежурная смена брокерского обслуживания",
            "Дежурная смена КИБ",
            "Дежурная смена СМБ",
            "Депозиты КИБ прикладное сопровождение",
            "Интернет банк КИБ прикладное сопровождение",
            "Интернет Банк прикладное сопровождение",
            "Кассовые и казначейские операции КИБ прикладное сопровождение",
            "Команда управления стрима Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)",
            "Команда управления стрима Сопровождение систем КИБ (УСиЭСКБ)",
            "Команда управления стрима Сопровождение систем СМБ (УСиЭСКБ)",
            "Мобильный банк и электронная коммерция прикладное сопровождение",
            "Онбординг КИБ прикладное сопровождение",
            "Онбординг прикладное сопровождение",
            "Поддержка Digital Credit",
            "Поддержка бэк-офиса инвестиционного бизнеса",
            "Поддержка бэк-офисных операций брокерского бизнеса",
            "Поддержка движения денежных средств брокерского бизнеса",
            "Поддержка движения ценных бумаг брокерского бизнеса",
            "Поддержка клиентов ДБО ЮЛ 1",
            "Поддержка клиентов ДБО ЮЛ 2",
            "Поддержка клиентов ДБО ЮЛ СМБ",
            "Поддержка кредитно-депозитного бизнеса",
            "Поддержка МДМ ЮЛ",
            "Поддержка мобильных решений брокерского бизнеса",
            "Поддержка онбординга клиентов брокерского бизнеса",
            "Поддержка оркестрации операций брокерского бизнеса",
            "Поддержка пользователей корпоративного CRM",
            "Поддержка Портала корпоративного бизнеса",
            "Поддержка процессов кредитных рисков",
            "Поддержка сервисов AXIOMA",
            "Поддержка сервисов коммуникаций брокерского бизнеса",
            "Поддержка систем торгового зала",
            "Поддержка торговых платформ брокерского бизнеса",
            "Поддержка торговых решений брокерского бизнеса",
            "Регулярный бизнес прикладное сопровождение",
            "Рублевые платежи КИБ прикладное сопровождение",
            "Сопровождение продуктов срочного привлечения",
            "Сопровождение процессов ВЭД",
            "Сопровождение сервисов депозитария",
            "Стрим Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)",
            "Стрим Сопровождение систем КИБ (УСиЭСКБ)",
            "Стрим Сопровождение систем СМБ (УСиЭСКБ)",
            "Тарифы и пакетные продукты",
            "ФРКК прикладное сопровождение",
            "Фронтальные системы зарубежных филиалов прикладное сопровождение",
            "ЭДО КИБ прикладное сопровождение"
    };
    /** Иерархия оргструктуры по файлу PositionReport: Управление → Стрим → Кластер → Команда. */
    private static final String ORG_DIVISION_NAME =
            "Управление сопровождения и эксплуатации систем корпоративного бизнеса";
    private static final String[] ORG_HIERARCHY_STREAMS = {STREAM_BROKER, STREAM_KIB, STREAM_SMB};
    private static final String[] ORG_HIERARCHY_CLUSTERS = {CLUSTER_BROKER, CLUSTER_INVEST, CLUSTER_CRM};
    /** {стрим, кластер или "-", команда} — 50 уникальных команд (повторения из файла отброшены). */
    private static final String[][] ORG_TEAM_HIERARCHY = {
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Брокерское обслуживание", "Поддержка мобильных решений брокерского бизнеса"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Брокерское обслуживание", "Поддержка бэк-офисных операций брокерского бизнеса"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Инвестиционный и кредитно-депозитный бизнес", "Поддержка процессов кредитных рисков"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Кластер корпоративного CRM и сервисов управления данными ЮЛ", "Поддержка Портала корпоративного бизнеса"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Брокерское обслуживание", "Поддержка торговых решений брокерского бизнеса"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Инвестиционный и кредитно-депозитный бизнес", "Поддержка кредитно-депозитного бизнеса"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Брокерское обслуживание", "Поддержка торговых платформ брокерского бизнеса"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Инвестиционный и кредитно-депозитный бизнес", "Сопровождение сервисов депозитария"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Кластер корпоративного CRM и сервисов управления данными ЮЛ", "Поддержка пользователей корпоративного CRM"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Инвестиционный и кредитно-депозитный бизнес", "Поддержка сервисов AXIOMA"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Кластер корпоративного CRM и сервисов управления данными ЮЛ", "Стрим Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Инвестиционный и кредитно-депозитный бизнес", "Поддержка систем торгового зала"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Брокерское обслуживание", "Поддержка онбординга клиентов брокерского бизнеса"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Брокерское обслуживание", "Поддержка движения денежных средств брокерского бизнеса"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Инвестиционный и кредитно-депозитный бизнес", "Поддержка Digital Credit"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Брокерское обслуживание", "Поддержка сервисов коммуникаций брокерского бизнеса"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Инвестиционный и кредитно-депозитный бизнес", "Поддержка бэк-офиса инвестиционного бизнеса"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Брокерское обслуживание", "Дежурная смена брокерского обслуживания"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Кластер корпоративного CRM и сервисов управления данными ЮЛ", "Поддержка МДМ ЮЛ"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Брокерское обслуживание", "Поддержка оркестрации операций брокерского бизнеса"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Брокерское обслуживание", "Поддержка движения ценных бумаг брокерского бизнеса"},
            {"Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)", "Кластер корпоративного CRM и сервисов управления данными ЮЛ", "Команда управления стрима Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ)"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "Стрим Сопровождение систем КИБ (УСиЭСКБ)"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "Дежурная смена КИБ"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "Поддержка клиентов ДБО ЮЛ 2"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "Поддержка клиентов ДБО ЮЛ 1"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "Онбординг КИБ прикладное сопровождение"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "Фронтальные системы зарубежных филиалов прикладное сопровождение"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "Интернет банк КИБ прикладное сопровождение"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "Кассовые и казначейские операции КИБ прикладное сопровождение"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "Рублевые платежи КИБ прикладное сопровождение"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "ВРКО КИБ прикладное сопровождение"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "ЭДО КИБ прикладное сопровождение"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "Депозиты КИБ прикладное сопровождение"},
            {"Сопровождение систем КИБ (УСиЭСКБ)", "-", "Команда управления стрима Сопровождение систем КИБ (УСиЭСКБ)"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Регулярный бизнес прикладное сопровождение"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Дежурная смена СМБ"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "ФРКК прикладное сопровождение"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Тарифы и пакетные продукты"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Интернет Банк прикладное сопровождение"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Гарантии и кредитные процессы прикладное сопровождение"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Онбординг прикладное сопровождение"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Поддержка клиентов ДБО ЮЛ СМБ"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Сопровождение продуктов срочного привлечения"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Стрим Сопровождение систем СМБ (УСиЭСКБ)"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Мобильный банк и электронная коммерция прикладное сопровождение"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Сопровождение процессов ВЭД"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Агентский канал и сервисы для бизнеса прикладное сопровождение"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "Команда управления стрима Сопровождение систем СМБ (УСиЭСКБ)"},
            {"Сопровождение систем СМБ (УСиЭСКБ)", "-", "АРМ КЦ и Лиды ЮЛ прикладное сопровождение"},
    };

    private static final String[] RETIRED_TEAM_NAMES = {
            "Команда корпоративных продаж", "Команда розничных продаж",
            "Команда маркетинга", "Команда управления"
    };

    private final TaskRepository taskRepository;
    private final AppUserRepository userRepository;
    private final TaskCommentRepository commentRepository;
    private final DivisionRepository divisionRepository;
    private final StreamRepository streamRepository;
    private final ClusterRepository clusterRepository;
    private final TeamRepository teamRepository;
    private final TeamRoleRepository teamRoleRepository;
    private final AppRoleRepository appRoleRepository;
    private final UserOrgLinkRepository orgLinkRepository;
    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.username:admin}")
    private String adminUsername;

    @Value("${app.admin.password:}")
    private String adminPassword;

    public DataInitializer(TaskRepository taskRepository, AppUserRepository userRepository,
                           TaskCommentRepository commentRepository, DivisionRepository divisionRepository,
                           StreamRepository streamRepository, ClusterRepository clusterRepository,
                           TeamRepository teamRepository, TeamRoleRepository teamRoleRepository,
                           AppRoleRepository appRoleRepository, UserOrgLinkRepository orgLinkRepository,
                           JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.commentRepository = commentRepository;
        this.divisionRepository = divisionRepository;
        this.streamRepository = streamRepository;
        this.clusterRepository = clusterRepository;
        this.teamRepository = teamRepository;
        this.teamRoleRepository = teamRoleRepository;
        this.appRoleRepository = appRoleRepository;
        this.orgLinkRepository = orgLinkRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        ensureTaskNumberIdentity();
        seedDictionaries();
        migrateDivisions();
        migrateStreamsAndClusters();
        migrateTeamRoles();
        migrateTeams();
        applyOrgHierarchy();
        applyDictionaryComments();
        migrateUserDictionaries();
        migrateUserOrgLinks();
        ensureAppRoleNotNull();
        normalizeTaskArchiveColumn();
        ensureNotificationEventsTable();
        AppUser admin = userRepository.findByUsername(adminUsername).orElse(null);
        if (admin == null) {
            String password = adminPassword == null || adminPassword.isBlank()
                    ? randomPassword()
                    : adminPassword;
            admin = new AppUser(adminUsername, passwordEncoder.encode(password));
            admin.setPasswordChangedAt(LocalDateTime.now());
            admin.setFullName("Администратор Системы");
            admin.setEmail("admin@neosfera.ru");
            admin.setAppRole(resolveAppRole(Role.ADMIN));
            admin = userRepository.save(admin);
            ensureOrgLink(admin, STREAM_BROKER, Role.ADMIN);
            log.info("Создан пользователь '{}'", adminUsername);
            if (adminPassword == null || adminPassword.isBlank()) {
                log.info("Сгенерированный пароль администратора: {}", password);
            }
        }
        // Backfill profile fields for the account created by an older version of the app.
        boolean adminChanged = false;
        if (admin.getFullName() == null) {
            admin.setFullName("Администратор Системы");
            adminChanged = true;
        }
        if (admin.getEmail() == null) {
            admin.setEmail("admin@neosfera.ru");
            adminChanged = true;
        }
        if (admin.getAppRole() == null) {
            admin.setAppRole(resolveAppRole(Role.ADMIN));
            adminChanged = true;
        }
        if (adminChanged) {
            admin = userRepository.save(admin);
        }
        if (orgLinkRepository.findByUserIdOrderByIdAsc(admin.getId()).isEmpty()) {
            ensureOrgLink(admin, STREAM_BROKER, Role.ADMIN);
        }

        AppUser manager = ensureUser("manager", MANAGER_PASSWORD, Role.MANAGER,
                "Петров Пётр Петрович", "manager@neosfera.ru", STREAM_KIB);
        ensureManagerDemoScopeLink(manager);
        AppUser executor1 = ensureUser("executor1", EXECUTOR_PASSWORD, Role.EXECUTOR,
                "Иванов Иван Иванович", "executor1@neosfera.ru", STREAM_KIB);
        AppUser executor2 = ensureUser("executor2", EXECUTOR_PASSWORD, Role.EXECUTOR,
                "Сидорова Анна Сергеевна", "executor2@neosfera.ru", STREAM_SMB);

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
            String sql = "DO $$ BEGIN "
                    + "IF EXISTS (SELECT 1 FROM information_schema.columns "
                    + "WHERE table_schema = current_schema() AND table_name = 'tasks' "
                    + "AND column_name = 'task_number') "
                    + "AND NOT EXISTS (SELECT 1 FROM information_schema.columns "
                    + "WHERE table_schema = current_schema() AND table_name = 'tasks' "
                    + "AND column_name = 'task_number' AND is_identity = 'YES') "
                    + "THEN ALTER TABLE tasks ALTER COLUMN task_number ADD GENERATED BY DEFAULT AS IDENTITY; "
                    + "END IF; END $$;";
            jdbcTemplate.execute(sql);
        } catch (Exception e) {
            log.warn("Не удалось включить автоинкремент task_number: {}", e.getMessage());
        }
    }

    /** Заполняет справочники начальными значениями (идемпотентно, по наименованию/коду). */
    private void seedDictionaries() {
        for (String name : DIVISION_NAMES) {
            ensureDivision(name, null);
        }

        for (String name : STREAM_NAMES) {
            ensureStream(name, null, null);
        }
        for (String name : CLUSTER_NAMES) {
            ensureCluster(name, null, null);
        }

        for (String name : TEAM_NAMES) {
            ensureTeam(name, null, null);
        }

        ensureTeamRole("ИТ-куратор стрима", null);
        ensureTeamRole("ИТ-лидер кластера", null);
        ensureTeamRole("ИТ-лидер команды", null);
        ensureTeamRole("ИТ-лидер стрима", null);
        ensureTeamRole("Куратор стрима", null);
        ensureTeamRole("Лидер Кластера", null);
        ensureTeamRole("Лидер команды", null);
        ensureTeamRole("Лидер стрима", null);
        ensureTeamRole("Участник команды", null);
        ensureTeamRole("Участник команды/Скрам-мастер", null);
        ensureTeamRole("Участник стрима", null);
        ensureTeamRole("Участник стрима/Скрам-мастер", null);

        ensureAppRole("ADMIN", "Администратор",
                "Полный доступ к системе и управление пользователями");
        ensureAppRole("MANAGER", "Руководитель",
                "Создаёт задачи, назначает исполнителей, видит задачи своего стрима");
        ensureAppRole("EXECUTOR", "Исполнитель",
                "Видит и выполняет назначенные ему задачи");
    }

    private Division ensureDivision(String name, String description) {
        return divisionRepository.findByName(name).orElseGet(() -> {
            log.info("Справочник «Управление»: добавлено '{}'", name);
            return divisionRepository.save(new Division(name, description));
        });
    }

    private Stream ensureStream(String name, String description, Division division) {
        return streamRepository.findByName(name).orElseGet(() -> {
            log.info("Справочник «Стрим»: добавлено '{}'", name);
            return streamRepository.save(new Stream(name, description, division));
        });
    }

    private Cluster ensureCluster(String name, String description, Stream stream) {
        return clusterRepository.findByName(name).orElseGet(() -> {
            log.info("Справочник «Кластер»: добавлено '{}'", name);
            return clusterRepository.save(new Cluster(name, description, stream));
        });
    }

    private Team ensureTeam(String name, String description, Cluster cluster) {
        return teamRepository.findByName(name).orElseGet(() -> {
            log.info("Справочник «Команда»: добавлено '{}'", name);
            return teamRepository.save(new Team(name, description, cluster));
        });
    }

    private TeamRole ensureTeamRole(String name, String description) {
        return teamRoleRepository.findByName(name).orElseGet(() -> {
            log.info("Справочник «Роли в структуре»: добавлено '{}'", name);
            return teamRoleRepository.save(new TeamRole(name, description));
        });
    }

    private AppRole ensureAppRole(String code, String name, String description) {
        return appRoleRepository.findByCode(code).orElseGet(() -> {
            log.info("Справочник «Роли в приложении»: добавлено '{}' ({})", name, code);
            return appRoleRepository.save(new AppRole(code, name, description));
        });
    }

    /**
     * Applies the org-structure hierarchy from PositionReport:
     * Управление → Стрим → Кластер → Команда. Idempotent.
     * All divisions except the target one are removed; teams are linked only to a cluster;
     * teams without a cluster belong to the placeholder cluster «-» of their stream.
     */
    private void applyOrgHierarchy() {
        dropClusterNameUniqueConstraint();
        Division division = divisionRepository.findByName(ORG_DIVISION_NAME).orElse(null);
        if (division == null) {
            log.warn("Не найдено управление для иерархии оргструктуры: {}", ORG_DIVISION_NAME);
            return;
        }
        int streamsChanged = 0;
        for (String streamName : ORG_HIERARCHY_STREAMS) {
            Stream stream = streamRepository.findByName(streamName).orElse(null);
            if (stream == null) {
                continue;
            }
            boolean same = stream.getDivision() != null
                    && division.getId() != null
                    && division.getId().equals(stream.getDivision().getId());
            if (!same) {
                stream.setDivision(division);
                streamRepository.save(stream);
                streamsChanged++;
            }
        }
        Stream broker = streamRepository.findByName(STREAM_BROKER).orElse(null);
        int clustersChanged = 0;
        if (broker != null) {
            for (String clusterName : ORG_HIERARCHY_CLUSTERS) {
                Cluster cluster = clusterRepository.findByName(clusterName).orElse(null);
                if (cluster == null) {
                    continue;
                }
                boolean same = cluster.getStream() != null
                        && broker.getId() != null
                        && broker.getId().equals(cluster.getStream().getId());
                if (!same) {
                    cluster.setStream(broker);
                    clusterRepository.save(cluster);
                    clustersChanged++;
                }
            }
        }
        // Placeholder cluster "-" for every stream that has teams without a real cluster.
        Map<String, Cluster> placeholderByStream = new HashMap<>();
        for (String[] row : ORG_TEAM_HIERARCHY) {
            if (!"-".equals(row[1])) {
                continue;
            }
            String streamName = row[0];
            if (placeholderByStream.containsKey(streamName)) {
                continue;
            }
            Stream stream = streamRepository.findByName(streamName).orElse(null);
            if (stream == null) {
                continue;
            }
            Cluster placeholder = clusterRepository.findByNameAndStreamId("-", stream.getId()).orElse(null);
            if (placeholder == null) {
                placeholder = new Cluster("-", "Команды стрима без кластера", stream);
                placeholder = clusterRepository.save(placeholder);
                clustersChanged++;
            }
            placeholderByStream.put(streamName, placeholder);
        }
        int teamsChanged = 0;
        for (String[] row : ORG_TEAM_HIERARCHY) {
            String streamName = row[0];
            String clusterName = row[1];
            String teamName = row[2];
            Team team = teamRepository.findByName(teamName).orElse(null);
            if (team == null) {
                log.warn("Иерархия оргструктуры: не найдена команда '{}'", teamName);
                continue;
            }
            Cluster cluster = "-".equals(clusterName)
                    ? placeholderByStream.get(streamName)
                    : clusterRepository.findByName(clusterName).orElse(null);
            if (cluster == null) {
                log.warn("Иерархия оргструктуры: не найден кластер '{}' для команды '{}'", clusterName, teamName);
                continue;
            }
            Long currentClusterId = team.getCluster() == null ? null : team.getCluster().getId();
            if (!java.util.Objects.equals(currentClusterId, cluster.getId())) {
                team.setCluster(cluster);
                teamRepository.save(team);
                teamsChanged++;
            }
        }
        int linksChanged = 0;
        for (UserOrgLink link : orgLinkRepository.findAll()) {
            Team team = link.getTeam();
            if (team == null || team.getCluster() == null) {
                continue;
            }
            Cluster targetCluster = team.getCluster();
            Stream targetStream = targetCluster.getStream();
            Division targetDivision = targetStream == null ? null : targetStream.getDivision();
            boolean changed = false;
            Long currentDivisionId = link.getDivision() == null ? null : link.getDivision().getId();
            Long targetDivisionId = targetDivision == null ? null : targetDivision.getId();
            Long currentStreamId = link.getStream() == null ? null : link.getStream().getId();
            Long targetStreamId = targetStream == null ? null : targetStream.getId();
            Long currentClusterId = link.getCluster() == null ? null : link.getCluster().getId();
            if (targetDivisionId != null && !java.util.Objects.equals(currentDivisionId, targetDivisionId)) {
                link.setDivision(targetDivision);
                changed = true;
            }
            if (targetStreamId != null && !java.util.Objects.equals(currentStreamId, targetStreamId)) {
                link.setStream(targetStream);
                changed = true;
            }
            if (!java.util.Objects.equals(currentClusterId, targetCluster.getId())) {
                link.setCluster(targetCluster);
                changed = true;
            }
            if (changed) {
                orgLinkRepository.save(link);
                linksChanged++;
            }
        }
        // Remove all divisions except the target one (streams and links already point to it).
        jdbcTemplate.update("update streams set division_id = ? where division_id is null or division_id <> ?",
                division.getId(), division.getId());
        jdbcTemplate.update("update user_org_links set division_id = ? where division_id is null or division_id <> ?",
                division.getId(), division.getId());
        List<Long> extraDivisionIds = jdbcTemplate.queryForList(
                "select id from divisions where id <> ?", Long.class, division.getId());
        for (Long id : extraDivisionIds) {
            jdbcTemplate.update("delete from divisions where id = ?", id);
        }
        // Teams are linked to clusters only; the old direct stream column is removed.
        jdbcTemplate.execute("ALTER TABLE teams DROP COLUMN IF EXISTS stream_id");
        try {
            jdbcTemplate.execute("ALTER TABLE user_org_links ALTER COLUMN division_id SET NOT NULL");
            jdbcTemplate.execute("ALTER TABLE user_org_links ALTER COLUMN cluster_id SET NOT NULL");
        } catch (Exception e) {
            log.warn("Не удалось сделать division_id/cluster_id обязательными: {}", e.getMessage());
        }
        log.info("Оргструктура: управлений удалено={}, стримов обновлено={}, кластеров/заглушек обновлено={}, команд обновлено={}, связок обновлено={}",
                extraDivisionIds.size(), streamsChanged, clustersChanged, teamsChanged, linksChanged);
    }

    /**
     * Allows two placeholder clusters named "-" (one per stream). Drops the old
     * unique constraint on clusters.name if it exists.
     */
    private void dropClusterNameUniqueConstraint() {
        try {
            List<String> names = jdbcTemplate.queryForList(
                    "select c.conname from pg_constraint c join pg_class t on t.oid = c.conrelid "
                            + "where t.relname = 'clusters' and c.contype = 'u'", String.class);
            for (String name : names) {
                if (name != null && name.matches("[A-Za-z0-9_]+")) {
                    jdbcTemplate.execute("ALTER TABLE clusters DROP CONSTRAINT IF EXISTS " + name);
                }
            }
        } catch (Exception e) {
            log.debug("Не удалось удалить unique-ограничение clusters.name: {}", e.getMessage());
        }
    }

    /** Комментарии к таблицам-справочникам для удобства просмотра в БД. */
    private void applyDictionaryComments() {
        String[] sqls = {
                "COMMENT ON TABLE divisions IS 'Справочник «Управление»'",
                "COMMENT ON COLUMN divisions.name IS 'Наименование управления'",
                "COMMENT ON COLUMN divisions.description IS 'Описание'",
                "COMMENT ON TABLE streams IS 'Справочник «Стрим»'",
                "COMMENT ON COLUMN streams.name IS 'Наименование стрима'",
                "COMMENT ON COLUMN streams.description IS 'Описание'",
                "COMMENT ON COLUMN streams.division_id IS 'Управление, к которому относится стрим'",
                "COMMENT ON TABLE clusters IS 'Справочник «Кластер»'",
                "COMMENT ON COLUMN clusters.name IS 'Наименование кластера'",
                "COMMENT ON COLUMN clusters.description IS 'Описание'",
                "COMMENT ON COLUMN clusters.stream_id IS 'Стрим, к которому относится кластер'",
                "COMMENT ON TABLE teams IS 'Справочник «Команда»'",
                "COMMENT ON COLUMN teams.name IS 'Наименование команды'",
                "COMMENT ON COLUMN teams.description IS 'Описание'",
                "COMMENT ON COLUMN teams.cluster_id IS 'Кластер, к которому относится команда'",
                "COMMENT ON TABLE team_roles IS 'Справочник «Роли в структуре»'",
                "COMMENT ON COLUMN team_roles.name IS 'Наименование роли в структуре'",
                "COMMENT ON COLUMN team_roles.description IS 'Описание'",
                "COMMENT ON TABLE app_roles IS 'Справочник «Роли в приложении»'",
                "COMMENT ON COLUMN app_roles.code IS 'Код роли (ADMIN, MANAGER, EXECUTOR)'",
                "COMMENT ON COLUMN app_roles.name IS 'Наименование роли в приложении'",
                "COMMENT ON COLUMN app_roles.description IS 'Описание'"
        };
        for (String sql : sqls) {
            try {
                jdbcTemplate.execute(sql);
            } catch (Exception e) {
                log.debug("Не удалось выполнить комментарий к справочнику: {}", e.getMessage());
            }
        }
    }

    private AppUser ensureUser(String username, String rawPassword, Role role,
                               String fullName, String email, String streamName) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            AppUser u = new AppUser(username, passwordEncoder.encode(rawPassword));
            u.setPasswordChangedAt(LocalDateTime.now());
            u.setFullName(fullName);
            u.setEmail(email);
            u.setAppRole(resolveAppRole(role));
            u = userRepository.save(u);
            ensureOrgLink(u, streamName, role);
            log.info("Создан демо-пользователь '{}' ({})", username, role.getLabel());
            return u;
        });
    }

    /** Creates the outgoing notification events table used by the notification app. */
    private void ensureNotificationEventsTable() {
        try {
            jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS notification_events ("
                    + "id bigserial PRIMARY KEY, "
                    + "assignee_login varchar(100) NOT NULL, "
                    + "assignee_email varchar(200), "
                    + "message text NOT NULL, "
                    + "created_at timestamp NOT NULL DEFAULT now(), "
                    + "sent_at timestamp)");
            jdbcTemplate.execute("ALTER TABLE notification_events ADD COLUMN IF NOT EXISTS created_at timestamp");
            jdbcTemplate.execute("UPDATE notification_events SET created_at = COALESCE(created_at, now()) WHERE created_at IS NULL");
            jdbcTemplate.execute("ALTER TABLE notification_events ALTER COLUMN created_at SET DEFAULT now()");
            jdbcTemplate.execute("ALTER TABLE notification_events ALTER COLUMN created_at SET NOT NULL");
            jdbcTemplate.execute("ALTER TABLE notification_events ALTER COLUMN sent_at DROP NOT NULL");
            jdbcTemplate.execute("ALTER TABLE notification_events ALTER COLUMN sent_at DROP DEFAULT");
            jdbcTemplate.execute("COMMENT ON TABLE notification_events IS 'События для приложения нотификаций'");
            jdbcTemplate.execute("COMMENT ON COLUMN notification_events.id IS 'Идентификатор события'");
            jdbcTemplate.execute("COMMENT ON COLUMN notification_events.assignee_login IS 'Логин исполнителя'");
            jdbcTemplate.execute("COMMENT ON COLUMN notification_events.assignee_email IS 'Email исполнителя'");
            jdbcTemplate.execute("COMMENT ON COLUMN notification_events.message IS 'Текст уведомления'");
            jdbcTemplate.execute("COMMENT ON COLUMN notification_events.created_at IS 'Дата создания'");
            jdbcTemplate.execute("COMMENT ON COLUMN notification_events.sent_at IS 'Дата отправки (заполняет приложение нотификаций)'");
        } catch (Exception e) {
            log.debug("Не удалось создать таблицу notification_events: {}", e.getMessage());
        }
    }

    /** Ensures old task rows and the DB column have a concrete non-null archive flag. */
    private void normalizeTaskArchiveColumn() {
        try {
            jdbcTemplate.update("update tasks set archived = false where archived is null");
            jdbcTemplate.execute("ALTER TABLE tasks ALTER COLUMN archived SET DEFAULT false");
        } catch (Exception e) {
            log.debug("Не удалось нормализовать tasks.archived: {}", e.getMessage());
        }
    }

    // ---- Справочники оргструктуры пользователей ----

    /**
     * Very old app_users had free-text `stream` and enum `role` columns. Backfills temporary
     * single-link FK columns (division_id..team_role_id, app_role_id) from them, then
     * migrateUserOrgLinks moves those into user_org_links and drops the temporary columns.
     */
    private void migrateUserDictionaries() {
        if (!hasColumn("app_users", "stream") || !hasColumn("app_users", "role")) {
            return;
        }
        jdbcTemplate.execute("ALTER TABLE app_users ADD COLUMN IF NOT EXISTS division_id bigint");
        jdbcTemplate.execute("ALTER TABLE app_users ADD COLUMN IF NOT EXISTS stream_id bigint");
        jdbcTemplate.execute("ALTER TABLE app_users ADD COLUMN IF NOT EXISTS cluster_id bigint");
        jdbcTemplate.execute("ALTER TABLE app_users ADD COLUMN IF NOT EXISTS team_id bigint");
        jdbcTemplate.execute("ALTER TABLE app_users ADD COLUMN IF NOT EXISTS team_role_id bigint");
        jdbcTemplate.execute("ALTER TABLE app_users ADD COLUMN IF NOT EXISTS app_role_id bigint");
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("SELECT id, stream, role FROM app_users");
        int updated = 0;
        for (Map<String, Object> row : rows) {
            Long id = ((Number) row.get("id")).longValue();
            String legacyStream = row.get("stream") == null ? null : row.get("stream").toString();
            String legacyRole = row.get("role") == null ? Role.EXECUTOR.name() : row.get("role").toString();
            Role role;
            try {
                role = Role.valueOf(legacyRole.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                role = Role.EXECUTOR;
            }
            OrgValues v = resolveOrganization(legacyStream, role);
            if (v.stream == null || v.team == null || v.teamRole == null || v.appRole == null) {
                continue;
            }
            jdbcTemplate.update(
                    "update app_users set division_id = ?, stream_id = ?, cluster_id = ?, team_id = ?, "
                            + "team_role_id = ?, app_role_id = ? where id = ?",
                    new Object[]{v.division == null ? null : v.division.getId(), v.stream.getId(),
                            v.cluster == null ? null : v.cluster.getId(), v.team.getId(),
                            v.teamRole.getId(), v.appRole.getId(), id},
                    new int[]{Types.BIGINT, Types.BIGINT, Types.BIGINT, Types.BIGINT,
                            Types.BIGINT, Types.BIGINT, Types.BIGINT});
            updated++;
        }
        jdbcTemplate.execute("ALTER TABLE app_users DROP COLUMN IF EXISTS stream");
        jdbcTemplate.execute("ALTER TABLE app_users DROP COLUMN IF EXISTS role");
        log.info("Старые stream/role переведены в справочники: {}", updated);
    }

    /**
     * Moves the single org link stored on app_users (division_id, stream_id, cluster_id,
     * team_id, team_role_id) into the user_org_links table and drops those columns.
     */
    private void migrateUserOrgLinks() {
        String[] oldColumns = {"division_id", "stream_id", "cluster_id", "team_id", "team_role_id"};
        boolean present = false;
        for (String col : oldColumns) {
            if (hasColumn("app_users", col)) {
                present = true;
                break;
            }
        }
        if (!present) {
            return;
        }
        int copied = jdbcTemplate.update(
                "insert into user_org_links (user_id, division_id, stream_id, cluster_id, team_id, team_role_id) "
                        + "select u.id, u.division_id, u.stream_id, u.cluster_id, u.team_id, u.team_role_id "
                        + "from app_users u where u.stream_id is not null and u.team_id is not null "
                        + "and u.team_role_id is not null and not exists "
                        + "(select 1 from user_org_links l where l.user_id = u.id)");
        jdbcTemplate.execute("ALTER TABLE app_users "
                + "DROP COLUMN IF EXISTS division_id, DROP COLUMN IF EXISTS stream_id, "
                + "DROP COLUMN IF EXISTS cluster_id, DROP COLUMN IF EXISTS team_id, "
                + "DROP COLUMN IF EXISTS team_role_id");
        log.info("Связки оргструктуры перенесены в user_org_links: {}", copied);
    }

    private void ensureAppRoleNotNull() {
        try {
            Integer nullable = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM information_schema.columns WHERE table_schema = current_schema() "
                            + "AND table_name = 'app_users' AND column_name = 'app_role_id' AND is_nullable = 'YES'",
                    Integer.class);
            if (nullable != null && nullable > 0) {
                Integer nulls = jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM app_users WHERE app_role_id IS NULL", Integer.class);
                if (nulls != null && nulls == 0) {
                    jdbcTemplate.execute("ALTER TABLE app_users ALTER COLUMN app_role_id SET NOT NULL");
                }
            }
        } catch (Exception e) {
            log.debug("Не удалось проверить NOT NULL для app_users.app_role_id: {}", e.getMessage());
        }
    }

    private boolean hasColumn(String table, String column) {
        try {
            Integer c = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM information_schema.columns WHERE table_schema = current_schema() "
                            + "AND table_name = ? AND column_name = ?",
                    Integer.class, table, column);
            return c != null && c > 0;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Replaces the old demo divisions with the reference list;
     * users and streams pointing to retired divisions become unassigned (NULL).
     */
    private void migrateDivisions() {
        int migrated = 0;
        for (String name : RETIRED_DIVISION_NAMES) {
            Division old = divisionRepository.findByName(name).orElse(null);
            if (old == null) {
                continue;
            }
            if (hasColumn("app_users", "division_id")) {
                jdbcTemplate.update("update app_users set division_id = null where division_id = ?", old.getId());
            }
            if (hasColumn("user_org_links", "division_id")) {
                jdbcTemplate.update("update user_org_links set division_id = null where division_id = ?", old.getId());
            }
            jdbcTemplate.update("update streams set division_id = null where division_id = ?", old.getId());
            divisionRepository.deleteById(old.getId());
            migrated++;
        }
        if (migrated > 0) {
            log.info("Справочник «Управление»: устаревшие значения заменены ({})", migrated);
        }
    }

    /**
     * Replaces the old demo teams with the reference list and re-points users whose
     * legacy single team_id pointed to a retired row.
     */
    private void migrateTeams() {
        List<Team> retired = new ArrayList<>();
        for (String name : RETIRED_TEAM_NAMES) {
            teamRepository.findByName(name).ifPresent(retired::add);
        }
        if (retired.isEmpty()) {
            return;
        }
        int reassigned = 0;
        if (hasColumn("app_users", "team_id")) {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT u.id AS user_id, s.name AS stream_name, ar.code AS role_code, u.team_id AS team_id "
                            + "FROM app_users u LEFT JOIN streams s ON s.id = u.stream_id "
                            + "LEFT JOIN app_roles ar ON ar.id = u.app_role_id");
            for (Map<String, Object> row : rows) {
                Long teamId = row.get("team_id") == null ? null : ((Number) row.get("team_id")).longValue();
                boolean needs = teamId == null;
                if (!needs) {
                    Team current = teamRepository.findById(teamId).orElse(null);
                    needs = current == null || isRetiredTeam(current.getName());
                }
                if (!needs) {
                    continue;
                }
                Stream stream = null;
                String streamName = row.get("stream_name") == null ? null : row.get("stream_name").toString();
                if (streamName != null) {
                    stream = streamRepository.findByName(streamName).orElse(null);
                }
                Role role;
                String code = row.get("role_code") == null ? null : row.get("role_code").toString();
                try {
                    role = code == null ? Role.EXECUTOR : Role.valueOf(code.trim().toUpperCase());
                } catch (IllegalArgumentException e) {
                    role = Role.EXECUTOR;
                }
                Team target = semanticTeamFor(stream, role);
                if (target != null) {
                    jdbcTemplate.update("update app_users set team_id = ? where id = ?",
                            target.getId(), row.get("user_id"));
                    reassigned++;
                }
            }
        }
        for (Team t : retired) {
            teamRepository.deleteById(t.getId());
        }
        log.info("Справочник «Команда»: устаревшие значения заменены, пользователей переназначено: {}", reassigned);
    }

    private static boolean isRetiredTeam(String name) {
        if (name == null) {
            return false;
        }
        for (String retired : RETIRED_TEAM_NAMES) {
            if (retired.equals(name)) {
                return true;
            }
        }
        return false;
    }

    /** Picks a team from the dictionary matching the user's stream and application role. */
    private Team semanticTeamFor(Stream stream, Role role) {
        String streamName = stream == null ? null : stream.getName();
        if (streamName != null && !streamName.isBlank()) {
            String trimmed = streamName.trim();
            if (role != null && role != Role.EXECUTOR) {
                Team management = teamRepository.findByName("Команда управления стрима " + trimmed).orElse(null);
                if (management != null) {
                    return management;
                }
            }
            if (STREAM_KIB.equalsIgnoreCase(trimmed)) {
                Team t = teamRepository.findByName("ВРКО КИБ прикладное сопровождение").orElse(null);
                if (t != null) {
                    return t;
                }
            } else if (STREAM_SMB.equalsIgnoreCase(trimmed)) {
                Team t = teamRepository.findByName("Дежурная смена СМБ").orElse(null);
                if (t != null) {
                    return t;
                }
            } else if (STREAM_BROKER.equalsIgnoreCase(trimmed)) {
                Team t = teamRepository.findByName("Дежурная смена брокерского обслуживания").orElse(null);
                if (t != null) {
                    return t;
                }
            }
        }
        List<Team> all = new ArrayList<>(teamRepository.findAll());
        all.sort(Comparator.comparing(Team::getId));
        return all.isEmpty() ? null : all.get(0);
    }

    /**
     * Replaces the old demo streams/clusters with the values from the reference lists and
     * re-points users and teams to the new dictionary rows (by position; extra clusters → NULL).
     */
    private void migrateStreamsAndClusters() {
        List<Stream> newStreams = new ArrayList<>();
        for (String name : STREAM_NAMES) {
            streamRepository.findByName(name).ifPresent(newStreams::add);
        }
        int migratedStreams = 0;
        for (int i = 0; i < RETIRED_STREAM_NAMES.length; i++) {
            Stream old = streamRepository.findByName(RETIRED_STREAM_NAMES[i]).orElse(null);
            if (old == null || newStreams.isEmpty()) {
                continue;
            }
            Long targetId = newStreams.get(Math.min(i, newStreams.size() - 1)).getId();
            if (hasColumn("app_users", "stream_id")) {
                jdbcTemplate.update("update app_users set stream_id = ? where stream_id = ?", targetId, old.getId());
            }
            if (hasColumn("user_org_links", "stream_id")) {
                jdbcTemplate.update("update user_org_links set stream_id = ? where stream_id = ?", targetId, old.getId());
            }
            jdbcTemplate.update("update clusters set stream_id = ? where stream_id = ?", targetId, old.getId());
            streamRepository.deleteById(old.getId());
            migratedStreams++;
        }
        if (migratedStreams > 0) {
            log.info("Справочник «Стрим»: устаревшие значения заменены ({})", migratedStreams);
        }

        List<Cluster> newClusters = new ArrayList<>();
        for (String name : CLUSTER_NAMES) {
            clusterRepository.findByName(name).ifPresent(newClusters::add);
        }
        int migratedClusters = 0;
        for (int i = 0; i < RETIRED_CLUSTER_NAMES.length; i++) {
            Cluster old = clusterRepository.findByName(RETIRED_CLUSTER_NAMES[i]).orElse(null);
            if (old == null) {
                continue;
            }
            Long targetId = i < newClusters.size() ? newClusters.get(i).getId() : null;
            boolean hasUserCluster = hasColumn("app_users", "cluster_id");
            boolean hasLinkCluster = hasColumn("user_org_links", "cluster_id");
            if (targetId == null) {
                if (hasUserCluster) {
                    jdbcTemplate.update("update app_users set cluster_id = null where cluster_id = ?", old.getId());
                }
                if (hasLinkCluster) {
                    jdbcTemplate.update("update user_org_links set cluster_id = null where cluster_id = ?", old.getId());
                }
                jdbcTemplate.update("update teams set cluster_id = null where cluster_id = ?", old.getId());
            } else {
                if (hasUserCluster) {
                    jdbcTemplate.update("update app_users set cluster_id = ? where cluster_id = ?", targetId, old.getId());
                }
                if (hasLinkCluster) {
                    jdbcTemplate.update("update user_org_links set cluster_id = ? where cluster_id = ?", targetId, old.getId());
                }
                jdbcTemplate.update("update teams set cluster_id = ? where cluster_id = ?", targetId, old.getId());
            }
            clusterRepository.deleteById(old.getId());
            migratedClusters++;
        }
        if (migratedClusters > 0) {
            log.info("Справочник «Кластер»: устаревшие значения заменены ({})", migratedClusters);
        }
    }

    /**
     * Retires the old demo team roles («Руководитель команды», «Заместитель руководителя команды»):
     * re-points references to «Лидер команды» and removes those dictionary rows.
     */
    private void migrateTeamRoles() {
        String[] retiredNames = {"Руководитель команды", "Заместитель руководителя команды"};
        TeamRole leader = teamRoleRepository.findByName("Лидер команды").orElse(null);
        List<TeamRole> retired = new ArrayList<>();
        for (String name : retiredNames) {
            teamRoleRepository.findByName(name).ifPresent(retired::add);
        }
        if (retired.isEmpty()) {
            return;
        }
        if (leader != null) {
            for (TeamRole old : retired) {
                if (hasColumn("app_users", "team_role_id")) {
                    jdbcTemplate.update("update app_users set team_role_id = ? where team_role_id = ?",
                            leader.getId(), old.getId());
                }
                if (hasColumn("user_org_links", "team_role_id")) {
                    jdbcTemplate.update("update user_org_links set team_role_id = ? where team_role_id = ?",
                            leader.getId(), old.getId());
                }
            }
        }
        teamRoleRepository.deleteAll(retired);
        log.info("Устаревшие роли в структуре удалены, пользователи переведены на «Лидер команды»");
    }

    private static class OrgValues {
        Division division;
        Stream stream;
        Cluster cluster;
        Team team;
        TeamRole teamRole;
        AppRole appRole;
    }

    /** Resolves the org chain + roles for a stream name and application role. */
    private OrgValues resolveOrganization(String streamName, Role role) {
        List<Stream> allStreams = new ArrayList<>(streamRepository.findAll());
        allStreams.sort(Comparator.comparing(Stream::getId));
        Stream targetStream = null;
        if (streamName != null && !streamName.isBlank()) {
            String wanted = streamName.trim();
            for (Stream s : allStreams) {
                if (s.getName() != null && s.getName().trim().equalsIgnoreCase(wanted)) {
                    targetStream = s;
                    break;
                }
            }
            if (targetStream == null) {
                for (int i = 0; i < RETIRED_STREAM_NAMES.length && i < STREAM_NAMES.length; i++) {
                    if (RETIRED_STREAM_NAMES[i].equalsIgnoreCase(wanted)) {
                        for (Stream s : allStreams) {
                            if (s.getName() != null && s.getName().trim().equalsIgnoreCase(STREAM_NAMES[i])) {
                                targetStream = s;
                                break;
                            }
                        }
                        break;
                    }
                }
            }
        }
        if (targetStream == null && !allStreams.isEmpty()) {
            targetStream = allStreams.get(0);
        }
        int streamIndex = Math.max(allStreams.indexOf(targetStream), 0);

        OrgValues v = new OrgValues();
        v.stream = targetStream;
        v.division = targetStream == null ? null : targetStream.getDivision();

        List<Cluster> allClusters = new ArrayList<>(clusterRepository.findAll());
        allClusters.sort(Comparator.comparing(Cluster::getId));
        Cluster cluster = null;
        if (targetStream != null && targetStream.getId() != null) {
            for (Cluster c : allClusters) {
                if (c.getStream() != null && targetStream.getId().equals(c.getStream().getId())) {
                    cluster = c;
                    break;
                }
            }
        }
        if (cluster == null && !allClusters.isEmpty()) {
            cluster = allClusters.get(Math.min(streamIndex, allClusters.size() - 1));
        }
        v.cluster = cluster;

        Role effectiveRole = role == null ? Role.EXECUTOR : role;
        Team team = semanticTeamFor(targetStream, effectiveRole);
        if (team == null) {
            List<Team> allTeams = new ArrayList<>(teamRepository.findAll());
            allTeams.sort(Comparator.comparing(Team::getId));
            int clusterIndex = Math.max(allClusters.indexOf(cluster), 0);
            if (!allTeams.isEmpty()) {
                team = allTeams.get(Math.min(clusterIndex, allTeams.size() - 1));
            }
        }
        v.team = team;

        String teamRoleName = effectiveRole == Role.EXECUTOR ? "Участник команды" : "Лидер команды";
        TeamRole teamRole = teamRoleRepository.findByName(teamRoleName).orElse(null);
        if (teamRole == null) {
            teamRole = teamRoleRepository.findAll().stream()
                    .min(Comparator.comparing(TeamRole::getId)).orElse(null);
        }
        v.teamRole = teamRole;
        v.appRole = resolveAppRole(effectiveRole);
        return v;
    }

    private AppRole resolveAppRole(Role role) {
        Role effectiveRole = role == null ? Role.EXECUTOR : role;
        AppRole appRole = appRoleRepository.findByCode(effectiveRole.name()).orElse(null);
        if (appRole == null) {
            appRole = appRoleRepository.findAll().stream()
                    .min(Comparator.comparing(AppRole::getId)).orElse(null);
        }
        return appRole;
    }

    /**
     * Demo scope for the MANAGER user: alongside the management team link, add the
     * «ВРКО КИБ» team link (same stream/cluster as executor1) so scoped user management
     * has visible subordinate users out of the box. Idempotent.
     */
    private void ensureManagerDemoScopeLink(AppUser manager) {
        if (manager == null || manager.getId() == null) {
            return;
        }
        Stream kib = streamRepository.findByName(STREAM_KIB).orElse(null);
        Team team = teamRepository.findByName("ВРКО КИБ прикладное сопровождение").orElse(null);
        TeamRole leader = teamRoleRepository.findByName("Лидер команды").orElse(null);
        if (kib == null || team == null || leader == null) {
            return;
        }
        Cluster targetCluster = team.getCluster();
        Stream targetStream = targetCluster != null && targetCluster.getStream() != null
                ? targetCluster.getStream() : kib;
        if (targetCluster == null) {
            log.warn("У команды '{}' не найден кластер — связка руководителя не добавлена", team.getName());
            return;
        }
        for (UserOrgLink link : orgLinkRepository.findByUserIdOrderByIdAsc(manager.getId())) {
            Long streamId = link.getStream() == null ? null : link.getStream().getId();
            Long teamId = link.getTeam() == null ? null : link.getTeam().getId();
            Long clusterId = link.getCluster() == null ? null : link.getCluster().getId();
            Long targetClusterId = targetCluster == null ? null : targetCluster.getId();
            if (targetStream.getId().equals(streamId) && team.getId().equals(teamId)
                    && java.util.Objects.equals(targetClusterId, clusterId)) {
                return;
            }
        }
        Division division = targetStream.getDivision();
        orgLinkRepository.save(new UserOrgLink(manager, division, targetStream, targetCluster, team, leader));
        log.info("Руководителю '{}' добавлена связка для команды '{}'", manager.getUsername(), team.getName());
    }

    /** Creates the first org link for a seeded/demo user if they have none yet. */
    private void ensureOrgLink(AppUser user, String streamName, Role role) {
        if (user == null || user.getId() == null) {
            return;
        }
        if (!orgLinkRepository.findByUserIdOrderByIdAsc(user.getId()).isEmpty()) {
            return;
        }
        OrgValues v = resolveOrganization(streamName, role);
        if (v.team == null || v.teamRole == null) {
            return;
        }
        Cluster cluster = v.team.getCluster() != null ? v.team.getCluster() : v.cluster;
        Stream stream = cluster != null && cluster.getStream() != null ? cluster.getStream() : v.stream;
        if (stream == null) {
            return;
        }
        Division division = stream.getDivision() != null ? stream.getDivision() : v.division;
        orgLinkRepository.save(new UserOrgLink(user, division, stream, cluster, v.team, v.teamRole));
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
