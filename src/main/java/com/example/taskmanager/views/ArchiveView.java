package com.example.taskmanager.views;

import com.example.taskmanager.config.BuildInfo;
import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Priority;
import com.example.taskmanager.model.Task;
import com.example.taskmanager.model.TaskStatus;
import com.example.taskmanager.model.UserOrgLink;
import com.example.taskmanager.service.CurrentUserService;
import com.example.taskmanager.service.TaskService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Route("archive")
@PageTitle("Архив — Менеджер задач NeoSfera")
@RolesAllowed({"ADMIN", "MANAGER", "EXECUTOR"})
public class ArchiveView extends BaseView {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy", new Locale("ru"));

    private final TaskService service;
    private final CurrentUserService currentUsers;
    private final Grid<Task> grid = new Grid<>(Task.class, false);
    private final Div tableCard = new Div();
    private final Span emptyState = new Span("В архиве пока нет задач");
    private final TextField searchField = new TextField();
    private final ComboBox<AppUser> assigneeFilter = new ComboBox<>("Исполнитель");
    private final ComboBox<AppUser> initiatorFilter = new ComboBox<>("Инициатор");
    private final ComboBox<Task> parentFilter = new ComboBox<>("Родительская задача");
    private List<Long> assigneeFilterIds = List.of();
    private List<Long> initiatorFilterIds = List.of();
    private List<Long> parentFilterIds = List.of();
    private final Map<Long, Integer> depthById = new HashMap<>();
    private final Set<Long> collapsedIds = new HashSet<>();
    private final Set<Long> parentIdsInView = new HashSet<>();

    public ArchiveView(TaskService service, CurrentUserService currentUsers,
                       BuildInfo buildInfo) {
        super(currentUsers, buildInfo);
        this.service = service;
        this.currentUsers = currentUsers;

        add(buildTopBar(ArchiveView.class));
        add(buildPageHeading("Архив", "Задачи, перенесённые в архив"));
        add(buildToolbar());

        buildGrid();

        tableCard.add(grid);
        tableCard.addClassName("app-table-card");
        tableCard.setWidthFull();

        emptyState.addClassName("app-card-hint");
        emptyState.setVisible(false);
        add(emptyState, tableCard);
        refresh();
    }

    private HorizontalLayout buildToolbar() {
        assigneeFilter.setItemLabelGenerator(AppUser::displayName);
        assigneeFilter.setPlaceholder("Все исполнители");
        assigneeFilter.setClearButtonVisible(true);
        assigneeFilter.setWidth("230px");
        assigneeFilter.addValueChangeListener(e -> {
            if (e.isFromClient()) {
                refresh();
            }
        });

        initiatorFilter.setItemLabelGenerator(AppUser::displayName);
        initiatorFilter.setPlaceholder("Все инициаторы");
        initiatorFilter.setClearButtonVisible(true);
        initiatorFilter.setWidth("230px");
        initiatorFilter.addValueChangeListener(e -> {
            if (e.isFromClient()) {
                refresh();
            }
        });

        parentFilter.setItemLabelGenerator(Task::getTitle);
        parentFilter.setPlaceholder("Все");
        parentFilter.setClearButtonVisible(true);
        parentFilter.setWidth("240px");
        parentFilter.addValueChangeListener(e -> {
            if (e.isFromClient()) {
                refresh();
            }
        });

        searchField.setLabel("Поиск");
        searchField.setPlaceholder("Название задачи…");
        searchField.setClearButtonVisible(true);
        searchField.setValueChangeMode(ValueChangeMode.LAZY);
        searchField.addValueChangeListener(e -> refresh());
        searchField.addClassName("app-search-field");

        HorizontalLayout toolbar = new HorizontalLayout(assigneeFilter, initiatorFilter, parentFilter, searchField);
        toolbar.addClassName("app-toolbar");
        toolbar.setAlignItems(FlexComponent.Alignment.END);
        return toolbar;
    }

    private void buildGrid() {
        grid.setWidthFull();
        grid.setHeight("auto");
        grid.setAllRowsVisible(true);

        grid.addColumn(t -> t.getNumber() == null ? "" : t.getNumber())
                .setHeader("№").setSortable(true)
                .setComparator(t -> t.getNumber() == null ? Long.MAX_VALUE : t.getNumber())
                .setWidth("72px").setFlexGrow(0);

        grid.addComponentColumn(task -> {
            Icon statusIcon = new Icon(statusIcon(task.getStatus()));
            statusIcon.addClassName("status-icon");
            statusIcon.addClassName(statusIconClass(task.getStatus()));
            statusIcon.getElement().setAttribute("title", task.getStatus().getLabel());
            statusIcon.getElement().setAttribute("aria-label", task.getStatus().getLabel());
            Div holder = new Div(statusIcon);
            holder.addClassName("status-icon-static");
            return holder;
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
                    refresh();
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
            return due;
        }).setHeader("Срок").setSortable(true)
                .setComparator(t -> t.getDueDate() == null ? LocalDate.MAX : t.getDueDate())
                .setWidth("112px").setFlexGrow(0);

        grid.addColumn(task -> task.getCompletedAt() == null ? "—"
                        : DATE_FMT.format(task.getCompletedAt().toLocalDate()))
                .setHeader("Дата исполнения").setSortable(true)
                .setComparator(t -> t.getCompletedAt() == null
                        ? LocalDate.MAX : t.getCompletedAt().toLocalDate())
                .setWidth("134px").setFlexGrow(0);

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
            if (!service.canRestore(task, currentUsers.get())) {
                return new Span("");
            }
            Button restore = new Button(restoreIcon());
            restore.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            restore.addClassName("app-ghost");
            restore.addClassName("restore-btn");
            restore.getElement().setAttribute("title", "Вернуть из архива");
            restore.getElement().setAttribute("aria-label", "Вернуть из архива");
            restore.addClickListener(e -> {
                service.restoreFromArchive(task, currentUsers.get());
                refresh();
            });
            return restore;
        }).setHeader("").setWidth("64px").setFlexGrow(0);
    }

    /** Orders archive rows as a tree: each child directly follows its parent, indented by depth. */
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

    private void refresh() {
        AppUser user = currentUsers.get();
        if (user == null) {
            return;
        }
        List<Task> archived = service.visibleForArchived(user);
        updateFilterOptions(archived);
        String query = searchField.getValue() == null ? "" : searchField.getValue().trim().toLowerCase();
        AppUser assigneeValue = assigneeFilter.getValue();
        AppUser initiatorValue = initiatorFilter.getValue();
        Task parentValue = parentFilter.getValue();

        List<Task> items = archived.stream()
                .filter(t -> assigneeValue == null
                        || (t.getAssignee() != null && assigneeValue.getId() != null
                        && assigneeValue.getId().equals(t.getAssignee().getId())))
                .filter(t -> initiatorValue == null
                        || (t.getCreatedBy() != null && initiatorValue.getId() != null
                        && initiatorValue.getId().equals(t.getCreatedBy().getId())))
                .filter(t -> parentValue == null || parentValue.getId() == null
                        || (t.getParent() != null && parentValue.getId().equals(t.getParent().getId()))
                        || parentValue.getId().equals(t.getId()))
                .filter(t -> query.isEmpty() || (t.getTitle() != null
                        && t.getTitle().toLowerCase().contains(query)))
                .collect(Collectors.toList());
        items.sort(Comparator.comparing(t -> t.getNumber() == null ? Long.MAX_VALUE : t.getNumber()));

        grid.setItems(flatten(items));
        boolean noArchived = archived.isEmpty();
        emptyState.setText(noArchived ? "В архиве пока нет задач" : "Ничего не найдено");
        emptyState.setVisible(noArchived || items.isEmpty());
        tableCard.setVisible(!noArchived && !items.isEmpty());
    }

    /** Keeps assignee/initiator/parent filter options in sync with archived tasks. */
    private void updateFilterOptions(List<Task> archived) {
        List<AppUser> assignees = new ArrayList<>();
        Set<Long> seenUsers = new HashSet<>();
        for (Task t : archived) {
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
        for (Task t : archived) {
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
        for (Task t : archived) {
            Task p = t.getParent();
            if (p != null && p.getId() != null && seenParents.add(p.getId())) {
                parents.add(p);
            }
        }
        parents.sort(Comparator.comparing(Task::getTitle, String.CASE_INSENSITIVE_ORDER));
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

    /** Archive box with a circular return arrow, matching the archive restore action. */
    private static Span restoreIcon() {
        Span icon = new Span();
        icon.addClassName("restore-icon");
        icon.getElement().setProperty("innerHTML",
                "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\" aria-hidden=\"true\">"
                        + "<path d=\"M18.9 6.2A9 9 0 1 1 13.6 3.1\" fill=\"none\""
                        + " stroke=\"currentColor\" stroke-width=\"1.8\" stroke-linecap=\"round\"/>"
                        + "<path d=\"M16.8 3.9 12.9 0.7 12.5 5.5Z\" fill=\"currentColor\"/>"
                        + "<rect x=\"7.5\" y=\"8.3\" width=\"9\" height=\"2.5\" rx=\"0.6\" fill=\"currentColor\"/>"
                        + "<rect x=\"8.3\" y=\"10.8\" width=\"7.4\" height=\"6.5\" rx=\"0.6\" fill=\"currentColor\"/>"
                        + "<rect x=\"10.1\" y=\"12.9\" width=\"3.8\" height=\"1.5\" rx=\"0.75\""
                        + " fill=\"var(--lumo-base-color, #0f172a)\"/>"
                        + "</svg>");
        return icon;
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
