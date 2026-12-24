package com.example.taskmanager.views;

import com.example.taskmanager.config.BuildInfo;
import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Role;
import com.example.taskmanager.repository.AppUserRepository;
import com.example.taskmanager.service.CurrentUserService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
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
    private final Grid<AppUser> grid = new Grid<>(AppUser.class, false);

    public UsersView(AppUserRepository users, PasswordEncoder passwordEncoder,
                     CurrentUserService currentUsers, BuildInfo buildInfo) {
        super(currentUsers, buildInfo);
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.currentUsers = currentUsers;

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
        grid.addColumn(AppUser::getFullName).setHeader("ФИО").setSortable(true).setFlexGrow(2);
        grid.addColumn(AppUser::getEmail).setHeader("Электронная почта").setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(AppUser::getStream).setHeader("Стрим").setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(AppUser::getUsername).setHeader("Логин").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(u -> u.getRole() == null ? "" : u.getRole().getLabel())
                .setHeader("Роль").setSortable(true)
                .setComparator(u -> u.getRole() == null ? "" : u.getRole().name())
                .setAutoWidth(true).setFlexGrow(0);
        grid.addComponentColumn(u -> {
            Button edit = new Button("Изменить");
            edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            edit.addClickListener(e -> openEditor(u));
            return edit;
        }).setHeader("").setAutoWidth(true).setFlexGrow(0);
    }

    private void refresh() {
        grid.setItems(users.findAll());
    }

    private void openEditor(AppUser existing) {
        Dialog dialog = new Dialog();
        dialog.setWidth("560px");
        dialog.setHeaderTitle(existing == null ? "Новый пользователь" : "Профиль: " + existing.getUsername());

        TextField fullName = new TextField("ФИО");
        fullName.setRequiredIndicatorVisible(true);
        TextField email = new TextField("Электронная почта");
        email.setRequiredIndicatorVisible(true);
        TextField stream = new TextField("Стрим");
        TextField username = new TextField("Логин");
        username.setRequiredIndicatorVisible(true);
        ComboBox<Role> role = new ComboBox<>("Роль", Role.values());
        role.setRequiredIndicatorVisible(true);
        PasswordField password = new PasswordField(existing == null ? "Пароль" : "Новый пароль (необязательно)");
        password.setHelperText(existing == null ? "Минимум 6 символов" : "Оставьте пустым, чтобы не менять");

        boolean self = false;
        if (existing != null) {
            fullName.setValue(existing.getFullName() == null ? "" : existing.getFullName());
            email.setValue(existing.getEmail() == null ? "" : existing.getEmail());
            stream.setValue(existing.getStream() == null ? "" : existing.getStream());
            username.setValue(existing.getUsername());
            role.setValue(existing.getRole());

            AppUser me = currentUsers.get();
            self = me != null && me.getId().equals(existing.getId());
            if (self) {
                username.setEnabled(false);
                role.setEnabled(false);
                password.setLabel("Сменить свой пароль (необязательно)");
            }
        } else {
            role.setValue(Role.EXECUTOR);
        }

        Span error = new Span();
        error.getStyle().set("color", "var(--lumo-error-text-color)");
        error.setVisible(false);

        Button save = new Button("Сохранить", e -> {});
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button cancel = new Button("Отмена", e -> dialog.close());

        boolean editingSelf = self;
        save.addClickListener(e -> {
            String fn = fullName.getValue() == null ? "" : fullName.getValue().trim();
            String em = email.getValue() == null ? "" : email.getValue().trim();
            String st = stream.getValue() == null ? "" : stream.getValue().trim();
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
            } else if (!editingSelf && role.getValue() == null) {
                problem = "Выберите роль";
            }

            if (problem != null) {
                error.setText(problem);
                error.setVisible(true);
                return;
            }

            AppUser target = existing == null ? new AppUser() : existing;
            target.setFullName(fn);
            target.setEmail(em);
            target.setStream(st);
            target.setUsername(un);
            if (!editingSelf) {
                target.setRole(role.getValue());
            }
            if (!pw.isEmpty()) {
                target.setPassword(passwordEncoder.encode(pw));
            }
            users.save(target);
            dialog.close();
            refresh();
        });

        FormLayout form = new FormLayout(fullName, email, stream, username, role, password, error);
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1));
        dialog.add(form, new HorizontalLayout(save, cancel));
        dialog.open();
    }
}
