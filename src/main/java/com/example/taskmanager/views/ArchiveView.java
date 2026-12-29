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
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
    private final Map<Long, int[]> childStats = new HashMap<>();

    public ArchiveView(TaskService service, CurrentUserService currentUsers,
                       BuildInfo buildInfo) {
        super(currentUsers, buildInfo);
        this.service = service;
        this.currentUsers = currentUsers;

        add(buildTopBar(ArchiveView.class));
        add(buildPageHeading("Архив", "Задачи, перенесённые в архив"));

        buildGrid();

        tableCard.add(grid);
        tableCard.addClassName("app-table-card");
        tableCard.setWidthFull();

        emptyState.addClassName("app-card-hint");
        emptyState.setVisible(false);
        add(emptyState, tableCard);
        refresh();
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
            Span title = new Span(task.getTitle());
            title.addClassName("task-title");
            title.getElement().setAttribute("title", task.getTitle() == null ? "" : task.getTitle());
            if (task.isDone()) {
                title.getStyle().set("text-decoration", "line-through")
                        .set("color", "var(--lumo-secondary-text-color)");
            }
            box.add(title);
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
            Button restore = new Button(new Icon(VaadinIcon.ARROW_LEFT));
            restore.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            restore.addClassName("app-ghost");
            restore.getElement().setAttribute("title", "Вернуть из архива");
            restore.getElement().setAttribute("aria-label", "Вернуть из архива");
            restore.addClickListener(e -> {
                service.restoreFromArchive(task, currentUsers.get());
                refresh();
            });
            return restore;
        }).setHeader("").setWidth("64px").setFlexGrow(0);
    }

    private void refresh() {
        AppUser user = currentUsers.get();
        if (user == null) {
            return;
        }
        List<Task> archived = service.visibleForArchived(user);
        archived.sort(Comparator.comparing(t -> t.getNumber() == null ? Long.MAX_VALUE : t.getNumber()));
        childStats.clear();
        for (Task t : archived) {
            if (t.getParent() != null && t.getParent().getId() != null) {
                int[] st = childStats.computeIfAbsent(t.getParent().getId(), k -> new int[2]);
                st[0]++;
                if (t.isDone()) {
                    st[1]++;
                }
            }
        }
        grid.setItems(archived);
        emptyState.setVisible(archived.isEmpty());
        tableCard.setVisible(!archived.isEmpty());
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
