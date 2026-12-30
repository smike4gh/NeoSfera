package com.example.taskmanager.views;

import com.example.taskmanager.config.BuildInfo;
import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Priority;
import com.example.taskmanager.model.Role;
import com.example.taskmanager.model.Task;
import com.example.taskmanager.model.TaskComment;
import com.example.taskmanager.model.TaskStatus;
import com.example.taskmanager.model.UserOrgLink;
import com.example.taskmanager.repository.ClusterRepository;
import com.example.taskmanager.repository.DivisionRepository;
import com.example.taskmanager.repository.StreamRepository;
import com.example.taskmanager.repository.TeamRepository;
import com.example.taskmanager.repository.TeamRoleRepository;
import com.example.taskmanager.service.CurrentUserService;
import com.example.taskmanager.service.TaskService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.contextmenu.ContextMenu;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.renderer.ComponentRenderer;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Route("")
@PageTitle("Менеджер задач NeoSfera")
@RolesAllowed({"ADMIN", "MANAGER", "EXECUTOR"})
public class MainView extends BaseView {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy", new Locale("ru"));
    private static final DateTimeFormatter COMPLETED_FMT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", new Locale("ru"));

    private final TaskService service;
    private final CurrentUserService currentUsers;
    private final DivisionRepository divisionRepo;
    private final StreamRepository streamRepo;
    private final ClusterRepository clusterRepo;
    private final TeamRepository teamRepo;
    private final TeamRoleRepository teamRoleRepo;
    private final Grid<Task> grid = new Grid<>(Task.class, false);
    private final Div statsRow = new Div();
    private final TextField searchField = new TextField();
    private final ComboBox<AppUser> assigneeFilter = new ComboBox<>("Исполнитель");
    private final ComboBox<AppUser> initiatorFilter = new ComboBox<>("Инициатор");
    private final ComboBox<Task> parentFilter = new ComboBox<>("Родительская задача");
    private final ComboBox<String> managerRoleFilter = new ComboBox<>("Фильтр");
    private String currentFilter = "Все";
    private List<Long> assigneeFilterIds = List.of();
    private List<Long> initiatorFilterIds = List.of();
    private List<Long> parentFilterIds = List.of();
    private final Map<Long, Integer> depthById = new HashMap<>();
    private final Map<Long, int[]> childStats = new HashMap<>();
    private final Set<Long> collapsedIds = new HashSet<>();
    private final Set<Long> parentIdsInView = new HashSet<>();

    public MainView(TaskService service, CurrentUserService currentUsers, BuildInfo buildInfo,
                    DivisionRepository divisionRepo, StreamRepository streamRepo,
                    ClusterRepository clusterRepo, TeamRepository teamRepo,
                    TeamRoleRepository teamRoleRepo) {
        super(currentUsers, buildInfo);
        this.service = service;
        this.currentUsers = currentUsers;
        this.divisionRepo = divisionRepo;
        this.streamRepo = streamRepo;
        this.clusterRepo = clusterRepo;
        this.teamRepo = teamRepo;
        this.teamRoleRepo = teamRoleRepo;
        AppUser user = currentUsers.get();

        add(buildTopBar(MainView.class));
        add(buildHeading(user));
        if (user != null && !service.canCreate(user)) {
            Span hint = new Span("Вам назначены задачи. Меняйте статус в колонке «Статус».");
            hint.addClassName("app-card-hint");
            add(hint);
        }
        statsRow.addClassName("app-stats");
        add(statsRow);
        add(buildToolbar(user), buildTableCard(user));
        refresh(user);
    }

    private HorizontalLayout buildHeading(AppUser user) {
        String subtitle = user == null ? ""
                : user.displayName() + " · " + user.getRole().getLabel()
                + " · " + assigneeTeamRoles(user);
        Button add = null;
        if (service.canCreate(user)) {
            add = new Button("Создать задачу", new Icon(VaadinIcon.PLUS));
            add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            add.addClassName("app-primary");
            add.addClickListener(e -> openTaskDialog(null, user));
        }
        return buildPageHeading("Задачи", subtitle, add);
    }

    private Div buildTableCard(AppUser user) {
        Div card = new Div(buildGrid(user));
        card.addClassName("app-table-card");
        card.setWidthFull();
        return card;
    }

    private HorizontalLayout buildToolbar(AppUser user) {
        boolean roleFilterAllowed = user != null
                && (user.getRole() == Role.MANAGER || user.getRole() == Role.ADMIN);
        assigneeFilter.setItemLabelGenerator(AppUser::displayName);
        assigneeFilter.setPlaceholder("Все исполнители");
        assigneeFilter.setClearButtonVisible(true);
        assigneeFilter.setWidth("230px");
        assigneeFilter.addValueChangeListener(e -> {
            if (e.isFromClient()) {
                refresh(currentUsers.get());
            }
        });

        initiatorFilter.setItemLabelGenerator(AppUser::displayName);
        initiatorFilter.setPlaceholder("Все инициаторы");
        initiatorFilter.setClearButtonVisible(true);
        initiatorFilter.setWidth("230px");
        initiatorFilter.addValueChangeListener(e -> {
            if (e.isFromClient()) {
                refresh(currentUsers.get());
            }
        });

        parentFilter.setItemLabelGenerator(Task::getTitle);
        parentFilter.setPlaceholder("Все");
        parentFilter.setClearButtonVisible(true);
        parentFilter.setWidth("240px");
        parentFilter.addValueChangeListener(e -> {
            if (e.isFromClient()) {
                refresh(currentUsers.get());
            }
        });

        searchField.setLabel("Поиск");
        searchField.setPlaceholder("Название задачи…");
        searchField.setClearButtonVisible(true);
        searchField.setValueChangeMode(ValueChangeMode.LAZY);
        searchField.addValueChangeListener(e -> refresh(currentUsers.get()));
        searchField.addClassName("app-search-field");

        HorizontalLayout toolbar = new HorizontalLayout();
        if (roleFilterAllowed) {
            managerRoleFilter.setItems("Все", "Я исполнитель", "Я инициатор");
            managerRoleFilter.setValue("Все");
            managerRoleFilter.setWidth("230px");
            managerRoleFilter.setClearButtonVisible(false);
            managerRoleFilter.addValueChangeListener(e -> {
                if (e.isFromClient()) {
                    refresh(currentUsers.get());
                }
            });
            toolbar.add(managerRoleFilter);
        }
        toolbar.add(searchField);
        toolbar.addClassName("app-toolbar");
        toolbar.setAlignItems(FlexComponent.Alignment.END);
        return toolbar;
    }

    private Grid<Task> buildGrid(AppUser user) {
        boolean executor = user != null && user.getRole() == Role.EXECUTOR;
        grid.addClassName("tasks-grid");
        grid.setWidthFull();
        grid.setHeight("auto");
        grid.setAllRowsVisible(true);

        grid.addColumn(t -> t.getNumber() == null ? "" : t.getNumber())
                .setHeader("№").setSortable(true)
                .setComparator(t -> t.getNumber() == null ? Long.MAX_VALUE : t.getNumber())
                .setWidth("72px").setFlexGrow(0);

        grid.addComponentColumn(task -> {
            boolean canChange = service.canChangeStatus(task, user)
                    && (!task.isDone() || service.canReopenCompleted(user));
            String statusClass = statusIconClass(task.getStatus());
            Icon statusIcon = new Icon(statusIcon(task.getStatus()));
            statusIcon.addClassName("status-icon");
            statusIcon.addClassName(statusClass);
            statusIcon.getElement().setAttribute("title", task.getStatus().getLabel());
            statusIcon.getElement().setAttribute("aria-label", task.getStatus().getLabel());
            if (!canChange) {
                Div holder = new Div(statusIcon);
                holder.addClassName("status-icon-static");
                return holder;
            }
            Button statusButton = new Button(statusIcon);
            statusButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            statusButton.addClassName("app-ghost");
            statusButton.addClassName("status-btn");
            statusButton.getElement().setAttribute("title", task.getStatus().getLabel());
            statusButton.getElement().setAttribute("aria-label", "Статус: " + task.getStatus().getLabel());
            ContextMenu statusMenu = new ContextMenu(statusButton);
            statusMenu.setOpenOnClick(true);
            for (TaskStatus st : TaskStatus.values()) {
                var statusItem = statusMenu.addItem(st.getLabel(), e -> {
                    if (service.changeStatus(task, st, user)) {
                        refresh(currentUsers.get());
                    }
                });
                if (st == TaskStatus.DONE && !task.isDone() && service.hasIncompleteSubtasks(task)) {
                    statusItem.setEnabled(false);
                }
            }
            return statusButton;
        }).setHeader("Статус").setWidth("96px").setFlexGrow(0);

        grid.addComponentColumn(task -> {
            Div box = new Div();
            box.getStyle().set("display", "flex").set("flex-direction", "column")
                    .set("line-height", "1.25");
            int depth = depthById.getOrDefault(task.getId(), 0);
            if (depth > 0) {
                box.getStyle().set("padding-left", (depth * 22) + "px");
            }
            Span title = new Span(task.getTitle());
            title.addClassName("task-title");
            title.getElement().setAttribute("title", task.getTitle() == null ? "" : task.getTitle());
            if (task.isDone()) {
                title.getStyle().set("text-decoration", "line-through")
                        .set("color", "var(--lumo-secondary-text-color)");
            }
            HorizontalLayout head = new HorizontalLayout();
            head.setPadding(false);
            head.setSpacing(false);
            head.setAlignItems(FlexComponent.Alignment.CENTER);
            if (parentIdsInView.contains(task.getId())) {
                boolean collapsed = collapsedIds.contains(task.getId());
                Button toggle = new Button(new Icon(collapsed ? VaadinIcon.ANGLE_RIGHT : VaadinIcon.ANGLE_DOWN));
                toggle.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_SMALL);
                toggle.addClassName("app-ghost");
                toggle.getElement().setAttribute("aria-label",
                        collapsed ? "Развернуть подзадачи" : "Свернуть подзадачи");
                toggle.getElement().setAttribute("title",
                        collapsed ? "Развернуть подзадачи" : "Свернуть подзадачи");
                toggle.getStyle()
                        .set("min-width", "0")
                        .set("padding", "0 4px 0 0")
                        .set("font-size", "16px")
                        .set("line-height", "1");
                toggle.addClickListener(e -> {
                    if (!collapsedIds.remove(task.getId())) {
                        collapsedIds.add(task.getId());
                    }
                    refresh(currentUsers.get());
                });
                head.add(toggle);
            }
            head.add(title);
            box.add(head);
            if (task.getDescription() != null && !task.getDescription().isBlank()) {
                String text = task.getDescription().trim();
                Span desc = new Span(text.length() > 120 ? text.substring(0, 120) + "…" : text);
                desc.addClassName("task-desc");
                desc.getElement().setAttribute("title", text);
                desc.getStyle()
                        .set("font-size", "var(--lumo-font-size-xs)")
                        .set("color", "var(--lumo-secondary-text-color)");
                box.add(desc);
            }
            return box;
        }).setHeader("Задача").setSortable(true).setComparator(Task::getTitle).setFlexGrow(3);

        if (!executor) {
            grid.addComponentColumn(task -> {
                int[] st = childStats.get(task.getId());
                if (st == null || st[0] == 0) {
                    return new Span("");
                }
                ProgressBar bar = new ProgressBar();
                bar.setValue((double) st[1] / st[0]);
                bar.setMinWidth("40px");
                bar.getStyle().set("margin", "0");
                Span text = new Span(st[1] + "/" + st[0]);
                text.getStyle()
                        .set("font-size", "var(--lumo-font-size-xs)")
                        .set("color", "var(--lumo-secondary-text-color)");
                HorizontalLayout progress = new HorizontalLayout(bar, text);
                progress.setAlignItems(FlexComponent.Alignment.CENTER);
                progress.setSpacing(false);
                progress.getStyle().set("gap", "6px");
                return progress;
            }).setHeader("Прогресс").setWidth("104px").setFlexGrow(0);
        }

        grid.addComponentColumn(task -> {
            Priority priority = task.getPriority() == null ? Priority.MEDIUM : task.getPriority();
            String label = priority.getLabel();
            Span icon = new Span(label.substring(0, 1));
            icon.addClassName("priority-icon");
            icon.addClassName(priorityIconClass(priority));
            icon.getElement().setAttribute("title", label);
            icon.getElement().setAttribute("aria-label", label);
            Div box = new Div(icon);
            box.getStyle().set("display", "flex").set("justify-content", "center");
            return box;
        }).setHeader("Приоритет").setSortable(true)
                .setComparator(t -> t.getPriority().ordinal()).setWidth("126px").setFlexGrow(0);

        grid.addComponentColumn(task -> {
            Span due = new Span(task.getDueDate() == null ? "—" : DATE_FMT.format(task.getDueDate()));
            if (task.getDueDate() != null && !task.isDone()) {
                long daysLeft = ChronoUnit.DAYS.between(LocalDate.now(), task.getDueDate());
                String color;
                if (daysLeft < 0) {
                    color = "#c62828";                        // срок прошёл — красный
                } else if (daysLeft <= 1) {
                    color = "#c98a00";                        // остался 1 день (или сегодня) — жёлтый
                } else {
                    color = "#2e7d32";                        // больше 1 дня — зелёный
                }
                due.getStyle().set("color", color).set("font-weight", "600");
            }
            return due;
        }).setHeader("Срок").setSortable(true)
                .setComparator(t -> t.getDueDate() == null ? LocalDate.MAX : t.getDueDate())
                .setWidth("112px").setFlexGrow(0);

        grid.addColumn(task -> task.getCompletedAt() == null ? "—" : DATE_FMT.format(task.getCompletedAt().toLocalDate()))
                .setHeader("Дата исполнения").setSortable(true)
                .setComparator(t -> t.getCompletedAt() == null
                        ? LocalDate.MAX : t.getCompletedAt().toLocalDate())
                .setWidth("134px").setFlexGrow(0);

        if (!executor) {
            grid.addComponentColumn(task -> {
                AppUser assignee = task.getAssignee();
                if (assignee == null) {
                    return new Span("—");
                }
                Div box = new Div();
                box.addClassName("assignee-cell");
                Span name = new Span(assignee.displayName());
                name.addClassName("assignee-name");
                name.getElement().setAttribute("title", assignee.displayName());
                Span teamRole = new Span(assigneeTeamRoles(assignee));
                teamRole.addClassName("assignee-role");
                teamRole.getElement().setAttribute("title", teamRole.getText());
                box.add(name, teamRole);
                return box;
            }).setHeader("Исполнитель").setSortable(true)
                    .setComparator(t -> t.getAssignee() == null ? "" : t.getAssignee().displayName())
                    .setWidth("185px").setFlexGrow(0);
        }

        grid.addComponentColumn(task -> {
            AppUser creator = task.getCreatedBy();
            if (creator == null) {
                return new Span("—");
            }
            Div box = new Div();
            box.addClassName("assignee-cell");
            Span name = new Span(creator.displayName());
            name.addClassName("assignee-name");
            name.getElement().setAttribute("title", creator.displayName());
            String creatorTeamRole = assigneeTeamRoles(creator);
            Span teamRole = new Span(creatorTeamRole);
            teamRole.addClassName("assignee-role");
            teamRole.getElement().setAttribute("title", creatorTeamRole);
            box.add(name, teamRole);
            return box;
        }).setHeader("Инициатор").setSortable(true)
                .setComparator(t -> t.getCreatedBy() == null ? "" : t.getCreatedBy().displayName())
                .setWidth("185px").setFlexGrow(0);

        grid.addComponentColumn(task -> {
            VerticalLayout actions = new VerticalLayout();
            actions.addClassName("task-actions");
            actions.setPadding(false);
            actions.setSpacing(false);
            long count = service.commentCount(task);
            Button comment = new Button(new Icon(VaadinIcon.COMMENT_O));
            if (count > 0) {
                comment.setText(String.valueOf(count));
            }
            comment.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            comment.addClassName("app-ghost");
            comment.getElement().setAttribute("title", "Комментарии");
            comment.getElement().setAttribute("aria-label", count > 0
                    ? "Комментарии (" + count + ")" : "Комментарии");
            comment.addClickListener(e -> openComments(task, user));
            actions.add(comment);
            if (service.canEdit(task, user)) {
                Button edit = new Button(new Icon(VaadinIcon.EDIT));
                edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
                edit.addClassName("app-ghost");
                edit.getElement().setAttribute("title", "Изменить");
                edit.getElement().setAttribute("aria-label", "Изменить");
                edit.addClickListener(e -> openTaskDialog(task, user));
                actions.add(edit);
            } else if (service.canView(task, user)) {
                Button view = new Button(new Icon(VaadinIcon.EYE));
                view.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
                view.addClassName("app-ghost");
                view.getElement().setAttribute("title", "Просмотр");
                view.getElement().setAttribute("aria-label", "Просмотр");
                view.addClickListener(e -> openTaskDialog(task, user, true));
                actions.add(view);
            }
            if (service.isArchivable(task, user)) {
                Button archive = new Button(new Icon(VaadinIcon.ARCHIVE));
                archive.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
                archive.addClassName("app-ghost");
                archive.getElement().setAttribute("title", "В архив");
                archive.getElement().setAttribute("aria-label", "В архив");
                archive.addClickListener(e -> {
                    service.archive(task, user);
                    refresh(currentUsers.get());
                });
                actions.add(archive);
            }
            return actions;
        }).setHeader("").setWidth("64px").setFlexGrow(0);

        grid.addItemDoubleClickListener(event -> {
            Task task = event.getItem();
            if (task == null || user == null) {
                return;
            }
            boolean executorRole = user.getRole() == Role.EXECUTOR;
            if (!executorRole && service.canEdit(task, user)) {
                openTaskDialog(task, user);
            } else if (service.canView(task, user)) {
                openTaskDialog(task, user, true);
            }
        });

        return grid;
    }

    private void openComments(Task task, AppUser user) {
        if (!service.canComment(task, user)) {
            return;
        }
        Dialog dialog = new Dialog();
        dialog.setWidth("min(640px, 95vw)");
        dialog.setHeaderTitle("Комментарии: " + task.getTitle());

        VerticalLayout list = new VerticalLayout();
        list.addClassName("comments-list");
        list.setPadding(false);
        list.setSpacing(false);
        list.setWidthFull();
        list.getStyle()
                .set("gap", "8px")
                .set("max-height", "360px")
                .set("overflow-y", "auto")
                .set("overflow-x", "hidden");
        fillComments(list, task);

        TextArea input = new TextArea();
        input.setPlaceholder("Написать комментарий…");
        input.setWidthFull();
        input.setMinHeight("70px");

        Span error = new Span();
        error.addClassName("form-error");
        error.setVisible(false);

        Button send = new Button("Отправить");
        send.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button close = new Button("Закрыть", e -> dialog.close());

        send.addClickListener(e -> {
            String text = input.getValue() == null ? "" : input.getValue().trim();
            if (text.isEmpty()) {
                error.setText("Введите текст комментария");
                error.setVisible(true);
                return;
            }
            error.setVisible(false);
            if (service.addComment(task, user, text) == null) {
                error.setText("Не удалось добавить комментарий");
                error.setVisible(true);
                return;
            }
            input.clear();
            fillComments(list, task);
            refresh(currentUsers.get());
        });

        HorizontalLayout buttons = new HorizontalLayout(send, close);
        buttons.setAlignItems(FlexComponent.Alignment.CENTER);
        dialog.add(list, input, error, buttons);
        dialog.open();
    }

    private void fillComments(VerticalLayout list, Task task) {
        list.removeAll();
        List<TaskComment> comments = service.commentsFor(task);
        if (comments.isEmpty()) {
            Span empty = new Span("Комментариев пока нет");
            empty.getStyle().set("color", "var(--lumo-secondary-text-color)");
            list.add(empty);
            return;
        }
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
        for (TaskComment c : comments) {
            Div item = new Div();
            item.addClassName("comment-item");
            item.setWidthFull();
            item.getStyle()
                    .set("background", "var(--lumo-contrast-5pct)")
                    .set("border-radius", "8px")
                    .set("padding", "8px 12px")
                    .set("box-sizing", "border-box")
                    .set("max-width", "100%")
                    .set("overflow-wrap", "anywhere");

            String author = c.getAuthor() == null ? "—" : c.getAuthor().displayName();
            String when = c.getCreatedAt() == null ? "" : " · " + fmt.format(c.getCreatedAt());
            Span head = new Span(author + when);
            head.getStyle()
                    .set("font-size", "var(--lumo-font-size-xs)")
                    .set("color", "var(--lumo-secondary-text-color)");

            Div text = new Div(new Span(c.getText() == null ? "" : c.getText()));
            text.getStyle()
                    .set("white-space", "pre-wrap")
                    .set("overflow-wrap", "anywhere")
                    .set("word-break", "break-word")
                    .set("margin-top", "4px");

            item.add(head, text);
            list.add(item);
        }
    }

    private void openTaskDialog(Task task, AppUser user) {
        openTaskDialog(task, user, false);
    }

    private void openTaskDialog(Task task, AppUser user, boolean readOnly) {
        boolean creating = task == null;
        if (creating ? !service.canCreate(user)
                : (readOnly ? !service.canView(task, user) : !service.canEdit(task, user))) {
            return;
        }
        Dialog dialog = new Dialog();
        dialog.setWidth("min(760px, 95vw)");
        dialog.setHeaderTitle(creating ? "Новая задача"
                : (readOnly ? "Просмотр задачи № " : "Задача № ")
                + (task.getNumber() == null ? task.getId() : task.getNumber())
                + ": " + task.getTitle());

        TextField title = new TextField("Название");
        title.setRequiredIndicatorVisible(true);
        title.setWidthFull();
        title.setValue(creating ? "" : (task.getTitle() == null ? "" : task.getTitle()));

        TextArea description = new TextArea("Описание");
        description.setWidthFull();
        description.setMinHeight("90px");
        description.setValue(creating ? "" : (task.getDescription() == null ? "" : task.getDescription()));

        ComboBox<Priority> priority = new ComboBox<>("Приоритет", Priority.values());
        priority.setValue(creating ? Priority.MEDIUM : (task.getPriority() == null ? Priority.MEDIUM : task.getPriority()));
        priority.setWidthFull();
        applyPriorityColor(priority, priority.getValue());
        priority.addValueChangeListener(e -> applyPriorityColor(priority, e.getValue()));

        // В диалоге создания статус не выбирается: новая задача всегда «Назначено».
        ComboBox<TaskStatus> status = creating ? null : buildStatusCombo(task.getStatus());
        if (status != null && task.isDone()) {
            if (service.canReopenCompleted(user)) {
                status.setHelperText("Задачу можно вернуть в работу или другой статус");
            } else {
                status.setEnabled(false);
                status.setHelperText("Задачу в статусе «Выполнено» нельзя вернуть в другой статус");
            }
        }
        // In read-only view mode the executor (or any user who may change the status)
        // can still change the task status; DONE tasks stay read-only for executors.
        final boolean canChangeStatusInView = readOnly && status != null
                && service.canChangeStatus(task, user)
                && (!task.isDone() || service.canReopenCompleted(user));
        Component statusField = status;
        if (readOnly && !canChangeStatusInView) {
            TextField statusView = new TextField("Статус");
            statusView.setValue(task.getStatus() == null ? "" : task.getStatus().getLabel());
            statusView.setReadOnly(true);
            statusView.setWidthFull();
            applyStatusColor(statusView, task.getStatus());
            statusField = statusView;
        }

        DatePicker due = new DatePicker("Срок");
        due.setWidthFull();
        due.setHelperText("Необязательно. Прошедшую дату выбрать нельзя");
        if (!creating) {
            due.setValue(task.getDueDate());
        }
        due.addValueChangeListener(ev -> {
            LocalDate v = ev.getValue();
            boolean past = v != null && v.isBefore(LocalDate.now())
                    && (creating || task.getDueDate() == null || !v.equals(task.getDueDate()));
            due.setInvalid(past);
            if (past) {
                due.setErrorMessage("Дата не может быть в прошлом");
            }
        });

        TextField completedAt = new TextField("Дата исполнения");
        completedAt.setReadOnly(true);
        completedAt.setWidthFull();
        completedAt.setValue(!creating && task.getCompletedAt() != null
                ? task.getCompletedAt().format(COMPLETED_FMT) : "—");
        completedAt.setHelperText("Проставляется автоматически при переводе в «Выполнено»");

        List<AppUser> assignable = creating ? service.assignableFor(user) : service.assignableForEdit(task, user);
        ComboBox<AppUser> assignee = new ComboBox<>("Исполнитель");
        assignee.setItems(assignable);
        assignee.setItemLabelGenerator(MainView::assigneeLabel);
        assignee.setRenderer(new ComponentRenderer<>(u -> {
            VerticalLayout box = new VerticalLayout();
            box.setPadding(false);
            box.setSpacing(false);
            Span name = new Span(u.displayName());
            String contacts = assigneeContacts(u);
            if (!contacts.isEmpty()) {
                Span details = new Span(contacts);
                details.getStyle().set("font-size", "12px")
                        .set("color", "var(--lumo-secondary-text-color)");
                box.add(name, details);
            } else {
                box.add(name);
            }
            return box;
        }));
        assignee.setWidthFull();
        assignee.setPlaceholder("не выбран");
        assignee.setClearButtonVisible(true);
        if (!creating && task.getAssignee() != null && task.getAssignee().getId() != null) {
            assignable.stream()
                    .filter(u -> task.getAssignee().getId().equals(u.getId()))
                    .findFirst().ifPresent(assignee::setValue);
        }

        List<Task> parents = service.parentOptionsFor(task, user);
        ComboBox<Task> parent = new ComboBox<>("Родительская задача");
        parent.setItems(parents);
        parent.setItemLabelGenerator(MainView::parentTaskLabel);
        parent.setClearButtonVisible(true);
        parent.setPlaceholder("нет (верхнеуровневая)");
        parent.setWidthFull();
        if (!creating && task.getParent() != null && task.getParent().getId() != null) {
            parents.stream()
                    .filter(p -> task.getParent().getId().equals(p.getId()))
                    .findFirst().ifPresent(parent::setValue);
        }
        if (creating) {
            parent.addValueChangeListener(ev -> {
                if (ev.isFromClient() && ev.getValue() != null) {
                    Task source = ev.getValue();
                    title.setValue(source.getTitle() == null ? "" : source.getTitle());
                    description.setValue(source.getDescription() == null ? "" : source.getDescription());
                    priority.setValue(source.getPriority() == null ? Priority.MEDIUM : source.getPriority());
                    due.setValue(source.getDueDate());
                }
            });
        }

        final OrgFilterFields multi = creating
                ? new OrgFilterFields(divisionRepo, streamRepo, clusterRepo, teamRepo, teamRoleRepo, user)
                : null;
        if (creating && multi != null) {
            multi.setEnabled(assignee.getValue() == null);
            assignee.addValueChangeListener(ev -> {
                if (ev.isFromClient()) {
                    multi.setEnabled(assignee.getValue() == null);
                }
            });
        }

        Span error = new Span();
        error.addClassName("form-error");
        error.setVisible(false);

        Button save = new Button("Сохранить");
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        save.addClassName("app-primary");
        Button cancel = new Button(readOnly ? "Закрыть" : "Отмена", e -> dialog.close());
        cancel.addClassName("app-ghost");
        if (readOnly && !canChangeStatusInView) {
            save.setVisible(false);
        }

        if (readOnly && canChangeStatusInView) {
            save.addClickListener(e -> {
                TaskStatus newStatus = status.getValue();
                if (newStatus != null && newStatus != task.getStatus()) {
                    if (newStatus == TaskStatus.DONE && service.hasIncompleteSubtasks(task)) {
                        error.setText("Нельзя перевести задачу в «Выполнено», пока не выполнены все дочерние задачи");
                        error.setVisible(true);
                        return;
                    }
                    if (!service.changeStatus(task, newStatus, user)) {
                        error.setText("Не удалось изменить статус задачи");
                        error.setVisible(true);
                        return;
                    }
                }
                dialog.close();
                refresh(currentUsers.get());
            });
        }

        if (!readOnly) save.addClickListener(e -> {
            String newTitle = title.getValue() == null ? "" : title.getValue().trim();
            boolean hasMultiFilter = creating && multi != null;
            String problem = null;
            if (newTitle.isEmpty()) {
                problem = "Введите название задачи";
            } else if (assignee.getValue() == null && !hasMultiFilter) {
                problem = "Выберите исполнителя или заполните блок «Множественное назначение»";
            } else if (creating && assignee.getValue() != null && samePerson(assignee.getValue(), user)) {
                problem = "Нельзя назначить задачу самому себе";
            } else if (creating && parent.getValue() != null
                    && samePerson(parent.getValue().getCreatedBy(), user)) {
                problem = "Нельзя создать дочернюю задачу от родительской задачи, инициатором которой является сам пользователь";
            }
            if (problem == null && !creating && status != null
                    && status.getValue() == TaskStatus.DONE && !task.isDone()
                    && service.hasIncompleteSubtasks(task)) {
                problem = "Нельзя перевести задачу в «Выполнено», пока не выполнены все дочерние задачи";
            }
            LocalDate selectedDue = due.getValue();
            boolean dueInPast = selectedDue != null && selectedDue.isBefore(LocalDate.now());
            boolean dueChangedToPast = dueInPast && (creating || !selectedDue.equals(task.getDueDate()));
            if (problem == null && dueChangedToPast) {
                problem = "Срок задачи не может быть в прошлом — выберите сегодняшнюю или будущую дату либо оставьте поле пустым";
            }
            if (problem != null) {
                error.setText(problem);
                error.setVisible(true);
                return;
            }

            String desc = description.getValue() == null ? "" : description.getValue().trim();
            if (creating) {
                if (assignee.getValue() != null) {
                    Task created = new Task(null, newTitle, desc.isEmpty() ? null : desc,
                            priority.getValue(), due.getValue(), TaskStatus.ASSIGNED);
                    created.setAssignee(assignee.getValue());
                    created.setParent(parent.getValue());
                    service.add(created, user);
                } else {
                    List<AppUser> matched = service.usersMatchingOrgFilter(
                            multi.getDivision(), multi.getStreams(), multi.getClusters(),
                            multi.getTeams(), multi.getTeamRoles());
                    boolean matchedSelf = matched.stream().anyMatch(t -> samePerson(t, user));
                    List<AppUser> targets = matched.stream()
                            .filter(t -> !samePerson(t, user))
                            .collect(Collectors.toList());
                    if (targets.isEmpty()) {
                        error.setText(matchedSelf
                                ? "Нельзя назначить задачу самому себе — выберите других исполнителей"
                                : "По заданным условиям множественного назначения не найден ни один пользователь");
                        error.setVisible(true);
                        return;
                    }
                    for (AppUser targetUser : targets) {
                        Task created = new Task(null, newTitle, desc.isEmpty() ? null : desc,
                                priority.getValue(), due.getValue(), TaskStatus.ASSIGNED);
                        created.setAssignee(targetUser);
                        created.setParent(parent.getValue());
                        service.add(created, user);
                    }
                }
            } else {
                Task changes = new Task();
                changes.setId(task.getId());
                changes.setTitle(newTitle);
                changes.setDescription(desc.isEmpty() ? null : desc);
                changes.setPriority(priority.getValue());
                changes.setDueDate(due.getValue());
                if (status != null) {
                    changes.setStatus(status.getValue());
                }
                changes.setAssignee(assignee.getValue());
                changes.setParent(parent.getValue());
                if (!service.update(changes, user)) {
                    error.setText("Недостаточно прав для изменения задачи");
                    error.setVisible(true);
                    return;
                }
            }
            dialog.close();
            refresh(currentUsers.get());
        });

        if (readOnly) {
            title.setReadOnly(true);
            description.setReadOnly(true);
            priority.setReadOnly(true);
            due.setReadOnly(true);
            assignee.setReadOnly(true);
            parent.setReadOnly(true);
            if (status != null && !canChangeStatusInView) {
                status.setReadOnly(true);
                status.setEnabled(false);
            }
        }

        FormLayout form = new FormLayout();
        form.addClassName("app-form");
        form.add(title, description, priority, due);
        form.setColspan(title, 2);
        form.setColspan(description, 2);
        if (statusField != null) {
            form.add(statusField, assignee);
            form.add(parent, completedAt);
        } else {
            form.add(assignee, parent);
        }
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("560px", 2));
        form.getStyle().set("width", "100%");

        Component multiBlock = null;
        if (creating && multi != null) {
            VerticalLayout multiBox = new VerticalLayout();
            multiBox.addClassName("multi-box");
            multiBox.setPadding(false);
            multiBox.setSpacing(false);
            Span multiTitle = new Span("Множественное назначение");
            multiTitle.addClassName("section-title");
            Span multiHint = new Span("Если исполнитель не выбран, задача создастся всем подходящим пользователям, кроме вас. "
                    + "Управление заполнено из вашего профиля. "
                    + "Остальные поля поддерживают множественный выбор; пустое поле означает все значения справочника. "
                    + "Поля, ограниченные вашей ролью в структуре, уже заполнены из профиля и недоступны для изменения.");
            multiHint.addClassName("section-hint");
            multiBox.add(multiTitle, multiHint, multi.getTreeComponent());
            multiBlock = multiBox;
        }
        Button commentsButton = null;
        if (!creating && task != null && service.canComment(task, user)) {
            commentsButton = new Button("Комментарии", new Icon(VaadinIcon.COMMENT_O));
            commentsButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            commentsButton.addClassName("app-ghost");
            commentsButton.addClickListener(e -> openComments(task, user));
        }
        HorizontalLayout buttons = new HorizontalLayout();
        if (commentsButton != null) {
            buttons.add(commentsButton);
        }
        buttons.add(cancel, save);
        buttons.addClassName("dialog-actions");
        buttons.setWidthFull();
        buttons.setJustifyContentMode(FlexComponent.JustifyContentMode.END);
        if (multiBlock != null) {
            dialog.add(form, multiBlock, error, buttons);
        } else {
            dialog.add(form, error, buttons);
        }
        dialog.open();
    }

    private static String parentTaskLabel(Task t) {
        Long num = t.getNumber() == null ? t.getId() : t.getNumber();
        String title = t.getTitle() == null ? "" : t.getTitle();
        return num == null ? title : "№ " + num + " — " + title;
    }

    private static boolean samePerson(AppUser a, AppUser b) {
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }

    private static String assigneeContacts(AppUser u) {
        String login = u.getUsername() == null ? "" : u.getUsername().trim();
        String email = u.getEmail() == null ? "" : u.getEmail().trim();
        if (!login.isEmpty() && !email.isEmpty()) {
            return login + ", " + email;
        }
        return !login.isEmpty() ? login : email;
    }

    private static String assigneeLabel(AppUser u) {
        String contacts = assigneeContacts(u);
        return contacts.isEmpty() ? u.displayName() : u.displayName() + " (" + contacts + ")";
    }

    private ComboBox<TaskStatus> buildStatusCombo(TaskStatus initial) {
        ComboBox<TaskStatus> status = new ComboBox<>("Статус", TaskStatus.values());
        status.setValue(initial == null ? TaskStatus.ASSIGNED : initial);
        status.setWidthFull();
        applyStatusColor(status, status.getValue());
        status.addValueChangeListener(e -> applyStatusColor(status, e.getValue()));
        return status;
    }

    private static void applyPriorityColor(Component field, Priority priority) {
        if (field == null) {
            return;
        }
        clearColorClasses(field, "field-priority-high", "field-priority-medium", "field-priority-low");
        String cls = "field-priority-medium";
        if (priority == Priority.HIGH) {
            cls = "field-priority-high";
        } else if (priority == Priority.LOW) {
            cls = "field-priority-low";
        }
        field.getElement().getClassList().add(cls);
    }

    private static void applyStatusColor(Component field, TaskStatus status) {
        if (field == null) {
            return;
        }
        clearColorClasses(field, "field-status-assigned", "field-status-progress", "field-status-done");
        String cls = "field-status-assigned";
        if (status == TaskStatus.IN_PROGRESS) {
            cls = "field-status-progress";
        } else if (status == TaskStatus.DONE) {
            cls = "field-status-done";
        }
        field.getElement().getClassList().add(cls);
    }

    private static void clearColorClasses(Component field, String... classes) {
        for (String cls : classes) {
            field.getElement().getClassList().remove(cls);
        }
    }

    private void refresh(AppUser user) {
        if (user == null) {
            return;
        }
        List<Task> visible = service.visibleFor(user);
        updateFilterOptions(visible);
        String filter = currentFilter == null ? "Все" : currentFilter;
        String query = searchField.getValue() == null ? "" : searchField.getValue().trim().toLowerCase();
        AppUser assigneeValue = assigneeFilter.getValue();
        AppUser initiatorValue = initiatorFilter.getValue();
        Task parentValue = parentFilter.getValue();

        String managerRole = managerRoleFilter.getValue();
        List<Task> items = visible.stream()
                .filter(t -> matchesFilter(t, filter))
                .filter(t -> !"Я исполнитель".equals(managerRole) || samePerson(t.getAssignee(), user))
                .filter(t -> !"Я инициатор".equals(managerRole) || samePerson(t.getCreatedBy(), user))
                .filter(t -> assigneeValue == null
                        || (t.getAssignee() != null && assigneeValue.getId() != null
                        && assigneeValue.getId().equals(t.getAssignee().getId())))
                .filter(t -> initiatorValue == null
                        || (t.getCreatedBy() != null && initiatorValue.getId() != null
                        && initiatorValue.getId().equals(t.getCreatedBy().getId())))
                .filter(t -> parentValue == null || parentValue.getId() == null
                        || (t.getParent() != null && parentValue.getId().equals(t.getParent().getId()))
                        || parentValue.getId().equals(t.getId()))
                .filter(t -> query.isEmpty() || t.getTitle().toLowerCase().contains(query))
                .collect(Collectors.toList());
        // Default order: nearest due date first (tasks without a due date go last).
        items.sort(java.util.Comparator
                .comparing((Task t) -> t.getDueDate() == null ? LocalDate.MAX : t.getDueDate())
                .thenComparing(t -> t.getPriority().ordinal(), java.util.Comparator.reverseOrder())
                .thenComparing(t -> t.getId() == null ? Long.MAX_VALUE : t.getId()));

        computeChildStats(visible);
        grid.setItems(flatten(items));

        long active = visible.stream().filter(t -> !t.isDone()).count();
        long done = visible.stream().filter(Task::isDone).count();
        long overdue = visible.stream().filter(Task::isOverdue).count();
        long inProgress = visible.stream().filter(t -> t.getStatus() == TaskStatus.IN_PROGRESS).count();
        statsRow.removeAll();
        statsRow.add(statChip("Всего", visible.size(), "", "Все", currentFilter),
                statChip("Активные", active, "stat-active", "Активные", currentFilter),
                statChip("В работе", inProgress, "stat-progress", "В работе", currentFilter),
                statChip("Выполнено", done, "stat-done", "Выполненные", currentFilter),
                statChip("Просрочено", overdue, "stat-overdue", "Просрочено", currentFilter));
    }

    /** Keeps assignee/parent filter options in sync with the tasks this user can see. */
    private void updateFilterOptions(List<Task> visible) {
        List<AppUser> assignees = new ArrayList<>();
        Set<Long> seenUsers = new HashSet<>();
        for (Task t : visible) {
            AppUser a = t.getAssignee();
            if (a != null && a.getId() != null && seenUsers.add(a.getId())) {
                assignees.add(a);
            }
        }
        List<Long> ids = assignees.stream().map(AppUser::getId).collect(Collectors.toList());
        if (!ids.equals(assigneeFilterIds)) {
            AppUser prev = assigneeFilter.getValue();
            assigneeFilter.setItems(assignees);
            assigneeFilterIds = ids;
            if (prev != null) {
                assigneeFilter.setValue(assignees.stream()
                        .filter(u -> Objects.equals(u.getId(), prev.getId()))
                        .findFirst().orElse(null));
            }
        }

        List<AppUser> initiators = new ArrayList<>();
        Set<Long> seenInitiators = new HashSet<>();
        for (Task t : visible) {
            AppUser c = t.getCreatedBy();
            if (c != null && c.getId() != null && seenInitiators.add(c.getId())) {
                initiators.add(c);
            }
        }
        List<Long> iids = initiators.stream().map(AppUser::getId).collect(Collectors.toList());
        if (!iids.equals(initiatorFilterIds)) {
            AppUser prev = initiatorFilter.getValue();
            initiatorFilter.setItems(initiators);
            initiatorFilterIds = iids;
            if (prev != null) {
                initiatorFilter.setValue(initiators.stream()
                        .filter(u -> Objects.equals(u.getId(), prev.getId()))
                        .findFirst().orElse(null));
            }
        }

        List<Task> parents = new ArrayList<>();
        Set<Long> seenParents = new HashSet<>();
        for (Task t : visible) {
            Task p = t.getParent();
            if (p != null && p.getId() != null && seenParents.add(p.getId())) {
                parents.add(p);
            }
        }
        parents.sort(java.util.Comparator.comparing(Task::getTitle,
                String.CASE_INSENSITIVE_ORDER));
        List<Long> pids = parents.stream().map(Task::getId).collect(Collectors.toList());
        if (!pids.equals(parentFilterIds)) {
            Task prev = parentFilter.getValue();
            parentFilter.setItems(parents);
            parentFilterIds = pids;
            if (prev != null) {
                parentFilter.setValue(parents.stream()
                        .filter(p -> Objects.equals(p.getId(), prev.getId()))
                        .findFirst().orElse(null));
            }
        }
    }

    /** Matches a task against the «Показать» filter value (classic switch, Java 11 syntax). */
    private boolean matchesFilter(Task task, String filter) {
        if (filter == null) {
            return true;
        }
        switch (filter) {
            case "Активные":
                return !task.isDone();
            case "В работе":
                return task.getStatus() == TaskStatus.IN_PROGRESS;
            case "Выполненные":
                return task.isDone();
            case "Просрочено":
                return task.isOverdue();
            default:
                return true;
        }
    }

    /** Orders rows as a tree: each child directly follows its parent, indented by depth. */
    private List<Task> flatten(List<Task> items) {
        Map<Long, Task> byId = new HashMap<>();
        Map<Long, List<Task>> children = new HashMap<>();
        List<Task> roots = new ArrayList<>();
        depthById.clear();
        for (Task t : items) {
            byId.put(t.getId(), t);
        }
        for (Task t : items) {
            Task p = t.getParent();
            if (p != null && p.getId() != null && byId.containsKey(p.getId())
                    && !p.getId().equals(t.getId())) {
                children.computeIfAbsent(p.getId(), k -> new ArrayList<>()).add(t);
            } else {
                roots.add(t);
            }
        }
        parentIdsInView.clear();
        parentIdsInView.addAll(children.keySet());
        List<Task> ordered = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        for (Task root : roots) {
            addWithChildren(root, 0, children, ordered, visited);
        }
        for (Task t : items) {
            addWithChildren(t, 0, children, ordered, visited);
        }
        return ordered;
    }

    private void addWithChildren(Task task, int depth, Map<Long, List<Task>> children,
                                 List<Task> ordered, Set<Long> visited) {
        if (task == null || !visited.add(task.getId())) {
            return;
        }
        depthById.put(task.getId(), depth);
        ordered.add(task);
        if (collapsedIds.contains(task.getId())) {
            markDescendantsVisited(task, children, visited);
            return;
        }
        for (Task child : children.getOrDefault(task.getId(), List.of())) {
            addWithChildren(child, depth + 1, children, ordered, visited);
        }
    }

    /** Marks descendants as visited so the leftover pass does not surface collapsed children as roots. */
    private void markDescendantsVisited(Task task, Map<Long, List<Task>> children, Set<Long> visited) {
        for (Task child : children.getOrDefault(task.getId(), List.of())) {
            if (visited.add(child.getId())) {
                markDescendantsVisited(child, children, visited);
            }
        }
    }

    /** done/total direct subtasks (among visible tasks) for every parent task. */
    private void computeChildStats(List<Task> visible) {
        childStats.clear();
        Map<Long, Task> visibleById = new HashMap<>();
        for (Task t : visible) {
            visibleById.put(t.getId(), t);
        }
        for (Task t : visible) {
            Task p = t.getParent();
            if (p != null && p.getId() != null && !p.getId().equals(t.getId())
                    && visibleById.containsKey(p.getId())) {
                int[] st = childStats.computeIfAbsent(p.getId(), k -> new int[2]);
                st[0]++;
                if (t.isDone()) {
                    st[1]++;
                }
            }
        }
    }

    private Div statChip(String label, long value, String variant,
                         String targetFilter, String currentFilter) {
        Div chip = new Div();
        chip.addClassName("stat-chip");
        if (variant != null && !variant.isEmpty()) {
            chip.addClassName(variant);
        }
        if (targetFilter.equals(currentFilter)) {
            chip.addClassName("stat-chip-active");
        }
        Span val = new Span(String.valueOf(value));
        val.addClassName("stat-value");
        Span lab = new Span(label);
        lab.addClassName("stat-label");
        chip.add(val, lab);
        chip.getElement().setAttribute("role", "button");
        chip.getElement().setAttribute("tabindex", "0");
        chip.getElement().setAttribute("aria-label", "Фильтр: " + label);
        chip.addClickListener(e -> applyStatFilter(targetFilter));
        return chip;
    }

    /** Applies the filter matching a clicked statistic card and refreshes the list. */
    private void applyStatFilter(String targetFilter) {
        AppUser user = currentUsers.get();
        if (user == null) {
            return;
        }
        currentFilter = targetFilter == null ? "Все" : targetFilter;
        refresh(user);
    }

    private static VaadinIcon statusIcon(TaskStatus status) {
        if (status == null) {
            return VaadinIcon.CLOCK;
        }
        switch (status) {
            case DONE:
                return VaadinIcon.CHECK;
            case IN_PROGRESS:
                return VaadinIcon.HAMMER;
            default:
                return VaadinIcon.CLOCK;
        }
    }

    private static String statusIconClass(TaskStatus status) {
        if (status == null) {
            return "status-icon-assigned";
        }
        switch (status) {
            case DONE:
                return "status-icon-done";
            case IN_PROGRESS:
                return "status-icon-progress";
            default:
                return "status-icon-assigned";
        }
    }

    private static String statusBadgeClass(TaskStatus status) {
        if (status == null) {
            return "badge-assigned";
        }
        switch (status) {
            case DONE:
                return "badge-done";
            case IN_PROGRESS:
                return "badge-in-progress";
            default:
                return "badge-assigned";
        }
    }

    private static String priorityIconClass(Priority priority) {
        if (priority == null) {
            return "priority-icon-medium";
        }
        switch (priority) {
            case HIGH:
                return "priority-icon-high";
            case LOW:
                return "priority-icon-low";
            default:
                return "priority-icon-medium";
        }
    }

    private static String priorityBadgeClass(Priority priority) {
        if (priority == null) {
            return "badge-priority-medium";
        }
        switch (priority) {
            case HIGH:
                return "badge-priority-high";
            case LOW:
                return "badge-priority-low";
            default:
                return "badge-priority-medium";
        }
    }

    private static String assigneeTeamRoles(AppUser u) {
        if (u == null) {
            return "—";
        }
        LinkedHashSet<String> roles = new LinkedHashSet<>();
        for (UserOrgLink link : u.getOrgLinks()) {
            if (link.getTeamRole() != null && link.getTeamRole().getName() != null
                    && !link.getTeamRole().getName().isBlank()) {
                roles.add(link.getTeamRole().getName());
            }
        }
        return roles.isEmpty() ? "—" : String.join(", ", roles);
    }

}
