# Менеджер задач NeoSfera на Vaadin Flow 25.3

Список задач с приоритетами, сроками и фильтрами. Бэкенд — Spring Boot 4.1.3 + PostgreSQL 16 (JDBC-драйвер 42.3.3),
UI — Vaadin Flow 25.3.10 (Java 25, без единой строки JS), доступ — по логину и паролю.

## Что умеет

- Вход по логину/паролю (Spring Security + Vaadin view access control), кнопка «Выйти»
- Профили пользователей в БД: ФИО, электронная почта, логин, пароль (BCrypt), тема интерфейса, роль в приложении (`app_users.app_role_id`) и **несколько связок оргструктуры** в таблице `user_org_links` (каждая связка — Управление, Стрим, Кластер, Команда, Роль в команде; `division_id` и `cluster_id` могут быть пустыми, `stream_id`, `team_id`, `team_role_id` — NOT NULL)
- Смена своего пароля на странице «Профиль»: у руководителя и исполнителя поля ФИО/почты и справочники оргструктуры только для чтения (править профиль может только администратор; остальным — только пароль)
- Роли (справочник `app_roles`, колонка `app_users.app_role_id`):
  - **Администратор** — редактирует профили пользователей и назначает роли, видит и делает всё, что руководитель и исполнитель
  - **Руководитель** — выполняет назначенные на него задачи, создаёт задачи на исполнителей; в разделе «Пользователи» видит, редактирует и добавляет пользователей в рамках своих связок оргструктуры (Управление, Стрим, Кластер, Команда): видит не-администраторов, у которых есть связка, подходящая под одну из его связок; редактирует только исполнителей из своей области; новым пользователям назначает роль «Исполнитель» и связки только из своей области
  - **Исполнитель** — видит только назначенные на него задачи и может лишь менять им статус (Назначено / В работе / Выполнено)
- Крупный центрированный заголовок «Менеджер задач NeoSfera» и навигация вкладками (Задачи / Пользователи / Профиль); слева вверху — версия сборки из `pom.xml` (в подсказке дата сборки)
- Тёмная и светлая темы (Aura): по умолчанию тёмная; переключатель «Светлая тема» / «Тёмная тема» в шапке, выбор сохраняется в `app_users.theme` для пользователя
- Задачи: название, описание, приоритет, срок, исполнитель, родительская задача, статус
- Номер задачи: присваивается автоматически автоинкрементом (`tasks.task_number`), показывается в колонке «№», не редактируется
- Статус задачи: **Назначено / В работе / Выполнено** — меняется выпадающим списком прямо в таблице (админ, исполнитель, создатель) или в диалоге редактирования
- Автозавершение родительской задачи: когда все дочерние задачи переведены в «Выполнено», родитель автоматически становится «Выполнено» (и так далее вверх по дереву; при создании новой задачи статус всегда «Назначено»)
- Статус «Выполнено» окончательный: вернуть задачу из него в другой статус нельзя (в таблице показывается бейдж без выпадающего списка, в диалоге поле статуса заблокировано, проверка продублирована в сервисе)
- Редактирование задачи в диалоге (название, описание, приоритет, статус, срок, исполнитель, родитель) — администратор или создатель; защита от циклов в родителях
- Дерево подзадач: дочерние строки под родителем с отступом; колонка «Прогресс» — полоса и «выполнено/всего» по подзадачам; подзадачи можно сворачивать и раскрывать кнопкой ▾/▸ у родителя
- Комментарии к задачам: кнопка «💬 N», диалог со списком (автор, время, текст) и отправкой; при удалении задачи комментарии удаляются
- В таблице задач в колонке «Исполнитель» после ФИО показана только роль в команде (без подписи)
- Множественное назначение: в окне «Новая задача» исполнитель по умолчанию не выбран; блок «Множественное назначение» (Управление, Стрим, Кластер, Команда, Роль в команде — все поля необязательные и по умолчанию пустые) создаёт задачу каждому пользователю, у которого есть связка, подходящая под все заполненные условия (незаполненные поля игнорируются); если исполнитель выбран — создаётся одна задача на него; без исполнителя и без заполненных полей фильтра задача не создаётся
- Единый современный интерфейс: тёмная тема по умолчанию и светлая, карточки разделов, наглядная статистика задач, аккуратные статусы-бейджи, карточки связок оргструктуры, адаптивная мобильная вёрстка и оформленная страница входа (стили в `src/main/resources/META-INF/resources/public/styles/app.css`)
- Push-уведомления в браузере: при назначении задачи (создание или переназначение) исполнителю приходит всплывающее уведомление браузера через Vaadin Push и Notification API; колокольчик в шапке включает и выключает уведомления (состояние хранится в браузере: заполненный синий колокольчик — уведомления включены, перечёркнутый — выключены)
- Фильтры: все / активные / в работе / выполненные, по исполнителю, по родительской задаче; поиск по названию; подсветка просроченных; сводка; сортировка
- Справочники в БД: **Управление** (`divisions`), **Стрим** (`streams`), **Кластер** (`clusters`), **Команда** (`teams`), **Роли в команде** (`team_roles`), **Роли в приложении** (`app_roles`); иерархия Управление → Стрим → Кластер → Команда, начальные значения и комментарии к таблицам создаются автоматически
- Всё хранится в PostgreSQL (таблицы `tasks`, `app_users`, `task_comments` и справочники)

## Демо-учётки

| Логин | Пароль | Роль |
|-------|--------|------|
| `admin` | из `app.admin.password` | Администратор |
| `manager` | `Manager2026!` | Руководитель |
| `executor1` | `Exec2026!` | Исполнитель |
| `executor2` | `Exec2026!` | Исполнитель |

## Структура

```
src/main/java/com/example/taskmanager/
├── TaskManagerApplication.java
├── config/AppShell.java           # AppShellConfigurator: @StyleSheet(Aura.STYLESHEET + public/styles/app.css), @Push, @ColorScheme(DARK)
├── config/DataInitializer.java    # сид демо-задач и пользователей
├── model/Task.java                # @Entity tasks (+ assignee, createdBy, parent, status)
├── model/Priority.java
├── model/TaskStatus.java          # ASSIGNED / IN_PROGRESS / DONE (Назначено / В работе / Выполнено)
├── model/ThemeMode.java           # DARK / LIGHT (тема интерфейса)
├── model/AppUser.java             # @Entity app_users: ФИО, email, логин, пароль, тема, роль в приложении + связки orgLinks (OneToMany)
├── model/UserOrgLink.java         # @Entity user_org_links: user_id + division_id, stream_id, cluster_id, team_id, team_role_id
├── model/Role.java                # ADMIN / MANAGER / EXECUTOR (русские подписи)
├── model/TaskComment.java         # @Entity task_comments
├── model/Division.java            # @Entity divisions — справочник «Управление»
├── model/Stream.java              # @Entity streams — справочник «Стрим» (→ управление)
├── model/Cluster.java             # @Entity clusters — справочник «Кластер» (→ стрим)
├── model/Team.java                # @Entity teams — справочник «Команда» (→ кластер)
├── model/TeamRole.java            # @Entity team_roles — справочник «Роли в команде»
├── model/AppRole.java             # @Entity app_roles — справочник «Роли в приложении» (ADMIN / MANAGER / EXECUTOR)
├── repository/TaskRepository.java
├── repository/AppUserRepository.java
├── repository/TaskCommentRepository.java
├── repository/DivisionRepository.java
├── repository/StreamRepository.java
├── repository/ClusterRepository.java
├── repository/TeamRepository.java
├── repository/TeamRoleRepository.java
├── repository/AppRoleRepository.java
├── repository/UserOrgLinkRepository.java
├── security/SecurityConfig.java   # Spring Security + VaadinSecurityConfigurer
├── service/TaskService.java       # видимость и права по ролям, события назначения задач
├── service/TaskAssignedEvent.java # событие «задача назначена пользователю»
├── service/NotificationHub.java   # доставка браузерных уведомлений через Vaadin Push
├── service/UserScopeService.java  # область видимости пользователей для роли Руководитель (по связкам оргструктуры)
├── service/CurrentUserService.java
└── views/
    ├── BaseView.java              # верхняя панель: навигация, «Вы: …», переключатель темы, «Выйти»
    ├── LoginView.java             # @Route("login"), @AnonymousAllowed
    ├── MainView.java              # @Route(""), @RolesAllowed({"ADMIN","MANAGER","EXECUTOR"})
    ├── UsersView.java             # @Route("users"), @RolesAllowed({"ADMIN","MANAGER"})
    ├── ProfileView.java           # @Route("profile"), смена пароля и профиля
    ├── OrgFields.java             # 5 связанных ComboBox одной связки (каскад Управление → Стрим → Кластер → Команда + роль в команде)
    ├── OrgFilterFields.java       # 5 независимых необязательных ComboBox-фильтров для «Множественного назначения»
    ├── OrgLinkCell.java           # карточки связок оргструктуры (Пользователи и Профиль)
```

## Версионирование

Версия проекта хранится в `pom.xml` (`<version>`) и автоматически подставляется в шапку приложения
(`app.version=@project.version@`). **Каждый коммит обязан увеличивать версию** — перед коммитом:

```bash
./scripts/bump-version.sh patch   # исправления, мелкие правки, документация, инфраструктура
./scripts/bump-version.sh minor   # новая функциональность (сбрасывает patch в 0)
./scripts/bump-version.sh major   # несовместимые/крупные изменения (сбрасывает minor и patch)
git add pom.xml ...
git commit ...
```

Правило контролируется pre-commit хуком из репозитория (`scripts/git-hooks/pre-commit`):
если версия в `pom.xml` не изменилась относительно HEAD, коммит отклоняется.
Включить хук в клоне: `git config core.hooksPath scripts/git-hooks`.

После `git push` каждый коммит оформляется новым GitHub-релизом с описанием изменений:

```bash
./scripts/release.sh "v1.1.1 — краткое название" "Описание изменений (Markdown)"
```

Скрипт берёт версию из `pom.xml`, проверяет, что `HEAD` отправлен в `origin`,
создаёт аннотированный тег `vX.Y.Z` и GitHub Release с указанным описанием.

## Запуск (dev)

Конфигурация — `src/main/resources/application.properties` (лежит в репозитории; секретов в ней нет):
по умолчанию подключается к `jdbc:postgresql://localhost:5432/vaadin_tasks` под `vaadin`,
а пароль БД и пароль администратора берутся из переменных окружения `DB_PASSWORD` и
`APP_ADMIN_PASSWORD` (можно переопределить также `DB_URL`, `DB_USERNAME`, `APP_ADMIN_USERNAME`).
Для другой базы достаточно поправить значения в файле или задать эти переменные.

```bash
export JAVA_HOME=$HOME/tools/jdk25
export PATH=$JAVA_HOME/bin:$HOME/tools/maven/bin:$PATH
export PATH=$HOME/.hermes/tools/node-26.12.1-linux-x64/bin:$PATH
cd ~/vaadin-taskmanager
mvn spring-boot:run
```

## Продакшн-сборка

```bash
mvn -Pproduction clean package -DskipTests
systemctl --user restart vaadin-taskmanager
```

## База данных

PostgreSQL 16 установлен user-локально в `~/pgsql`, данные — `~/pgdata`,
порт 127.0.0.1:5432, база `vaadin_tasks`, пользователь `vaadin`.
Реквизиты подключения — в `src/main/resources/application.properties`
(`spring.datasource.*`, `app.admin.*`); пароли на сервере передаются через переменные окружения
`DB_PASSWORD` / `APP_ADMIN_PASSWORD` в systemd-юните `vaadin-taskmanager.service`.

### Таблицы-справочники

Создаются Hibernate (`ddl-auto=update`), заполняются идемпотентно в `DataInitializer`
по наименованию/коду; в БД им заданы комментарии (`COMMENT ON TABLE/COLUMN`).

| Справочник | Таблица | Поля | Начальные значения |
|---|---|---|---|
| Управление | `divisions` | `id`, `name` (уник.), `description` | дополнительный офис "Крымский региональный центр" в г. Симферополе; ИГК/ Айтибазис; ИГК/ Департамент поддержки прикладных систем и сервисов; ИГК/ Неофлекс; ИГК/ Орбита Эмплай; ИГК/ Софт Трейд; отдел ИТ; Управление сопровождения и эксплуатации систем корпоративного бизнеса |
| Стрим | `streams` | `id`, `name` (уник.), `description`, `division_id` → `divisions` (может быть пустым) | Сопровождение брокерских, инвестиционных, кредитных и CRM-сервисов (УСиЭСКБ); Сопровождение систем КИБ (УСиЭСКБ); Сопровождение систем СМБ (УСиЭСКБ) |
| Кластер | `clusters` | `id`, `name` (уник.), `description`, `stream_id` → `streams` (может быть пустым) | Брокерское обслуживание, Инвестиционный и кредитно-депозитный бизнес, Кластер корпоративного CRM и сервисов управления данными ЮЛ |
| Команда | `teams` | `id`, `name` (уник.), `description`, `cluster_id` → `clusters` (может быть пустым) | 50 значений: от «Агентский канал и сервисы для бизнеса прикладное сопровождение» до «ЭДО КИБ прикладное сопровождение» (полный список — `DataInitializer.TEAM_NAMES`) |
| Роли в команде | `team_roles` | `id`, `name` (уник.), `description` | ИТ-куратор стрима, ИТ-лидер кластера, ИТ-лидер команды, ИТ-лидер стрима, Куратор стрима, Лидер Кластера, Лидер команды, Лидер стрима, Участник команды, Участник команды/Скрам-мастер, Участник стрима, Участник стрима/Скрам-мастер |
| Роли в приложении | `app_roles` | `id`, `code` (уник.), `name` (уник.), `description` | ADMIN — Администратор, MANAGER — Руководитель, EXECUTOR — Исполнитель |

Пользователи (`app_users`) имеют роль в приложении (`app_role_id`) и **несколько связок
оргструктуры** в таблице `user_org_links`: `user_id`, `division_id`, `stream_id`, `cluster_id`,
`team_id`, `team_role_id` (внешние ключи; `division_id` и `cluster_id` могут быть пустыми,
`stream_id`, `team_id`, `team_role_id` — NOT NULL). При миграции старой БД значения
`app_users.division_id/stream_id/cluster_id/team_id/team_role_id` переносятся в первую связку
пользователя, после чего эти колонки удаляются; ещё более старые `stream`/`role` также
конвертируются автоматически.
В интерфейсе (диалог пользователя) связки добавляются, редактируются и удаляются отдельно;
в каждой связке справочники выбираются каскадом: Управление → Стрим → Кластер → Команда,
отдельно — роль в команде. Управление и Кластер можно очистить (кнопка ×): без управления
показываются все стримы, без кластера — все команды. В «Профиле» связки отображаются
только для чтения.

### Развёртывание на новой базе (пример для PostgreSQL на Windows/Linux)

```sql
CREATE ROLE tmuser WITH LOGIN PASSWORD 'tmuser_p';
CREATE DATABASE tmbase OWNER tmuser;
```

Дальше подключаться **к базе `tmbase`** (`psql -U postgres -d tmbase`), иначе схема создастся
в базе `postgres` и приложение молча сядет в `public`:

```sql
CREATE SCHEMA tmschema AUTHORIZATION tmuser;
GRANT USAGE, CREATE ON SCHEMA tmschema TO tmuser;
ALTER ROLE tmuser IN DATABASE tmbase SET search_path TO tmschema, public;
```

В `src/main/resources/application.properties` поправить `spring.datasource.url` на
`jdbc:postgresql://localhost:5432/tmbase`, `spring.datasource.username=tmuser`,
`spring.datasource.password=tmuser_p` (или задать `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`).
Таблицы, автоинкрементный `task_number`, демо-пользователи и задачи создаются автоматически
при первом запуске (`ddl-auto=update` + `DataInitializer`). Если база уже была создана старой
версией приложения, колонка `tasks.task_number` при старте автоматически станет автоинкрементной.

Управление:

```bash
systemctl --user status postgresql vaadin-taskmanager
psql -h 127.0.0.1 -U vaadin -d vaadin_tasks -c '\dt'
```

При первом запуске создаётся пользователь `admin` с паролем из `app.admin.password`
(или случайный, если свойство пустое — он печатается в лог).

## Доступ

**https://agent.4smike.com** — HTTPS с сертификатом Let's Encrypt (авто-обновление Caddy).

Схема: Caddy (`~/tools/caddy/caddy`, systemd-юнит `caddy.service`, `~/caddy/Caddyfile`)
слушает 80/443, делает редирект HTTP→HTTPS и проксирует на приложение
`127.0.0.1:8080`. Приложение наружу не смотрит (только loopback),
управляется юнитом `~/.config/systemd/user/vaadin-taskmanager.service`.
Сертификаты Caddy хранит в `~/.local/share/caddy` и продлевает сам.
