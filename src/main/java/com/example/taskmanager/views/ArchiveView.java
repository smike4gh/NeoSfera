package com.example.taskmanager.views;

import com.example.taskmanager.config.BuildInfo;
import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Task;
import com.example.taskmanager.model.TaskStatus;
import com.example.taskmanager.service.CurrentUserService;
import com.example.taskmanager.service.NotificationHub;
import com.example.taskmanager.service.TaskService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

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

    public ArchiveView(TaskService service, CurrentUserService currentUsers,
                       BuildInfo buildInfo, NotificationHub notificationHub) {
        super(currentUsers, buildInfo, notificationHub);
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
                .setWidth("70px").setFlexGrow(0);

        grid.addComponentColumn(task -> {
            Span badge = new Span(task.getStatus().getLabel());
            badge.addClassName("badge");
            badge.addClassName(statusBadgeClass(task.getStatus()));
            return badge;
        }).setHeader("Статус").setAutoWidth(true).setFlexGrow(0);

        grid.addComponentColumn(task -> {
            Div box = new Div();
            box.addClassName("assignee-cell");
            Span title = new Span(task.getTitle());
            title.addClassName("assignee-name");
            title.getElement().setAttribute("title", task.getTitle() == null ? "" : task.getTitle());
            box.add(title);
            if (task.getDescription() != null && !task.getDescription().isBlank()) {
                String fullDesc = task.getDescription().trim();
                Span desc = new Span(fullDesc.length() > 120
                        ? fullDesc.substring(0, 120) + "…" : fullDesc);
                desc.addClassName("assignee-role");
                desc.getElement().setAttribute("title", fullDesc);
                box.add(desc);
            }
            return box;
        }).setHeader("Задача").setFlexGrow(3).setSortable(true)
                .setComparator(t -> t.getTitle() == null ? "" : t.getTitle());

        grid.addColumn(t -> t.getAssignee() == null ? "—" : t.getAssignee().displayName())
                .setHeader("Исполнитель").setAutoWidth(true).setFlexGrow(0);

        grid.addColumn(t -> t.getDueDate() == null ? "—" : t.getDueDate().format(DATE_FMT))
                .setHeader("Срок").setAutoWidth(true).setFlexGrow(0);

        grid.addColumn(t -> t.getCompletedAt() == null ? "—" : t.getCompletedAt().format(DATE_FMT))
                .setHeader("Дата исполнения").setSortable(true)
                .setComparator(t -> t.getCompletedAt() == null
                        ? java.time.LocalDateTime.MAX : t.getCompletedAt())
                .setAutoWidth(true).setFlexGrow(0);

        grid.addComponentColumn(task -> {
            if (!service.canRestore(task, currentUsers.get())) {
                return new Span("");
            }
            Button restore = new Button("Вернуть из архива");
            restore.addThemeVariants(ButtonVariant.LUMO_SMALL);
            restore.addClassName("app-action-btn");
            restore.addClickListener(e -> {
                service.restoreFromArchive(task, currentUsers.get());
                refresh();
            });
            return restore;
        }).setHeader("").setAutoWidth(true).setFlexGrow(0);
    }

    private void refresh() {
        AppUser user = currentUsers.get();
        if (user == null) {
            return;
        }
        List<Task> archived = service.visibleForArchived(user);
        archived.sort(Comparator.comparing(t -> t.getNumber() == null ? Long.MAX_VALUE : t.getNumber()));
        grid.setItems(archived);
        emptyState.setVisible(archived.isEmpty());
        tableCard.setVisible(!archived.isEmpty());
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
}
