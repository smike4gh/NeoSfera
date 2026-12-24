package com.example.taskmanager.views;

import com.example.taskmanager.config.BuildInfo;
import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.repository.AppRoleRepository;
import com.example.taskmanager.repository.AppUserRepository;
import com.example.taskmanager.repository.ClusterRepository;
import com.example.taskmanager.repository.DivisionRepository;
import com.example.taskmanager.repository.StreamRepository;
import com.example.taskmanager.repository.TeamRepository;
import com.example.taskmanager.repository.TeamRoleRepository;
import com.example.taskmanager.service.CurrentUserService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.security.crypto.password.PasswordEncoder;

@Route("users")
@PageTitle("Пользователи — Менеджер задач NeoSfera")
@RolesAllowed("ADMIN")
public class UsersView extends BaseView {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserService currentUsers;
    private final DivisionRepository divisions;
    private final StreamRepository streams;
    private final ClusterRepository clusters;
    private final TeamRepository teams;
    private final TeamRoleRepository teamRoles;
    private final AppRoleRepository appRoles;
    private final Grid<AppUser> grid = new Grid<>(AppUser.class, false);

    public UsersView(AppUserRepository users, PasswordEncoder passwordEncoder,
                     CurrentUserService currentUsers, BuildInfo buildInfo,
                     DivisionRepository divisions, StreamRepository streams,
                     ClusterRepository clusters, TeamRepository teams,
                     TeamRoleRepository teamRoles, AppRoleRepository appRoles) {
        super(currentUsers, buildInfo);
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.currentUsers = currentUsers;
        this.divisions = divisions;
        this.streams = streams;
        this.clusters = clusters;
        this.teams = teams;
        this.teamRoles = teamRoles;
        this.appRoles = appRoles;

        add(buildTopBar(UsersView.class));

        H2 heading = new H2("Пользователи");
        heading.getStyle().set("margin", "0");
        Button add = new Button("Добавить пользователя");
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        add.addClickListener(e -> openEditor(null));

        HorizontalLayout header = new HorizontalLayout(heading, add);
        header.setWidthFull();
        header.setAlignItems(FlexComponent.Alignment.BASELINE);
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        add(header);

        buildGrid();
        add(grid);
        refresh();
    }

    private void buildGrid() {
        grid.setSizeFull();

        grid.addComponentColumn(u -> {
            VerticalLayout box = new VerticalLayout();
            box.setPadding(false);
            box.setSpacing(false);
            Span name = new Span(u.getFullName() == null || u.getFullName().isBlank()
                    ? u.getUsername() : u.getFullName());
            name.getStyle().set("font-weight", "600");
            Span mail = new Span(u.getEmail() == null ? "" : u.getEmail());
            mail.getStyle().set("font-size", "12px").set("color", "var(--lumo-secondary-text-color)");
            box.add(name, mail);
            return box;
        }).setHeader("Пользователь").setFlexGrow(2).setSortable(true)
                .setComparator(u -> u.getFullName() == null ? "" : u.getFullName());

        grid.addColumn(AppUser::getUsername).setHeader("Логин").setAutoWidth(true).setFlexGrow(0);

        grid.addColumn(AppUser::getAppRoleName).setHeader("Роль в приложении")
                .setAutoWidth(true).setFlexGrow(0).setSortable(true);

        grid.addComponentColumn(u -> {
            VerticalLayout box = new VerticalLayout();
            box.setPadding(false);
            box.setSpacing(false);
            box.setWidthFull();
            box.add(line("Управление: " + nameOf(u.getDivision())));
            box.add(line("Стрим: " + nameOf(u.getStream()) + " · Кластер: " + nameOf(u.getCluster())));
            box.add(line("Команда: " + nameOf(u.getTeam())));
            box.add(line("Роль в команде: " + nameOf(u.getTeamRole())));
            return box;
        }).setHeader("Оргструктура").setFlexGrow(3);

        grid.addComponentColumn(u -> {
            Button edit = new Button("Изменить");
            edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            edit.addClickListener(e -> openEditor(u));
            return edit;
        }).setHeader("").setAutoWidth(true).setFlexGrow(0);
    }

    private static Span line(String text) {
        Span s = new Span(text);
        s.getStyle().set("font-size", "12.5px").set("white-space", "normal").set("line-height", "1.35");
        return s;
    }

    private static String nameOf(Object entity) {
        return entity == null ? "—" : entity.toString();
    }

    private void refresh() {
        grid.setItems(users.findAll());
    }

    private void openEditor(AppUser existing) {
        Dialog dialog = new Dialog();
        dialog.setWidth("680px");
        dialog.setHeaderTitle(existing == null ? "Новый пользователь" : "Профиль: " + existing.getUsername());

        TextField fullName = new TextField("ФИО");
        fullName.setRequiredIndicatorVisible(true);
        TextField email = new TextField("Электронная почта");
        email.setRequiredIndicatorVisible(true);
        TextField username = new TextField("Логин");
        username.setRequiredIndicatorVisible(true);
        PasswordField password = new PasswordField(existing == null ? "Пароль" : "Новый пароль (необязательно)");
        password.setHelperText(existing == null ? "Минимум 6 символов" : "Оставьте пустым, чтобы не менять");

        OrgFields org = new OrgFields(divisions, streams, clusters, teams, teamRoles, appRoles);
        boolean self = false;
        if (existing != null) {
            fullName.setValue(existing.getFullName() == null ? "" : existing.getFullName());
            email.setValue(existing.getEmail() == null ? "" : existing.getEmail());
            username.setValue(existing.getUsername());
            org.setUser(existing);

            AppUser me = currentUsers.get();
            self = me != null && me.getId().equals(existing.getId());
            if (self) {
                username.setEnabled(false);
                org.setAppRoleEnabled(false);
                password.setLabel("Сменить свой пароль (необязательно)");
            }
        } else {
            org.setUser(null);
            org.setAppRoleDefault("EXECUTOR");
        }

        Span error = new Span();
        error.getStyle().set("color", "#c62828");
        error.setVisible(false);

        Button save = new Button("Сохранить", e -> {});
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button cancel = new Button("Отмена", e -> dialog.close());

        save.addClickListener(e -> {
            String fn = fullName.getValue() == null ? "" : fullName.getValue().trim();
            String em = email.getValue() == null ? "" : email.getValue().trim();
            String un = username.getValue() == null ? "" : username.getValue().trim();
            String pw = password.getValue() == null ? "" : password.getValue();

            String problem = null;
            if (fn.isEmpty()) {
                problem = "Укажите ФИО";
            } else if (em.isEmpty() || !em.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                problem = "Укажите корректный адрес электронной почты";
            } else if (un.isEmpty() || !un.matches("[A-Za-z0-9_.\\-]{3,50}")) {
                problem = "Логин: от 3 до 50 символов, латиница, цифры, точка, дефис, подчёркивание";
            } else if (users.findByUsername(un).filter(u -> existing == null || !u.getId().equals(existing.getId())).isPresent()) {
                problem = "Такой логин уже занят";
            } else if (existing == null && pw.length() < 6) {
                problem = "Пароль должен содержать минимум 6 символов";
            } else if (!pw.isEmpty() && pw.length() < 6) {
                problem = "Пароль должен содержать минимум 6 символов";
            } else {
                problem = org.validate();
            }

            if (problem != null) {
                error.setText(problem);
                error.setVisible(true);
                return;
            }

            AppUser target = existing == null ? new AppUser() : existing;
            target.setFullName(fn);
            target.setEmail(em);
            target.setUsername(un);
            org.applyTo(target);
            if (!pw.isEmpty()) {
                target.setPassword(passwordEncoder.encode(pw));
            }
            users.save(target);
            dialog.close();
            refresh();
        });

        FormLayout form = new FormLayout();
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("520px", 2));
        form.add(fullName, email, username, password);
        for (Component field : org.getFields()) {
            form.add(field);
        }
        form.add(error);
        dialog.add(form, new HorizontalLayout(save, cancel));
        dialog.open();
    }
}
