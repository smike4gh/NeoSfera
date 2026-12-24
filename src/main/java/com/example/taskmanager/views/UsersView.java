package com.example.taskmanager.views;

import com.example.taskmanager.config.BuildInfo;
import com.example.taskmanager.model.AppRole;
import com.example.taskmanager.model.AppUser;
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
import com.example.taskmanager.service.NotificationHub;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
    private final UserOrgLinkRepository userOrgLinks;
    private final Grid<AppUser> grid = new Grid<>(AppUser.class, false);

    public UsersView(AppUserRepository users, PasswordEncoder passwordEncoder,
                     CurrentUserService currentUsers, BuildInfo buildInfo,
                     DivisionRepository divisions, StreamRepository streams,
                     ClusterRepository clusters, TeamRepository teams,
                     TeamRoleRepository teamRoles, AppRoleRepository appRoles,
                     UserOrgLinkRepository userOrgLinks, NotificationHub notificationHub) {
        super(currentUsers, buildInfo, notificationHub);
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
            List<UserOrgLink> links = u.getOrgLinks();
            if (links.isEmpty()) {
                box.add(line("—"));
            } else {
                for (UserOrgLink link : links) {
                    box.add(line("Управление: " + nameOf(link.getDivision())
                            + " · Стрим: " + nameOf(link.getStream())));
                    box.add(line("Кластер: " + nameOf(link.getCluster())
                            + " · Команда: " + nameOf(link.getTeam())));
                    box.add(line("Роль в команде: " + nameOf(link.getTeamRole())));
                }
            }
            return box;
        }).setHeader("Оргструктура (связки)").setFlexGrow(3);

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
        dialog.setWidth("min(1250px, 95vw)");
        dialog.setHeaderTitle(existing == null ? "Новый пользователь" : "Профиль: " + existing.getUsername());

        TextField fullName = new TextField("ФИО");
        fullName.setRequiredIndicatorVisible(true);
        TextField email = new TextField("Электронная почта");
        email.setRequiredIndicatorVisible(true);
        TextField username = new TextField("Логин");
        username.setRequiredIndicatorVisible(true);
        PasswordField password = new PasswordField(existing == null ? "Пароль" : "Новый пароль (необязательно)");
        password.setHelperText(existing == null ? "Минимум 6 символов" : "Оставьте пустым, чтобы не менять");

        ComboBox<AppRole> appRole = new ComboBox<>("Роль в приложении");
        appRole.setRequiredIndicatorVisible(true);
        appRole.setWidthFull();
        List<AppRole> roleItems = new ArrayList<>(appRoles.findAll());
        roleItems.sort(Comparator.comparing(AppRole::getId));
        appRole.setItems(roleItems);

        List<UserOrgLink> links = new ArrayList<>();
        Set<Long> removedLinkIds = new HashSet<>();
        boolean self = false;
        if (existing != null) {
            fullName.setValue(existing.getFullName() == null ? "" : existing.getFullName());
            email.setValue(existing.getEmail() == null ? "" : existing.getEmail());
            username.setValue(existing.getUsername());
            appRole.setValue(findRole(roleItems, existing.getAppRole()));
            links.addAll(userOrgLinks.findByUserIdOrderByIdAsc(existing.getId()));

            AppUser me = currentUsers.get();
            self = me != null && me.getId().equals(existing.getId());
            if (self) {
                username.setEnabled(false);
                appRole.setEnabled(false);
                password.setLabel("Сменить свой пароль (необязательно)");
            }
        } else {
            appRole.setValue(findRoleCode(roleItems, "EXECUTOR"));
        }

        Grid<UserOrgLink> linksGrid = new Grid<>(UserOrgLink.class, false);
        linksGrid.setHeight("230px");
        linksGrid.addColumn(l -> nameOf(l.getDivision())).setHeader("Управление").setAutoWidth(true);
        linksGrid.addColumn(l -> nameOf(l.getStream())).setHeader("Стрим").setAutoWidth(true);
        linksGrid.addColumn(l -> nameOf(l.getCluster())).setHeader("Кластер").setAutoWidth(true);
        linksGrid.addColumn(l -> nameOf(l.getTeam())).setHeader("Команда").setAutoWidth(true);
        linksGrid.addColumn(l -> nameOf(l.getTeamRole())).setHeader("Роль в команде").setAutoWidth(true);
        Runnable refreshLinks = () -> linksGrid.setItems(new ArrayList<>(links));

        linksGrid.addComponentColumn(link -> {
            Button editLink = new Button("Изменить");
            editLink.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            editLink.addClickListener(ev -> openLinkEditor(link, links, refreshLinks));
            Button removeLink = new Button("Удалить");
            removeLink.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            removeLink.addClickListener(ev -> {
                if (link.getId() != null) {
                    removedLinkIds.add(link.getId());
                }
                links.remove(link);
                refreshLinks.run();
            });
            return new HorizontalLayout(editLink, removeLink);
        }).setHeader("").setAutoWidth(true);

        Button addLink = new Button("Добавить связку");
        addLink.addClickListener(ev -> openLinkEditor(null, links, refreshLinks));
        HorizontalLayout linksHeader = new HorizontalLayout(new H3("Связки оргструктуры"), addLink);
        linksHeader.setWidthFull();
        linksHeader.setAlignItems(FlexComponent.Alignment.CENTER);
        linksHeader.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        refreshLinks.run();

        Span error = new Span();
        error.getStyle().set("color", "#c62828");
        error.setVisible(false);

        Button save = new Button("Сохранить", e -> {});
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button cancel = new Button("Отмена", e -> dialog.close());

        boolean editingSelf = self;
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
            } else if (!editingSelf && appRole.getValue() == null) {
                problem = "Выберите роль в приложении";
            } else if (links.isEmpty()) {
                problem = "Добавьте хотя бы одну связку оргструктуры (Управление, Стрим, Кластер, Команда, Роль в команде)";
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
            if (!editingSelf && appRole.getValue() != null) {
                target.setAppRole(appRole.getValue());
            }
            if (!pw.isEmpty()) {
                target.setPassword(passwordEncoder.encode(pw));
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
        form.add(fullName, email, username, password, appRole);
        form.add(error);
        dialog.add(form, linksHeader, linksGrid, new HorizontalLayout(save, cancel));
        dialog.open();
    }

    private void openLinkEditor(UserOrgLink link, List<UserOrgLink> links, Runnable onChanged) {
        Dialog dialog = new Dialog();
        dialog.setWidth("700px");
        dialog.setHeaderTitle(link == null ? "Новая связка" : "Связка оргструктуры");

        OrgFields fields = new OrgFields(divisions, streams, clusters, teams, teamRoles);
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
            if (link == null) {
                UserOrgLink created = new UserOrgLink();
                fields.applyTo(created);
                links.add(created);
            } else {
                fields.applyTo(link);
            }
            dialog.close();
            onChanged.run();
        });

        FormLayout form = new FormLayout();
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("520px", 2));
        for (Component field : fields.getFields()) {
            form.add(field);
        }
        form.add(error);
        dialog.add(form, new HorizontalLayout(save, cancel));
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
}
