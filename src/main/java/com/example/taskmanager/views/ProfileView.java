package com.example.taskmanager.views;

import com.example.taskmanager.config.BuildInfo;
import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Role;
import com.example.taskmanager.repository.AppUserRepository;
import com.example.taskmanager.service.CurrentUserService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.security.crypto.password.PasswordEncoder;

@Route("profile")
@PageTitle("Профиль — Менеджер задач NeoSfera")
@RolesAllowed({"ADMIN", "MANAGER", "EXECUTOR"})
public class ProfileView extends BaseView {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserService currentUsers;

    private final TextField fullName = new TextField("ФИО");
    private final TextField email = new TextField("Электронная почта");
    private final TextField stream = new TextField("Стрим");
    private final TextField username = new TextField("Логин");
    private final TextField role = new TextField("Роль");
    private final Span profileMessage = new Span();

    private final PasswordField currentPassword = new PasswordField("Текущий пароль");
    private final PasswordField newPassword = new PasswordField("Новый пароль");
    private final PasswordField repeatPassword = new PasswordField("Повторите новый пароль");
    private final Span passwordMessage = new Span();

    public ProfileView(AppUserRepository users, PasswordEncoder passwordEncoder,
                       CurrentUserService currentUsers, BuildInfo buildInfo) {
        super(currentUsers, buildInfo);
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.currentUsers = currentUsers;

        add(buildTopBar(ProfileView.class));

        AppUser user = currentUsers.get();
        H2 heading = new H2("Профиль");
        heading.getStyle().set("margin", "0");
        add(heading);

        if (user == null) {
            return;
        }

        username.setValue(user.getUsername());
        username.setReadOnly(true);
        role.setValue(user.getRole() == null ? "" : user.getRole().getLabel());
        role.setReadOnly(true);
        // Only an administrator may edit profile fields; other roles change their password only.
        boolean canEditProfile = user.getRole() == Role.ADMIN;
        fullName.setValue(user.getFullName() == null ? "" : user.getFullName());
        email.setValue(user.getEmail() == null ? "" : user.getEmail());
        stream.setValue(user.getStream() == null ? "" : user.getStream());
        fullName.setReadOnly(!canEditProfile);
        email.setReadOnly(!canEditProfile);
        stream.setReadOnly(!canEditProfile);
        fullName.setWidth("360px");
        email.setWidth("360px");
        stream.setWidth("360px");
        username.setWidth("360px");
        role.setWidth("360px");

        Button saveProfile = new Button("Сохранить профиль");
        saveProfile.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        saveProfile.addClickListener(e -> saveProfile());
        profileMessage.getStyle().set("color", "#2e7d32");
        profileMessage.setVisible(false);

        VerticalLayout profileBox = new VerticalLayout(fullName, email, stream, username, role);
        if (canEditProfile) {
            profileBox.add(new com.vaadin.flow.component.orderedlayout.HorizontalLayout(saveProfile, profileMessage));
        } else {
            Span profileHint = new Span("Изменение ФИО, почты и стрима доступно только администратору");
            profileHint.getStyle().set("color", "var(--lumo-secondary-text-color)");
            profileBox.add(profileHint);
        }
        profileBox.setPadding(false);
        profileBox.setSpacing(true);
        add(profileBox);

        H3 passwordHeading = new H3("Смена пароля");
        passwordHeading.getStyle().set("margin-bottom", "0");
        add(passwordHeading);

        currentPassword.setWidth("360px");
        newPassword.setWidth("360px");
        newPassword.setHelperText("Минимум 6 символов");
        repeatPassword.setWidth("360px");

        Button changePassword = new Button("Изменить пароль");
        changePassword.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        changePassword.addClickListener(e -> changePassword());
        passwordMessage.getStyle().set("color", "#c62828");
        passwordMessage.setVisible(false);

        VerticalLayout passwordBox = new VerticalLayout(currentPassword, newPassword, repeatPassword,
                new com.vaadin.flow.component.orderedlayout.HorizontalLayout(changePassword, passwordMessage));
        passwordBox.setPadding(false);
        passwordBox.setSpacing(true);
        add(passwordBox);
    }

    private void saveProfile() {
        AppUser user = currentUsers.get();
        if (user == null) {
            return;
        }
        if (user.getRole() != Role.ADMIN) {
            showProfileMessage("Изменение профиля недоступно для вашей роли", true);
            return;
        }
        String fn = fullName.getValue() == null ? "" : fullName.getValue().trim();
        String em = email.getValue() == null ? "" : email.getValue().trim();
        String st = stream.getValue() == null ? "" : stream.getValue().trim();

        if (fn.isEmpty()) {
            showProfileMessage("Укажите ФИО", true);
            return;
        }
        if (em.isEmpty() || !em.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            showProfileMessage("Укажите корректный адрес электронной почты", true);
            return;
        }
        user.setFullName(fn);
        user.setEmail(em);
        user.setStream(st);
        users.save(user);
        showProfileMessage("Профиль сохранён", false);
    }

    private void changePassword() {
        AppUser user = currentUsers.get();
        if (user == null) {
            return;
        }
        String cur = currentPassword.getValue() == null ? "" : currentPassword.getValue();
        String nw = newPassword.getValue() == null ? "" : newPassword.getValue();
        String rp = repeatPassword.getValue() == null ? "" : repeatPassword.getValue();

        if (cur.isEmpty() || !passwordEncoder.matches(cur, user.getPassword())) {
            showPasswordMessage("Текущий пароль указан неверно");
            return;
        }
        if (nw.length() < 6) {
            showPasswordMessage("Новый пароль должен содержать минимум 6 символов");
            return;
        }
        if (!nw.equals(rp)) {
            showPasswordMessage("Новый пароль и подтверждение не совпадают");
            return;
        }
        user.setPassword(passwordEncoder.encode(nw));
        users.save(user);
        currentPassword.clear();
        newPassword.clear();
        repeatPassword.clear();
        showPasswordMessage("Пароль изменён");
    }

    private void showProfileMessage(String text, boolean error) {
        profileMessage.setText(text);
        profileMessage.getStyle().set("color", error ? "#c62828" : "#2e7d32");
        profileMessage.setVisible(true);
    }

    private void showPasswordMessage(String text) {
        passwordMessage.setText(text);
        passwordMessage.getStyle().set("color",
                text.startsWith("Пароль изменён") ? "#2e7d32" : "#c62828");
        passwordMessage.setVisible(true);
    }
}
