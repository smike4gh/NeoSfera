package com.example.taskmanager.views;

import com.example.taskmanager.config.BuildInfo;
import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Priority;
import com.example.taskmanager.model.Task;
import com.example.taskmanager.model.TaskStatus;
import com.example.taskmanager.service.CurrentUserService;
import com.example.taskmanager.service.TaskService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Route("reports")
@PageTitle("Отчеты — Менеджер задач NeoSfera")
@RolesAllowed({"ADMIN", "MANAGER"})
public class ReportsView extends BaseView {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy", new Locale("ru"));
    private static final DateTimeFormatter MONTH_FMT =
            DateTimeFormatter.ofPattern("LLLL yyyy", new Locale("ru"));

    private final TaskService service;
    private final CurrentUserService currentUsers;
    private final VerticalLayout content = new VerticalLayout();

    public ReportsView(TaskService service, CurrentUserService currentUsers, BuildInfo buildInfo) {
        super(currentUsers, buildInfo);
        this.service = service;
        this.currentUsers = currentUsers;

        add(buildTopBar(ReportsView.class));
        Button refresh = new Button("Обновить", new Icon(VaadinIcon.REFRESH));
        refresh.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        refresh.addClickListener(e -> refresh());
        add(buildPageHeading("Отчеты", "Сводка по задачам: статусы, сроки, исполнители и инициаторы", refresh));

        content.setPadding(false);
        content.setSpacing(true);
        content.setWidthFull();
        content.addClassName("reports-content");
        add(content);
        refresh();
    }

    private void refresh() {
        content.removeAll();
        List<Task> all = service.allTasksForReports();
        List<Task> active = all.stream().filter(t -> !t.isArchived()).collect(Collectors.toList());

        long total = active.size();
        long assigned = active.stream().filter(t -> t.getStatus() == TaskStatus.ASSIGNED).count();
        long inProgress = active.stream().filter(t -> t.getStatus() == TaskStatus.IN_PROGRESS).count();
        long done = active.stream().filter(Task::isDone).count();
        long overdue = active.stream().filter(Task::isOverdue).count();
        long noDue = active.stream().filter(t -> !t.isDone() && t.getDueDate() == null).count();

        Div kpis = new Div();
        kpis.addClassName("report-kpis");
        kpis.add(kpi("Всего задач", total, "report-kpi-total"),
                kpi("Назначено", assigned, "report-kpi-assigned"),
                kpi("В работе", inProgress, "report-kpi-progress"),
                kpi("Выполнено", done, "report-kpi-done"),
                kpi("Просрочено", overdue, "report-kpi-overdue"),
                kpi("Без срока", noDue, "report-kpi-nodue"));
        content.add(kpis);

        List<DistRow> statusRows = new ArrayList<>();
        statusRows.add(new DistRow("Назначено", assigned, "report-fill-assigned"));
        statusRows.add(new DistRow("В работе", inProgress, "report-fill-progress"));
        statusRows.add(new DistRow("Выполнено", done, "report-fill-done"));
        List<DistRow> priorityRows = new ArrayList<>();
        long high = active.stream().filter(t -> t.getPriority() == Priority.HIGH).count();
        long medium = active.stream().filter(t -> t.getPriority() == Priority.MEDIUM).count();
        long low = active.stream().filter(t -> t.getPriority() == Priority.LOW).count();
        priorityRows.add(new DistRow("Высокий", high, "report-fill-high"));
        priorityRows.add(new DistRow("Средний", medium, "report-fill-medium"));
        priorityRows.add(new DistRow("Низкий", low, "report-fill-low"));

        Div dist = new Div();
        dist.addClassName("report-two-col");
        dist.add(distributionCard("Задачи по статусам", statusRows, total));
        dist.add(distributionCard("Задачи по приоритетам", priorityRows, total));
        content.add(dist);

        content.add(section("Нагрузка по исполнителям",
                "Активные (неархивные) задачи, сгруппированные по исполнителю",
                tableCard(assigneeGrid(active))));

        content.add(section("Задачи по инициаторам",
                "Сколько задач создал каждый инициатор и сколько из них выполнено или просрочено",
                tableCard(initiatorGrid(active))));

        List<Task> overdueTasks = active.stream()
                .filter(Task::isOverdue)
                .sorted(Comparator.comparing(Task::getDueDate)
                        .thenComparing(t -> t.getPriority() == null ? 1 : -t.getPriority().ordinal()))
                .collect(Collectors.toList());
        Component overdueBody = overdueTasks.isEmpty()
                ? emptyHint("Просроченных задач нет")
                : tableCard(overdueGrid(overdueTasks));
        content.add(section("Просроченные задачи", "Задачи с истёкшим сроком и незавершённым статусом", overdueBody));

        LocalDate today = LocalDate.now();
        LocalDate weekEnd = today.plusDays(7);
        List<Task> dueSoon = active.stream()
                .filter(t -> !t.isDone() && t.getDueDate() != null
                        && !t.getDueDate().isBefore(today) && !t.getDueDate().isAfter(weekEnd))
                .sorted(Comparator.comparing(Task::getDueDate)
                        .thenComparing(t -> t.getPriority() == null ? 1 : -t.getPriority().ordinal()))
                .collect(Collectors.toList());
        Component dueSoonBody = dueSoon.isEmpty()
                ? emptyHint("Задач со сроком в ближайшие 7 дней нет")
                : tableCard(dueSoonGrid(dueSoon));
        content.add(section("Сроки на ближайшие 7 дней", "Задачи, которые нужно выполнить в течение недели", dueSoonBody));

        content.add(section("Выполнено по месяцам",
                "Количество задач, переведённых в статус «Выполнено» (включая архив)",
                distributionCard(null, monthlyRows(all), all.stream().filter(t -> t.getCompletedAt() != null).count())));
    }

    private Component kpi(String label, long value, String toneClass) {
        Div card = new Div();
        card.addClassName("report-kpi");
        card.addClassName(toneClass);
        Span v = new Span(String.valueOf(value));
        v.addClassName("report-kpi-value");
        Span l = new Span(label);
        l.addClassName("report-kpi-label");
        card.add(v, l);
        return card;
    }

    private Component distributionCard(String title, List<DistRow> rows, long total) {
        VerticalLayout card = new VerticalLayout();
        card.addClassName("app-card");
        card.addClassName("report-dist-card");
        card.setPadding(false);
        card.setSpacing(false);
        if (title != null) {
            Span t = new Span(title);
            t.addClassName("app-card-title");
            card.add(t);
        }
        long max = rows.stream().mapToLong(r -> r.count).max().orElse(0);
        for (DistRow row : rows) {
            Div line = new Div();
            line.addClassName("report-bar-row");
            Span label = new Span(row.label);
            label.addClassName("report-bar-label");
            Div track = new Div();
            track.addClassName("report-bar-track");
            Span fill = new Span();
            fill.addClassName("report-bar-fill");
            fill.addClassName(row.toneClass);
            long denom = max > 0 ? max : 1;
            fill.getStyle().set("width", Math.round(row.count * 100.0 / denom) + "%");
            track.add(fill);
            Span count = new Span(row.count + (total > 0
                    ? " · " + Math.round(row.count * 100.0 / total) + "%" : ""));
            count.addClassName("report-bar-count");
            line.add(label, track, count);
            card.add(line);
        }
        return card;
    }

    private List<DistRow> monthlyRows(List<Task> all) {
        YearMonth now = YearMonth.now();
        List<YearMonth> months = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            months.add(now.minusMonths(i));
        }
        Map<YearMonth, Long> counts = new LinkedHashMap<>();
        for (YearMonth m : months) {
            counts.put(m, 0L);
        }
        for (Task t : all) {
            if (t.getCompletedAt() != null) {
                YearMonth m = YearMonth.from(t.getCompletedAt());
                if (counts.containsKey(m)) {
                    counts.put(m, counts.get(m) + 1);
                }
            }
        }
        List<DistRow> rows = new ArrayList<>();
        for (YearMonth m : months) {
            rows.add(new DistRow(capitalize(MONTH_FMT.format(m)), counts.get(m), "report-fill-done"));
        }
        return rows;
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) {
            return s;
        }
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private Grid<PersonRow> assigneeGrid(List<Task> tasks) {
        Map<Long, PersonBuilder> map = new LinkedHashMap<>();
        for (Task t : tasks) {
            AppUser u = t.getAssignee();
            Long key = u == null || u.getId() == null ? 0L : u.getId();
            PersonBuilder b = map.computeIfAbsent(key,
                    k -> new PersonBuilder(u == null ? "Не назначено" : u.displayName()));
            b.add(t);
            if (!t.isDone() && t.getDueDate() == null) {
                b.noDue++;
            }
        }
        List<PersonRow> rows = map.values().stream().map(PersonBuilder::build)
                .sorted(Comparator.comparingInt((PersonRow r) -> r.overdue).reversed()
                        .thenComparing(Comparator.comparingInt((PersonRow r) -> r.total).reversed())
                        .thenComparing(r -> r.name, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
        Grid<PersonRow> grid = reportGrid();
        grid.addColumn(r -> r.name).setHeader("Исполнитель").setFlexGrow(1).setSortable(true);
        grid.addColumn(r -> r.total).setHeader("Всего").setWidth("85px").setFlexGrow(0);
        grid.addColumn(r -> r.assigned).setHeader("Назначено").setWidth("115px").setFlexGrow(0);
        grid.addColumn(r -> r.inProgress).setHeader("В работе").setWidth("105px").setFlexGrow(0);
        grid.addColumn(r -> r.done).setHeader("Выполнено").setWidth("120px").setFlexGrow(0);
        grid.addColumn(r -> r.overdue).setHeader("Просрочено").setWidth("125px").setFlexGrow(0);
        grid.addColumn(r -> r.noDue).setHeader("Без срока").setWidth("105px").setFlexGrow(0);
        grid.setItems(rows);
        return grid;
    }

    private Grid<PersonRow> initiatorGrid(List<Task> tasks) {
        Map<Long, PersonBuilder> map = new LinkedHashMap<>();
        for (Task t : tasks) {
            AppUser u = t.getCreatedBy();
            Long key = u == null || u.getId() == null ? 0L : u.getId();
            PersonBuilder b = map.computeIfAbsent(key,
                    k -> new PersonBuilder(u == null ? "Не указан" : u.displayName()));
            b.add(t);
        }
        List<PersonRow> rows = map.values().stream().map(PersonBuilder::build)
                .sorted(Comparator.comparingInt((PersonRow r) -> r.overdue).reversed()
                        .thenComparing(Comparator.comparingInt((PersonRow r) -> r.total).reversed())
                        .thenComparing(r -> r.name, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
        Grid<PersonRow> grid = reportGrid();
        grid.addColumn(r -> r.name).setHeader("Инициатор").setFlexGrow(1).setSortable(true);
        grid.addColumn(r -> r.total).setHeader("Создано").setWidth("90px").setFlexGrow(0);
        grid.addColumn(r -> r.assigned).setHeader("Назначено").setWidth("115px").setFlexGrow(0);
        grid.addColumn(r -> r.inProgress).setHeader("В работе").setWidth("105px").setFlexGrow(0);
        grid.addColumn(r -> r.done).setHeader("Выполнено").setWidth("120px").setFlexGrow(0);
        grid.addColumn(r -> r.overdue).setHeader("Просрочено").setWidth("125px").setFlexGrow(0);
        grid.setItems(rows);
        return grid;
    }

    private Grid<Task> overdueGrid(List<Task> tasks) {
        Grid<Task> grid = reportGrid();
        grid.addColumn(t -> t.getNumber() == null ? "" : t.getNumber()).setHeader("№")
                .setWidth("70px").setFlexGrow(0);
        grid.addColumn(t -> t.getTitle()).setHeader("Задача").setFlexGrow(1);
        grid.addColumn(t -> t.getAssignee() == null ? "—" : t.getAssignee().displayName())
                .setHeader("Исполнитель").setWidth("220px").setFlexGrow(0);
        grid.addColumn(t -> t.getDueDate() == null ? "—" : DATE_FMT.format(t.getDueDate()))
                .setHeader("Срок").setWidth("105px").setFlexGrow(0);
        grid.addComponentColumn(t -> {
            long days = t.getDueDate() == null ? 0 : ChronoUnit.DAYS.between(t.getDueDate(), LocalDate.now());
            Span s = new Span(days + " дн.");
            s.addClassName("report-overdue-days");
            return s;
        }).setHeader("Просрочка").setWidth("100px").setFlexGrow(0);
        grid.addComponentColumn(t -> prioritySpan(t.getPriority())).setHeader("Приоритет").setWidth("115px").setFlexGrow(0);
        grid.addComponentColumn(t -> statusSpan(t.getStatus())).setHeader("Статус").setWidth("140px").setFlexGrow(0);
        grid.setItems(tasks);
        return grid;
    }

    private Grid<Task> dueSoonGrid(List<Task> tasks) {
        Grid<Task> grid = reportGrid();
        grid.addColumn(t -> t.getNumber() == null ? "" : t.getNumber()).setHeader("№")
                .setWidth("70px").setFlexGrow(0);
        grid.addColumn(t -> t.getTitle()).setHeader("Задача").setFlexGrow(1);
        grid.addColumn(t -> t.getAssignee() == null ? "—" : t.getAssignee().displayName())
                .setHeader("Исполнитель").setWidth("220px").setFlexGrow(0);
        grid.addColumn(t -> t.getDueDate() == null ? "—" : DATE_FMT.format(t.getDueDate()))
                .setHeader("Срок").setWidth("105px").setFlexGrow(0);
        grid.addComponentColumn(t -> {
            long days = t.getDueDate() == null ? 0 : ChronoUnit.DAYS.between(LocalDate.now(), t.getDueDate());
            Span s = new Span(days == 0 ? "Сегодня" : days + " дн.");
            s.addClassName(days <= 1 ? "report-soon-urgent" : "report-soon-normal");
            return s;
        }).setHeader("Осталось").setWidth("105px").setFlexGrow(0);
        grid.addComponentColumn(t -> prioritySpan(t.getPriority())).setHeader("Приоритет").setWidth("115px").setFlexGrow(0);
        grid.addComponentColumn(t -> statusSpan(t.getStatus())).setHeader("Статус").setWidth("140px").setFlexGrow(0);
        grid.setItems(tasks);
        return grid;
    }

    private static <T> Grid<T> reportGrid() {
        return configureGrid(new Grid<>());
    }

    private static <T> Grid<T> configureGrid(Grid<T> grid) {
        grid.setWidthFull();
        grid.setHeight("auto");
        grid.setAllRowsVisible(true);
        grid.addClassName("report-grid");
        return grid;
    }

    private static Span prioritySpan(Priority p) {
        Priority value = p == null ? Priority.MEDIUM : p;
        Span s = new Span(value.getLabel());
        String cls = value == Priority.HIGH ? "report-priority-high"
                : value == Priority.LOW ? "report-priority-low" : "report-priority-medium";
        s.addClassName("report-colored");
        s.addClassName(cls);
        return s;
    }

    private static Span statusSpan(TaskStatus st) {
        TaskStatus value = st == null ? TaskStatus.ASSIGNED : st;
        Span s = new Span(value.getLabel());
        String cls = value == TaskStatus.DONE ? "report-status-done"
                : value == TaskStatus.IN_PROGRESS ? "report-status-progress" : "report-status-assigned";
        s.addClassName("report-colored");
        s.addClassName(cls);
        return s;
    }

    private static Div tableCard(Component body) {
        Div card = new Div(body);
        card.addClassName("app-table-card");
        card.addClassName("report-table-card");
        card.setWidthFull();
        return card;
    }

    private static Span emptyHint(String text) {
        Span span = new Span(text);
        span.addClassName("app-card-hint");
        return span;
    }

    private static VerticalLayout section(String title, String hint, Component body) {
        VerticalLayout card = new VerticalLayout();
        card.addClassName("app-card");
        card.addClassName("report-section");
        card.setPadding(false);
        card.setSpacing(false);
        Span t = new Span(title);
        t.addClassName("app-card-title");
        card.add(t);
        if (hint != null) {
            Span h = new Span(hint);
            h.addClassName("app-card-hint");
            card.add(h);
        }
        card.add(body);
        return card;
    }

    private static final class DistRow {
        private final String label;
        private final long count;
        private final String toneClass;

        private DistRow(String label, long count, String toneClass) {
            this.label = label;
            this.count = count;
            this.toneClass = toneClass;
        }
    }

    private static final class PersonRow {
        private final String name;
        private final int total;
        private final int assigned;
        private final int inProgress;
        private final int done;
        private final int overdue;
        private final int noDue;

        private PersonRow(String name, int total, int assigned, int inProgress, int done, int overdue, int noDue) {
            this.name = name;
            this.total = total;
            this.assigned = assigned;
            this.inProgress = inProgress;
            this.done = done;
            this.overdue = overdue;
            this.noDue = noDue;
        }
    }

    private static final class PersonBuilder {
        private final String name;
        private int total;
        private int assigned;
        private int inProgress;
        private int done;
        private int overdue;
        private int noDue;

        private PersonBuilder(String name) {
            this.name = name;
        }

        private void add(Task t) {
            total++;
            if (t.getStatus() == TaskStatus.ASSIGNED) {
                assigned++;
            } else if (t.getStatus() == TaskStatus.IN_PROGRESS) {
                inProgress++;
            } else if (t.isDone()) {
                done++;
            }
            if (t.isOverdue()) {
                overdue++;
            }
        }

        private PersonRow build() {
            return new PersonRow(name, total, assigned, inProgress, done, overdue, noDue);
        }
    }
}
