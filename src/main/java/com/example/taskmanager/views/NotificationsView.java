package com.example.taskmanager.views;

import com.example.taskmanager.config.BuildInfo;
import com.example.taskmanager.model.NotificationEvent;
import com.example.taskmanager.repository.NotificationEventRepository;
import com.example.taskmanager.service.CurrentUserService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.data.domain.Sort;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Route("notifications")
@PageTitle("Уведомления — Менеджер задач NeoSfera")
@RolesAllowed("ADMIN")
public class NotificationsView extends BaseView {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss", new Locale("ru"));

    private final NotificationEventRepository notifications;
    private final Grid<NotificationEvent> grid = new Grid<>(NotificationEvent.class, false);
    private final Div tableCard = new Div();
    private final Span emptyState = new Span("Уведомлений пока нет");

    public NotificationsView(NotificationEventRepository notifications,
                             CurrentUserService currentUsers, BuildInfo buildInfo) {
        super(currentUsers, buildInfo);
        this.notifications = notifications;

        add(buildTopBar(NotificationsView.class));

        Button refresh = new Button("Обновить", new Icon(VaadinIcon.REFRESH), e -> refresh());
        refresh.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        refresh.addClassName("app-ghost");
        add(buildPageHeading("Уведомления", "События для приложения нотификаций", refresh));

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
        grid.addClassName("notifications-grid");

        grid.addColumn(e -> blank(e.getAssigneeLogin()) ? "—" : e.getAssigneeLogin())
                .setHeader("Логин исполнителя")
                .setSortable(true)
                .setWidth("170px")
                .setFlexGrow(0);

        grid.addColumn(e -> blank(e.getAssigneeEmail()) ? "—" : e.getAssigneeEmail())
                .setHeader("Email исполнителя")
                .setSortable(true)
                .setWidth("240px")
                .setFlexGrow(0);

        grid.addComponentColumn(e -> {
            String text = e.getMessage() == null ? "" : e.getMessage();
            Span message = new Span(text);
            message.addClassName("notification-message");
            if (!text.isBlank()) {
                message.getElement().setAttribute("title", text);
            }
            return message;
        }).setHeader("Текст уведомления")
                .setSortable(true)
                .setComparator(e -> e.getMessage() == null ? "" : e.getMessage())
                .setFlexGrow(1);

        grid.addColumn(e -> e.getCreatedAt() == null ? "—" : e.getCreatedAt().format(DATE_FMT))
                .setHeader("Дата создания")
                .setSortable(true)
                .setComparator(e -> e.getCreatedAt() == null ? LocalDateTime.MAX : e.getCreatedAt())
                .setWidth("180px")
                .setFlexGrow(0);

        grid.addColumn(e -> e.getSentAt() == null ? "—" : e.getSentAt().format(DATE_FMT))
                .setHeader("Дата отправки")
                .setSortable(true)
                .setComparator(e -> e.getSentAt() == null ? LocalDateTime.MAX : e.getSentAt())
                .setWidth("180px")
                .setFlexGrow(0);
    }

    private void refresh() {
        List<NotificationEvent> events = notifications.findAll(
                Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        grid.setItems(events);
        boolean empty = events.isEmpty();
        emptyState.setVisible(empty);
        tableCard.setVisible(!empty);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
