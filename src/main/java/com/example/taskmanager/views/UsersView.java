package com.example.taskmanager.views;

import com.example.taskmanager.config.BuildInfo;
import com.example.taskmanager.model.AppRole;
import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Role;
import com.example.taskmanager.model.UserOrgLink;
import com.example.taskmanager.repository.AppRoleRepository;
import com.example.taskmanager.repository.AppUserRepository;
import com.example.taskmanager.repository.ClusterRepository;
import com.example.taskmanager.repository.DivisionRepository;
import com.example.taskmanager.repository.StreamRepository;
import com.example.taskmanager.repository.TeamRepository;
import com.example.taskmanager.repository.TeamRoleRepository;
import com.example.taskmanager.repository.UserOrgLinkRepository;
import com.example.taskmanager.service.CurrentUserService;
import com.example.taskmanager.service.NotificationEventService;
import com.example.taskmanager.service.UserScopeService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Route("users")
@PageTitle("Пользователи — Менеджер задач NeoSfera")
@RolesAllowed({"ADMIN", "MANAGER"})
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
    private final UserOrgLinkRepository userOrgLinks;
    private final UserScopeService userScope;
    private final NotificationEventService notificationEvents;
    private final Grid<AppUser> grid = new Grid<>(AppUser.class, false);

    public UsersView(AppUserRepository users, PasswordEncoder passwordEncoder,
                     CurrentUserService currentUsers, BuildInfo buildInfo,
                     DivisionRepository divisions, StreamRepository streams,
                     ClusterRepository clusters, TeamRepository teams,
                     TeamRoleRepository teamRoles, AppRoleRepository appRoles,
                     UserOrgLinkRepository userOrgLinks,
                     UserScopeService userScope,
                     NotificationEventService notificationEvents) {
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
        this.userOrgLinks = userOrgLinks;
        this.userScope = userScope;
        this.notificationEvents = notificationEvents;

        add(buildTopBar(UsersView.class));

        AppUser actor = currentUsers.get();
        String subtitle = actor != null && actor.getRole() == Role.MANAGER
                ? "Сотрудники в рамках ваших связок оргструктуры"
                : "Сотрудники, роли и доступы";
        Button add = new Button("Добавить пользователя", new Icon(VaadinIcon.PLUS));
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        add.addClassName("app-primary");
        add.addClickListener(e -> openEditor(null));
        add(buildPageHeading("Пользователи", subtitle, add));

        buildGrid();
        Div tableCard = new Div(grid);
        tableCard.addClassName("app-table-card");
        tableCard.setWidthFull();
        add(tableCard);
        refresh();
    }

    private void buildGrid() {
        grid.setWidthFull();
        grid.setHeight("auto");
        grid.setAllRowsVisible(true);

        grid.addComponentColumn(u -> {
            Div avatar = new Div();
            avatar.addClassName("user-avatar");
            avatar.setText(initials(u));
            VerticalLayout meta = new VerticalLayout();
            meta.addClassName("user-meta");
            meta.setPadding(false);
            meta.setSpacing(false);
            Span name = new Span(u.getFullName() == null || u.getFullName().isBlank()
                    ? u.getUsername() : u.getFullName());
            name.addClassName("user-name");
            Span mail = new Span(u.getEmail() == null ? "" : u.getEmail());
            mail.addClassName("user-mail");
            meta.add(name, mail);
            HorizontalLayout cell = new HorizontalLayout(avatar, meta);
            cell.addClassName("user-cell");
            cell.setAlignItems(FlexComponent.Alignment.CENTER);
            cell.setPadding(false);
            cell.setSpacing(false);
            return cell;
        }).setHeader("Пользователь").setFlexGrow(2).setSortable(true)
                .setComparator(u -> u.getFullName() == null ? "" : u.getFullName());

        grid.addColumn(AppUser::getUsername).setHeader("Логин").setAutoWidth(true).setFlexGrow(0);

        grid.addColumn(AppUser::getAppRoleName).setHeader("Роль в приложении")
                .setAutoWidth(true).setFlexGrow(0).setSortable(true);

        grid.addComponentColumn(u -> OrgLinkCell.create(u.getOrgLinks()))
                .setHeader("Оргструктура").setFlexGrow(3);

        grid.addComponentColumn(u -> {
            if (!userScope.canManageUser(currentUsers.get(), u)) {
                return new Span("—");
            }
            Button edit = new Button(new Icon(VaadinIcon.EDIT));
            edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            edit.addClassName("app-ghost");
            edit.getElement().setAttribute("title", "Изменить");
            edit.getElement().setAttribute("aria-label", "Изменить");
            edit.addClickListener(e -> openEditor(u));
            return edit;
        }).setHeader("").setAutoWidth(true).setFlexGrow(0);
    }

    private static String initials(AppUser u) {
        String source = u.getFullName() == null ? "" : u.getFullName().trim();
        if (source.isEmpty()) {
            source = u.getUsername() == null ? "" : u.getUsername().trim();
        }
        String[] parts = source.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (!part.isEmpty() && sb.length() < 2) {
                sb.append(Character.toUpperCase(part.charAt(0)));
            }
        }
        return sb.length() == 0 ? "?" : sb.toString();
    }

    private static String nameOf(Object entity) {
        return entity == null ? "—" : entity.toString();
    }

    private void refresh() {
        grid.setItems(userScope.visibleUsers(currentUsers.get()));
    }

    private void openEditor(AppUser existing) {
        AppUser actor = currentUsers.get();
        if (actor == null || !userScope.canCreateUser(actor)) {
            return;
        }
        boolean adminActor = actor.getRole() == Role.ADMIN;
        if (existing != null && !userScope.canManageUser(actor, existing)) {
            return;
        }
        Dialog dialog = new Dialog();
        dialog.setWidth("min(1250px, 95vw)");
        dialog.setHeaderTitle(existing == null ? "Новый пользователь" : "Профиль: " + existing.getUsername());

        TextField fullName = new TextField("ФИО");
        fullName.setRequiredIndicatorVisible(true);
        TextField email = new TextField("Электронная почта");
        email.setRequiredIndicatorVisible(true);
        TextField username = new TextField("Логин");
        username.setRequiredIndicatorVisible(true);
        PasswordField password = existing == null ? new PasswordField("Пароль") : null;
        if (password != null) {
            password.setHelperText("Минимум 6 символов");
        }

        ComboBox<AppRole> appRole = new ComboBox<>("Роль в приложении");
        appRole.setRequiredIndicatorVisible(true);
        appRole.setWidthFull();
        List<AppRole> roleItems = new ArrayList<>(appRoles.findAll());
        roleItems.sort(Comparator.comparing(AppRole::getId));
        if (!adminActor) {
            List<AppRole> onlyExecutor = new ArrayList<>();
            for (AppRole r : roleItems) {
                if (r.getCode() != null && "EXECUTOR".equalsIgnoreCase(r.getCode().trim())) {
                    onlyExecutor.add(r);
                }
            }
            roleItems = onlyExecutor;
        }
        appRole.setItems(roleItems);

        List<UserOrgLink> links = new ArrayList<>();
        Set<Long> removedLinkIds = new HashSet<>();
        boolean self = false;
        int preservedLinkCount = 0;
        if (existing != null) {
            fullName.setValue(existing.getFullName() == null ? "" : existing.getFullName());
            email.setValue(existing.getEmail() == null ? "" : existing.getEmail());
            username.setValue(existing.getUsername());
            appRole.setValue(findRole(roleItems, existing.getAppRole()));
            List<UserOrgLink> allLinks = userOrgLinks.findByUserIdOrderByIdAsc(existing.getId());
            if (adminActor) {
                links.addAll(allLinks);
            } else {
                for (UserOrgLink l : allLinks) {
                    if (userScope.linkWithinScope(actor, l)) {
                        links.add(l);
                    } else {
                        preservedLinkCount++;
                    }
                }
            }

            AppUser me = currentUsers.get();
            self = me != null && me.getId().equals(existing.getId());
            if (self) {
                username.setEnabled(false);
                appRole.setEnabled(false);
            }
            if (!adminActor) {
                username.setEnabled(false);
                appRole.setEnabled(false);
            }
        } else {
            appRole.setValue(findRoleCode(roleItems, "EXECUTOR"));
            if (!adminActor) {
                appRole.setEnabled(false);
            }
        }
        final int preservedExistingLinks = preservedLinkCount;

        VerticalLayout linksList = new VerticalLayout();
        linksList.addClassName("org-links");
        linksList.addClassName("org-dialog-links");
        linksList.setPadding(false);
        linksList.setSpacing(false);
        final Runnable[] refreshLinksHolder = new Runnable[1];
        Runnable refreshLinks = () -> {
            linksList.removeAll();
            if (links.isEmpty()) {
                Span noLinks = new Span("Связки не указаны");
                noLinks.addClassName("app-card-hint");
                linksList.add(noLinks);
                return;
            }
            for (UserOrgLink link : links) {
                Div card = OrgLinkCell.card(link);
                Button editLink = new Button(new Icon(VaadinIcon.EDIT));
                editLink.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
                editLink.addClassName("app-ghost");
                editLink.getElement().setAttribute("title", "Изменить");
                editLink.getElement().setAttribute("aria-label", "Изменить");
                editLink.addClickListener(ev -> openLinkEditor(link, links, refreshLinksHolder[0]));
                Button removeLink = new Button(new Icon(VaadinIcon.TRASH));
                removeLink.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
                removeLink.addClassName("app-ghost");
                removeLink.addClassName("remove-link-btn");
                removeLink.getElement().setAttribute("title", "Удалить");
                removeLink.getElement().setAttribute("aria-label", "Удалить");
                removeLink.addClickListener(ev -> {
                    if (link.getId() != null) {
                        removedLinkIds.add(link.getId());
                    }
                    links.remove(link);
                    refreshLinksHolder[0].run();
                });
                HorizontalLayout actions = new HorizontalLayout(editLink, removeLink);
                actions.addClassName("org-link-actions");
                card.add(actions);
                linksList.add(card);
            }
        };
        refreshLinksHolder[0] = refreshLinks;

        Button addLink = new Button("Добавить связку");
        addLink.addClickListener(ev -> openLinkEditor(null, links, refreshLinks));
        HorizontalLayout linksHeader = new HorizontalLayout(new H3("Связки оргструктуры"), addLink);
        linksHeader.setWidthFull();
        linksHeader.setAlignItems(FlexComponent.Alignment.CENTER);
        linksHeader.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        Span scopeHint = new Span();
        if (!adminActor) {
            scopeHint.setText("Доступны только связки в рамках ваших назначенных управлений, стримов, кластеров и команд");
            scopeHint.getStyle().set("font-size", "12px").set("color", "var(--lumo-secondary-text-color)");
        }
        refreshLinks.run();

        Span error = new Span();
        error.getStyle().set("color", "#c62828");
        error.setVisible(false);

        VerticalLayout resetBox = null;
        if (existing != null && actor != null
                && (actor.getRole() == Role.ADMIN || actor.getRole() == Role.MANAGER)) {
            Button resetPassword = new Button("Сбросить пароль", new Icon(VaadinIcon.REFRESH));
            resetPassword.addClassName("reset-password-btn");
            Span resetHint = new Span("Сгенерирует временный пароль и отправит его пользователю через таблицу уведомлений");
            resetHint.getStyle().set("font-size", "12px")
                    .set("color", "var(--lumo-secondary-text-color)");
            Span resetStatus = new Span();
            resetStatus.getStyle().set("font-size", "12px");
            resetStatus.setVisible(false);
            resetPassword.addClickListener(ev -> {
                if (existing.getId() == null) {
                    return;
                }
                String temp = generateTemporaryPassword();
                existing.setPassword(passwordEncoder.encode(temp));
                existing.setPasswordChangedAt(LocalDateTime.now());
                users.save(existing);
                String by = actor.getRole() == Role.ADMIN ? "Администратор" : "Руководитель";
                notificationEvents.notifyUser(existing,
                        by + " сбросил ваш пароль. Новый временный пароль: " + temp
                                + ". Смените его после входа в профиле.");
                resetStatus.setText("Пароль сброшен. Уведомление для " + existing.getUsername()
                        + " добавлено в таблицу уведомлений.");
                resetStatus.getStyle().set("color", "var(--lumo-success-text-color)");
                resetStatus.setVisible(true);
            });
            resetBox = new VerticalLayout(resetPassword, resetHint, resetStatus);
            resetBox.setPadding(false);
            resetBox.setSpacing(false);
            resetBox.setWidthFull();
        }

        Button save = new Button("Сохранить", e -> {});
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button cancel = new Button("Отмена", e -> dialog.close());

        boolean editingSelf = self;
        save.addClickListener(e -> {
            String fn = fullName.getValue() == null ? "" : fullName.getValue().trim();
            String em = email.getValue() == null ? "" : email.getValue().trim();
            String un = username.getValue() == null ? "" : username.getValue().trim();
            String pw = password == null || password.getValue() == null ? "" : password.getValue();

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
            } else if (!editingSelf && appRole.getValue() == null) {
                problem = "Выберите роль в приложении";
            } else if (links.isEmpty() && preservedExistingLinks == 0) {
                problem = "Добавьте хотя бы одну связку оргструктуры (Управление, Стрим, Кластер, Команда, Роль в команде)";
            }

            if (problem != null) {
                error.setText(problem);
                error.setVisible(true);
                return;
            }

            if (existing != null && !userScope.canManageUser(actor, existing)) {
                error.setText("Недостаточно прав для изменения этого пользователя");
                error.setVisible(true);
                return;
            }
            if (existing == null && !userScope.canCreateUser(actor)) {
                error.setText("Недостаточно прав для добавления пользователя");
                error.setVisible(true);
                return;
            }
            if (!adminActor) {
                for (UserOrgLink l : links) {
                    if (!userScope.linkWithinScope(actor, l)) {
                        error.setText("Можно назначать только связки в рамках ваших управлений, стримов, кластеров и команд");
                        error.setVisible(true);
                        return;
                    }
                }
            }
            AppUser target = existing == null ? new AppUser() : existing;
            target.setFullName(fn);
            target.setEmail(em);
            if (adminActor) {
                target.setUsername(un);
                if (!editingSelf && appRole.getValue() != null) {
                    target.setAppRole(appRole.getValue());
                }
            } else if (existing == null) {
                target.setUsername(un);
                target.setAppRole(appRole.getValue());
            }
            if (existing == null && !pw.isEmpty()) {
                target.setPassword(passwordEncoder.encode(pw));
                target.setPasswordChangedAt(LocalDateTime.now());
            }
            target = users.save(target);
            for (Long rid : removedLinkIds) {
                if (rid != null) {
                    userOrgLinks.deleteById(rid);
                }
            }
            for (UserOrgLink link : links) {
                link.setUser(target);
                userOrgLinks.save(link);
            }
            dialog.close();
            refresh();
        });

        FormLayout form = new FormLayout();
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("520px", 2));
        form.add(fullName, email, username);
        if (password != null) {
            form.add(password);
        }
        form.add(appRole);
        if (resetBox != null) {
            form.add(resetBox);
            form.setColspan(resetBox, 2);
        }
        form.add(error);
        dialog.add(form, linksHeader, scopeHint, linksList, new HorizontalLayout(save, cancel));
        dialog.open();
    }

    private void openLinkEditor(UserOrgLink link, List<UserOrgLink> links, Runnable onChanged) {
        AppUser actor = currentUsers.get();
        boolean adminActor = actor != null && actor.getRole() == Role.ADMIN;
        Dialog dialog = new Dialog();
        dialog.setWidth("700px");
        dialog.setHeaderTitle(link == null ? "Новая связка" : "Связка оргструктуры");

        OrgFields fields = new OrgFields(divisions, streams, clusters, teams, teamRoles,
                adminActor ? null : userScope.allowedDivisions(actor),
                adminActor ? null : userScope.allowedStreams(actor),
                adminActor ? null : userScope.allowedClusters(actor),
                adminActor ? null : userScope.allowedTeams(actor));
        fields.setLink(link);

        Span error = new Span();
        error.getStyle().set("color", "#c62828");
        error.setVisible(false);

        Button save = new Button("Сохранить");
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button cancel = new Button("Отмена", e -> dialog.close());
        save.addClickListener(e -> {
            String problem = fields.validate();
            if (problem != null) {
                error.setText(problem);
                error.setVisible(true);
                return;
            }
            UserOrgLink candidate = new UserOrgLink();
            fields.applyTo(candidate);
            if (actor == null || (!adminActor && !userScope.linkWithinScope(actor, candidate))) {
                error.setText("Связка вне ваших назначенных управлений, стримов, кластеров и команд");
                error.setVisible(true);
                return;
            }
            if (link == null) {
                links.add(candidate);
            } else {
                link.copyFrom(candidate);
            }
            dialog.close();
            onChanged.run();
        });

        Div treeWrapper = new Div(fields.getTreeComponent());
        treeWrapper.setWidthFull();
        dialog.add(treeWrapper, error, new HorizontalLayout(save, cancel));
        dialog.open();
    }

    private static AppRole findRole(List<AppRole> roles, AppRole target) {
        if (target == null || target.getId() == null) {
            return null;
        }
        for (AppRole r : roles) {
            if (target.getId().equals(r.getId())) {
                return r;
            }
        }
        return null;
    }

    private static AppRole findRoleCode(List<AppRole> roles, String code) {
        for (AppRole r : roles) {
            if (r.getCode() != null && r.getCode().equalsIgnoreCase(code)) {
                return r;
            }
        }
        return null;
    }

    private static String generateTemporaryPassword() {
        final String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
        SecureRandom random = new SecureRandom();
        StringBuilder out = new StringBuilder(10);
        do {
            out.setLength(0);
            for (int i = 0; i < 10; i++) {
                out.append(chars.charAt(random.nextInt(chars.length())));
            }
        } while (!out.chars().anyMatch(Character::isDigit) || !out.chars().anyMatch(Character::isLetter));
        return out.toString();
    }
}
