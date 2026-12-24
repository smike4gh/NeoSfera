package com.example.taskmanager.views;

import com.example.taskmanager.config.BuildInfo;
import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.ThemeMode;
import com.example.taskmanager.service.CurrentUserService;
import com.example.taskmanager.service.NotificationHub;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.page.ColorScheme;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.server.VaadinServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

public abstract class BaseView extends VerticalLayout {

    private final CurrentUserService baseUsers;
    private final NotificationHub notificationHub;
    private final String appVersion;
    private final String buildDate;
    private Long attachedUserId;

    protected BaseView(CurrentUserService baseUsers, BuildInfo buildInfo, NotificationHub notificationHub) {
        this.baseUsers = baseUsers;
        this.notificationHub = notificationHub;
        this.appVersion = buildInfo == null || buildInfo.getVersion() == null ? "" : buildInfo.getVersion();
        this.buildDate = buildInfo == null || buildInfo.getBuildDate() == null ? "" : buildInfo.getBuildDate();
        setSizeFull();
        setPadding(true);
        setSpacing(true);
        getStyle().set("max-width", "1320px").set("margin", "0 auto");
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        applySavedTheme(attachEvent.getUI());
        installNotificationScript(attachEvent.getUI());
        AppUser me = baseUsers == null ? null : baseUsers.get();
        attachedUserId = me == null ? null : me.getId();
        if (notificationHub != null && attachedUserId != null) {
            notificationHub.register(attachedUserId, attachEvent.getUI(), this);
        }
    }

    @Override
    protected void onDetach(DetachEvent detachEvent) {
        if (notificationHub != null) {
            notificationHub.unregister(attachedUserId, this);
        }
        attachedUserId = null;
        super.onDetach(detachEvent);
    }

    /** Installs client-side helpers for browser notifications (Notification API). */
    private void installNotificationScript(UI ui) {
        if (ui == null) {
            return;
        }
        ui.getPage().executeJs(
                "window.showTaskNotification = function(title, body) {"
                        + "  if (!('Notification' in window)) return;"
                        + "  if (Notification.permission === 'granted') {"
                        + "    try {"
                        + "      var n = new Notification(title, {body: body});"
                        + "      n.onclick = function() { window.focus(); n.close(); };"
                        + "    } catch (e) { console.log('Notification error', e); }"
                        + "  }"
                        + "};"
                        + "window.enableBrowserNotifications = function() {"
                        + "  if (!('Notification' in window)) { alert('Браузер не поддерживает уведомления'); return; }"
                        + "  if (Notification.permission === 'granted') { alert('Уведомления уже включены'); return; }"
                        + "  if (Notification.permission === 'denied') { alert('Уведомления запрещены в настройках браузера'); return; }"
                        + "  Notification.requestPermission();"
                        + "};"
        );
    }

    /** Applies the colour scheme stored on the signed-in user (DARK when unknown). */
    private void applySavedTheme(UI ui) {
        if (ui == null) {
            return;
        }
        AppUser me = baseUsers == null ? null : baseUsers.get();
        ThemeMode mode = me == null ? ThemeMode.DARK : me.getTheme();
        ui.getPage().setColorScheme(mode == ThemeMode.LIGHT
                ? ColorScheme.Value.LIGHT
                : ColorScheme.Value.DARK);
    }

    protected String currentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? "" : auth.getName();
    }

    protected boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    protected boolean isManager() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_MANAGER".equals(a.getAuthority()));
    }

    protected Component buildTopBar(Class<?> activeView) {
        Span brand = new Span("Менеджер задач NeoSfera");
        brand.getStyle()
                .set("font-size", "clamp(24px, 3vw, 32px)")
                .set("font-weight", "700")
                .set("letter-spacing", "0.2px")
                .set("line-height", "1.15")
                .set("text-align", "center")
                .set("color", "var(--lumo-body-text-color)");

        Span version = new Span("v" + (appVersion.isBlank() ? "dev" : appVersion));
        version.getStyle()
                .set("font-size", "12px")
                .set("font-weight", "600")
                .set("letter-spacing", "0.3px")
                .set("color", "var(--lumo-secondary-text-color)")
                .set("white-space", "nowrap");
        if (!buildDate.isBlank()) {
            version.getElement().setAttribute("title", "Сборка от " + buildDate);
        }
        Span brandSpacer = new Span();
        Div brandRow = new Div(version, brand, brandSpacer);
        brandRow.getStyle()
                .set("display", "grid")
                .set("grid-template-columns", "1fr auto 1fr")
                .set("align-items", "center")
                .set("width", "100%");

        Tab tasksTab = new Tab("Задачи");
        Tab usersTab = new Tab("Пользователи");
        Tab profileTab = new Tab("Профиль");

        Tabs tabs = new Tabs();
        tabs.add(tasksTab);
        if (isAdmin() || isManager()) {
            tabs.add(usersTab);
        }
        tabs.add(profileTab);
        if ((isAdmin() || isManager()) && activeView == UsersView.class) {
            tabs.setSelectedTab(usersTab);
        } else if (activeView == ProfileView.class) {
            tabs.setSelectedTab(profileTab);
        } else {
            tabs.setSelectedTab(tasksTab);
        }
        tabs.addSelectedChangeListener(e -> {
            if (!e.isFromClient() || e.getSelectedTab() == null) {
                return;
            }
            Tab selected = e.getSelectedTab();
            if (selected == tasksTab && activeView != MainView.class) {
                UI.getCurrent().navigate(MainView.class);
            } else if (selected == usersTab && activeView != UsersView.class) {
                UI.getCurrent().navigate(UsersView.class);
            } else if (selected == profileTab && activeView != ProfileView.class) {
                UI.getCurrent().navigate(ProfileView.class);
            }
        });
        HorizontalLayout nav = new HorizontalLayout(tabs);
        nav.setAlignItems(FlexComponent.Alignment.CENTER);
        nav.setSpacing(true);

        Span user = new Span("Вы: " + currentUsername());
        user.getStyle().set("color", "var(--lumo-secondary-text-color)");

        Button notifications = new Button();
        notifications.setIcon(new Icon(VaadinIcon.BELL_O));
        notifications.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        notifications.setTooltipText("Включить уведомления в браузере");
        notifications.getElement().setAttribute("aria-label", "Включить уведомления в браузере");
        notifications.getElement().executeJs(
                "this.addEventListener('click', function() {"
                        + " if (window.enableBrowserNotifications) window.enableBrowserNotifications();"
                        + " });");

        Button logout = new Button("Выйти", e -> logout());
        logout.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);

        AppUser me = baseUsers == null ? null : baseUsers.get();
        ThemeMode startMode = me == null ? ThemeMode.DARK : me.getTheme();
        Button themeToggle = new Button();
        themeToggle.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        themeToggle.getElement().setAttribute("aria-label", "Переключить тему");
        applyThemeButton(themeToggle, startMode);
        themeToggle.addClickListener(e -> {
            AppUser current = baseUsers == null ? null : baseUsers.get();
            ThemeMode now = current == null ? ThemeMode.DARK : current.getTheme();
            ThemeMode next = now.other();
            if (current != null) {
                baseUsers.updateTheme(current, next);
            }
            UI ui = UI.getCurrent();
            if (ui != null) {
                ui.getPage().setColorScheme(next == ThemeMode.LIGHT
                        ? ColorScheme.Value.LIGHT
                        : ColorScheme.Value.DARK);
            }
            applyThemeButton(themeToggle, next);
        });

        HorizontalLayout right = new HorizontalLayout(user, notifications, themeToggle, logout);
        right.setAlignItems(FlexComponent.Alignment.CENTER);
        right.setSpacing(true);

        HorizontalLayout bar = new HorizontalLayout(nav, right);
        bar.setWidthFull();
        bar.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        bar.setAlignItems(FlexComponent.Alignment.CENTER);
        bar.getStyle()
                .set("border-bottom", "1px solid var(--lumo-contrast-10pct)")
                .set("padding-bottom", "8px");

        VerticalLayout header = new VerticalLayout(brandRow, bar);
        header.setPadding(false);
        header.setSpacing(false);
        header.setWidthFull();
        header.getStyle().set("gap", "8px");
        return header;
    }

    /** Toggle button shows the scheme it will switch to. */
    private void applyThemeButton(Button button, ThemeMode current) {
        button.setIcon(new Icon(current == ThemeMode.DARK ? VaadinIcon.SUN_O : VaadinIcon.MOON_O));
        button.setText(current == ThemeMode.DARK ? "Светлая тема" : "Тёмная тема");
    }

    protected void logout() {
        VaadinServletRequest request = VaadinServletRequest.getCurrent();
        if (request != null) {
            new SecurityContextLogoutHandler().logout(request.getHttpServletRequest(), null, null);
        }
        UI.getCurrent().getPage().setLocation("/login");
    }
}
