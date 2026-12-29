package com.example.taskmanager.views;

import com.example.taskmanager.config.BuildInfo;
import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Role;
import com.example.taskmanager.model.UserOrgLink;
import com.example.taskmanager.repository.AppUserRepository;
import com.example.taskmanager.repository.UserOrgLinkRepository;
import com.example.taskmanager.service.CurrentUserService;
import com.example.taskmanager.service.NotificationHub;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;

@Route("profile")
@PageTitle("Профиль — Менеджер задач NeoSfera")
@RolesAllowed({"ADMIN", "MANAGER", "EXECUTOR"})
public class ProfileView extends BaseView {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserService currentUsers;
    private final UserOrgLinkRepository userOrgLinks;

    private final TextField fullName = new TextField("ФИО");
    private final TextField email = new TextField("Электронная почта");
    private final TextField username = new TextField("Логин");
    private final TextField appRole = new TextField("Роль в приложении");
    private final Span profileMessage = new Span();

    private final PasswordField currentPassword = new PasswordField("Текущий пароль");
    private final PasswordField newPassword = new PasswordField("Новый пароль");
    private final PasswordField repeatPassword = new PasswordField("Повторите новый пароль");
    private final Span passwordMessage = new Span();

    public ProfileView(AppUserRepository users, PasswordEncoder passwordEncoder,
                       CurrentUserService currentUsers, BuildInfo buildInfo,
                       UserOrgLinkRepository userOrgLinks, NotificationHub notificationHub) {
        super(currentUsers, buildInfo, notificationHub);
        getStyle().set("max-width", "1140px");
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.currentUsers = currentUsers;
        this.userOrgLinks = userOrgLinks;

        add(buildTopBar(ProfileView.class));
        add(buildPageHeading("Профиль", "Личные данные, доступы и безопасность аккаунта"));

        AppUser user = currentUsers.get();
        if (user == null) {
            return;
        }

        VerticalLayout cards = new VerticalLayout();
        cards.addClassName("app-profile-cards");
        cards.setPadding(false);
        cards.setSpacing(false);

        // ----- Личные данные -----
        username.setValue(user.getUsername());
        username.setReadOnly(true);
        appRole.setValue(user.getAppRoleName());
        appRole.setReadOnly(true);
        // Only an administrator may edit profile fields; other roles change their password only.
        boolean canEditProfile = user.getRole() == Role.ADMIN;
        fullName.setValue(user.getFullName() == null ? "" : user.getFullName());
        email.setValue(user.getEmail() == null ? "" : user.getEmail());
        fullName.setReadOnly(!canEditProfile);
        email.setReadOnly(!canEditProfile);
        fullName.setWidthFull();
        email.setWidthFull();
        username.setWidthFull();
        appRole.setWidthFull();

        FormLayout profileForm = new FormLayout(fullName, email, username, appRole);
        profileForm.setWidthFull();
        profileForm.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("560px", 2));

        Button saveProfile = new Button("Сохранить профиль");
        saveProfile.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        saveProfile.addClassName("app-primary");
        saveProfile.addClickListener(e -> saveProfile());
        profileMessage.addClassName("form-success");
        profileMessage.setVisible(false);

        HorizontalLayout profileFooter = new HorizontalLayout();
        profileFooter.addClassName("app-form-actions");
        profileFooter.setWidthFull();
        if (canEditProfile) {
            profileFooter.add(saveProfile, profileMessage);
        } else {
            Span profileHint = new Span("Изменение ФИО и почты доступно только администратору");
            profileHint.addClassName("app-card-hint");
            profileFooter.add(profileHint);
        }

        VerticalLayout profileCard = new VerticalLayout();
        profileCard.addClassName("app-card");
        profileCard.setPadding(false);
        profileCard.setSpacing(false);
        Span profileTitle = new Span("Личные данные");
        profileTitle.addClassName("app-card-title");
        profileCard.add(profileTitle, profileForm, profileFooter);

        // ----- Связки оргструктуры -----
        List<UserOrgLink> links = userOrgLinks.findByUserIdOrderByIdAsc(user.getId());
        VerticalLayout linksCard = new VerticalLayout();
        linksCard.addClassName("app-card");
        linksCard.setPadding(false);
        linksCard.setSpacing(false);
        Span linksTitle = new Span("Оргструктура");
        linksTitle.addClassName("app-card-title");
        Span linksHint = new Span("Изменение связок оргструктуры — в разделе «Пользователи»");
        linksHint.addClassName("app-card-hint");
        linksCard.add(linksTitle, OrgLinkCell.create(links), linksHint);

        // ----- Смена пароля -----
        currentPassword.setWidthFull();
        newPassword.setWidthFull();
        newPassword.setHelperText("Минимум 6 символов");
        repeatPassword.setWidthFull();

        FormLayout passwordForm = new FormLayout(currentPassword, newPassword, repeatPassword);
        passwordForm.setWidthFull();
        passwordForm.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("560px", 2));
        passwordForm.setColspan(currentPassword, 2);

        Button changePassword = new Button("Изменить пароль");
        changePassword.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        changePassword.addClassName("app-primary");
        changePassword.addClickListener(e -> changePassword());
        passwordMessage.addClassName("form-error");
        passwordMessage.setVisible(false);

        HorizontalLayout passwordFooter = new HorizontalLayout(changePassword, passwordMessage);
        passwordFooter.addClassName("app-form-actions");
        passwordFooter.setWidthFull();

        VerticalLayout passwordCard = new VerticalLayout();
        passwordCard.addClassName("app-card");
        passwordCard.setPadding(false);
        passwordCard.setSpacing(false);
        Span passwordTitle = new Span("Смена пароля");
        passwordTitle.addClassName("app-card-title");
        passwordCard.add(passwordTitle, passwordForm, passwordFooter);

        cards.add(profileCard, linksCard, passwordCard);
        add(cards);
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
        user.setPasswordChangedAt(LocalDateTime.now());
        users.save(user);
        currentPassword.clear();
        newPassword.clear();
        repeatPassword.clear();
        showPasswordMessage("Пароль изменён");
    }

    private void showProfileMessage(String text, boolean error) {
        profileMessage.setText(text);
        profileMessage.removeClassName("form-success");
        profileMessage.removeClassName("form-error");
        profileMessage.addClassName(error ? "form-error" : "form-success");
        profileMessage.setVisible(true);
    }

    private void showPasswordMessage(String text) {
        passwordMessage.setText(text);
        passwordMessage.removeClassName("form-success");
        passwordMessage.removeClassName("form-error");
        passwordMessage.addClassName(
                text.startsWith("Пароль изменён") ? "form-success" : "form-error");
        passwordMessage.setVisible(true);
    }
}
