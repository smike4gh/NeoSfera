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
import com.example.taskmanager.repository.AppRoleRepository;
import com.example.taskmanager.repository.AppUserRepository;
import com.example.taskmanager.repository.ClusterRepository;
import com.example.taskmanager.repository.DivisionRepository;
import com.example.taskmanager.repository.StreamRepository;
import com.example.taskmanager.repository.TaskCommentRepository;
import com.example.taskmanager.repository.TaskRepository;
import com.example.taskmanager.repository.TeamRepository;
import com.example.taskmanager.repository.TeamRoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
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
            "дополнительный офис \"Крымский региональный центр\" в г. Симферополе",
            "ИГК/ Айтибазис",
            "ИГК/ Департамент поддержки прикладных систем и сервисов",
            "ИГК/ Неофлекс",
            "ИГК/ Орбита Эмплай",
            "ИГК/ Софт Трейд",
            "отдел ИТ",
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
                           AppRoleRepository appRoleRepository, JdbcTemplate jdbcTemplate,
                           PasswordEncoder passwordEncoder) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.commentRepository = commentRepository;
        this.divisionRepository = divisionRepository;
        this.streamRepository = streamRepository;
        this.clusterRepository = clusterRepository;
        this.teamRepository = teamRepository;
        this.teamRoleRepository = teamRoleRepository;
        this.appRoleRepository = appRoleRepository;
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
        applyDictionaryComments();
        migrateUserDictionaries();
        AppUser admin = userRepository.findByUsername(adminUsername).orElse(null);
        if (admin == null) {
            String password = adminPassword == null || adminPassword.isBlank()
                    ? randomPassword()
                    : adminPassword;
            admin = new AppUser(adminUsername, passwordEncoder.encode(password));
            admin.setFullName("Администратор Системы");
            admin.setEmail("admin@neosfera.ru");
            applyOrganization(admin, STREAM_BROKER, Role.ADMIN);
            admin = userRepository.save(admin);
            log.info("Создан пользователь '{}'", adminUsername);
            if (adminPassword == null || adminPassword.isBlank()) {
                log.info("Сгенерированный пароль администратора: {}", password);
            }
        }
        // Backfill profile fields for the account created by an older version of the app.
        if (admin.getFullName() == null || admin.getEmail() == null || admin.getStream() == null
                || admin.getTeam() == null || admin.getTeamRole() == null || admin.getAppRole() == null) {
            if (admin.getFullName() == null) admin.setFullName("Администратор Системы");
            if (admin.getEmail() == null) admin.setEmail("admin@neosfera.ru");
            if (admin.getStream() == null || admin.getTeam() == null
                    || admin.getTeamRole() == null || admin.getAppRole() == null) {
                applyOrganization(admin, STREAM_BROKER, Role.ADMIN);
            }
            admin = userRepository.save(admin);
        }

        AppUser manager = ensureUser("manager", MANAGER_PASSWORD, Role.MANAGER,
                "Петров Пётр Петрович", "manager@neosfera.ru", STREAM_KIB);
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
            log.info("Справочник «Роли в команде»: добавлено '{}'", name);
            return teamRoleRepository.save(new TeamRole(name, description));
        });
    }

    private AppRole ensureAppRole(String code, String name, String description) {
        return appRoleRepository.findByCode(code).orElseGet(() -> {
            log.info("Справочник «Роли в приложении»: добавлено '{}' ({})", name, code);
            return appRoleRepository.save(new AppRole(code, name, description));
        });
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
                "COMMENT ON TABLE team_roles IS 'Справочник «Роли в команде»'",
                "COMMENT ON COLUMN team_roles.name IS 'Наименование роли в команде'",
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
            u.setFullName(fullName);
            u.setEmail(email);
            applyOrganization(u, streamName, role);
            log.info("Создан демо-пользователь '{}' ({})", username, role.getLabel());
            return userRepository.save(u);
        });
    }

    // ---- Справочники оргструктуры пользователей ----

    private static final String[] USER_REQUIRED_DICTIONARY_COLUMNS = {
            "stream_id", "team_id", "team_role_id", "app_role_id"
    };
    private static final String[] USER_OPTIONAL_DICTIONARY_COLUMNS = {
            "division_id", "cluster_id"
    };

    /**
     * Older app_users table had free-text `stream` and enum `role` columns.
     * Adds dictionary links (Hibernate already added the nullable FK columns),
     * backfills them from the legacy values, makes them NOT NULL and drops the legacy columns.
     */
    private void migrateUserDictionaries() {
        Integer legacy = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.columns WHERE table_schema = current_schema() "
                        + "AND table_name = 'app_users' AND column_name IN ('stream', 'role')",
                Integer.class);
        boolean hasLegacy = legacy != null && legacy > 0;
        if (hasLegacy) {
            List<Long> ids = jdbcTemplate.queryForList(
                    "SELECT id FROM app_users WHERE app_role_id IS NULL OR division_id IS NULL "
                            + "OR stream_id IS NULL OR cluster_id IS NULL OR team_id IS NULL "
                            + "OR team_role_id IS NULL", Long.class);
            for (Long id : ids) {
                Map<String, Object> row = jdbcTemplate.queryForMap(
                        "SELECT stream, role FROM app_users WHERE id = ?", id);
                String legacyStream = row.get("stream") == null ? null : row.get("stream").toString();
                String legacyRole = row.get("role") == null ? Role.EXECUTOR.name() : row.get("role").toString();
                Role role;
                try {
                    role = Role.valueOf(legacyRole.trim().toUpperCase());
                } catch (IllegalArgumentException e) {
                    role = Role.EXECUTOR;
                }
                final Role targetRole = role;
                userRepository.findById(id).ifPresent(u -> {
                    applyOrganization(u, legacyStream, targetRole);
                    userRepository.save(u);
                });
            }
            if (!ids.isEmpty()) {
                log.info("Пользователи переведены на справочники: {}", ids.size());
            }
        }
        // Mandatory dictionary links: stream, team and both roles (works on fresh DB and after backfill).
        Integer nullableCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.columns WHERE table_schema = current_schema() "
                        + "AND table_name = 'app_users' AND column_name IN ('stream_id', 'team_id', "
                        + "'team_role_id', 'app_role_id') AND is_nullable = 'YES'",
                Integer.class);
        if (nullableCount != null && nullableCount > 0) {
            for (String column : USER_REQUIRED_DICTIONARY_COLUMNS) {
                try {
                    jdbcTemplate.execute("ALTER TABLE app_users ALTER COLUMN " + column + " SET NOT NULL");
                } catch (Exception e) {
                    log.warn("Не удалось установить NOT NULL на app_users.{}: {}", column, e.getMessage());
                }
            }
        }
        // Управление и Кластер могут быть пустыми.
        for (String column : USER_OPTIONAL_DICTIONARY_COLUMNS) {
            try {
                jdbcTemplate.execute("ALTER TABLE app_users ALTER COLUMN " + column + " DROP NOT NULL");
            } catch (Exception e) {
                log.warn("Не удалось разрешить NULL в app_users.{}: {}", column, e.getMessage());
            }
        }
        if (hasLegacy) {
            try {
                jdbcTemplate.execute("ALTER TABLE app_users DROP COLUMN IF EXISTS stream");
                jdbcTemplate.execute("ALTER TABLE app_users DROP COLUMN IF EXISTS role");
                log.info("Удалены устаревшие колонки app_users.stream и app_users.role");
            } catch (Exception e) {
                log.warn("Не удалось удалить устаревшие колонки app_users: {}", e.getMessage());
            }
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
            jdbcTemplate.update("update app_users set division_id = null where division_id = ?", old.getId());
            jdbcTemplate.update("update streams set division_id = null where division_id = ?", old.getId());
            divisionRepository.deleteById(old.getId());
            migrated++;
        }
        if (migrated > 0) {
            log.info("Справочник «Управление»: устаревшие значения заменены ({})", migrated);
        }
    }

    /**
     * Replaces the old demo teams with the reference list and re-assigns users
     * whose team pointed to a retired row.
     */
    private void migrateTeams() {
        boolean hasRetired = false;
        for (String name : RETIRED_TEAM_NAMES) {
            if (teamRepository.findByName(name).isPresent()) {
                hasRetired = true;
                break;
            }
        }
        if (!hasRetired) {
            return;
        }
        int reassigned = 0;
        for (AppUser u : userRepository.findAll()) {
            String currentTeam = u.getTeam() == null ? null : u.getTeam().getName();
            if (u.getTeam() == null || isRetiredTeam(currentTeam)) {
                Team target = semanticTeamFor(u.getStream(), u.getRole());
                if (target != null) {
                    u.setTeam(target);
                    userRepository.save(u);
                    reassigned++;
                }
            }
        }
        for (String name : RETIRED_TEAM_NAMES) {
            teamRepository.findByName(name).ifPresent(teamRepository::delete);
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
            jdbcTemplate.update("update app_users set stream_id = ? where stream_id = ?", targetId, old.getId());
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
            if (targetId == null) {
                jdbcTemplate.update("update app_users set cluster_id = null where cluster_id = ?", old.getId());
                jdbcTemplate.update("update teams set cluster_id = null where cluster_id = ?", old.getId());
            } else {
                jdbcTemplate.update("update app_users set cluster_id = ? where cluster_id = ?", targetId, old.getId());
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
     * reassigns affected users to «Лидер команды» and removes those dictionary rows.
     */
    private void migrateTeamRoles() {
        String[] retiredNames = {"Руководитель команды", "Заместитель руководителя команды"};
        TeamRole leader = teamRoleRepository.findByName("Лидер команды").orElse(null);
        List<TeamRole> retired = new java.util.ArrayList<>();
        for (String name : retiredNames) {
            teamRoleRepository.findByName(name).ifPresent(retired::add);
        }
        if (retired.isEmpty()) {
            return;
        }
        if (leader != null) {
            for (AppUser u : userRepository.findAll()) {
                if (u.getTeamRole() != null && retiredNames[0].equals(u.getTeamRole().getName())
                        || u.getTeamRole() != null && retiredNames[1].equals(u.getTeamRole().getName())) {
                    u.setTeamRole(leader);
                    userRepository.save(u);
                }
            }
        }
        teamRoleRepository.deleteAll(retired);
        log.info("Устаревшие роли в команде удалены, пользователи переведены на «Лидер команды»");
    }

    /** Assigns the whole org chain (Управление → Стрим → Кластер → Команда) and both roles. */
    private void applyOrganization(AppUser user, String streamName, Role role) {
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
            // Старые названия демо-стримов сопоставляются с новыми по порядку.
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
        user.setStream(targetStream);
        int streamIndex = Math.max(allStreams.indexOf(targetStream), 0);

        Division division = targetStream == null ? null : targetStream.getDivision();
        user.setDivision(division);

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
        user.setCluster(cluster);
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
        user.setTeam(team);

        String teamRoleName = effectiveRole == Role.EXECUTOR
                ? "Участник команды" : "Лидер команды";
        TeamRole teamRole = teamRoleRepository.findByName(teamRoleName).orElse(null);
        if (teamRole == null) {
            teamRole = teamRoleRepository.findAll().stream()
                    .min(Comparator.comparing(TeamRole::getId)).orElse(null);
        }
        user.setTeamRole(teamRole);

        AppRole appRole = appRoleRepository.findByCode(effectiveRole.name()).orElse(null);
        if (appRole == null) {
            appRole = appRoleRepository.findAll().stream()
                    .min(Comparator.comparing(AppRole::getId)).orElse(null);
        }
        user.setAppRole(appRole);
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
