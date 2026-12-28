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
import com.vaadin.flow.component.html.H2;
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
        addClassName("app-root");
        setWidthFull();
        setPadding(true);
        setSpacing(true);
        getStyle().set("max-width", "1380px").set("margin", "0 auto")
                .set("min-height", "100vh");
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

    /** Installs client-side helpers for toggling and showing browser notifications. */
    private void installNotificationScript(UI ui) {
        if (ui == null) {
            return;
        }
        ui.getPage().executeJs(
                "window.notificationsKey = 'neosfera_notifications_' + $0;"
                        + "window.isTaskNotificationsEnabled = function() {"
                        + "  if (!('Notification' in window)) return false;"
                        + "  if (Notification.permission !== 'granted') return false;"
                        + "  var v = null;"
                        + "  try { v = localStorage.getItem(window.notificationsKey); } catch (e) {}"
                        + "  return v === null || v === 'on';"
                        + "};"
                        + "window.applyTaskNotificationState = function() {"
                        + "  var btn = document.querySelector('[data-notifications-btn]');"
                        + "  if (!btn) return;"
                        + "  var enabled = window.isTaskNotificationsEnabled();"
                        + "  btn.classList.toggle('notifications-on', enabled);"
                        + "  btn.setAttribute('aria-pressed', enabled ? 'true' : 'false');"
                        + "  var label = enabled ? 'Выключить уведомления' : 'Включить уведомления';"
                        + "  btn.setAttribute('title', label);"
                        + "  btn.setAttribute('aria-label', label);"
                        + "  var icon = btn.querySelector('vaadin-icon');"
                        + "  if (icon) { icon.setAttribute('icon', enabled ? 'vaadin:bell' : 'vaadin:bell-slash-o'); }"
                        + "};"
                        + "window.toggleTaskNotifications = function() {"
                        + "  if (!('Notification' in window)) { alert('Браузер не поддерживает уведомления'); return; }"
                        + "  if (window.isTaskNotificationsEnabled()) {"
                        + "    try { localStorage.setItem(window.notificationsKey, 'off'); } catch (e) {}"
                        + "    window.applyTaskNotificationState();"
                        + "    return;"
                        + "  }"
                        + "  if (Notification.permission === 'denied') { alert('Уведомления запрещены в настройках браузера'); return; }"
                        + "  if (Notification.permission === 'granted') {"
                        + "    try { localStorage.setItem(window.notificationsKey, 'on'); } catch (e) {}"
                        + "    window.applyTaskNotificationState();"
                        + "    return;"
                        + "  }"
                        + "  Notification.requestPermission().then(function(p) {"
                        + "    if (p === 'granted') {"
                        + "      try { localStorage.setItem(window.notificationsKey, 'on'); } catch (e) {}"
                        + "      window.applyTaskNotificationState();"
                        + "    }"
                        + "  });"
                        + "};"
                        + "window.showTaskNotification = function(title, body) {"
                        + "  if (!('Notification' in window)) return;"
                        + "  if (!window.isTaskNotificationsEnabled()) return;"
                        + "  try {"
                        + "    var n = new Notification(title, {body: body});"
                        + "    n.onclick = function() { window.focus(); n.close(); };"
                        + "  } catch (e) { console.log('Notification error', e); }"
                        + "};"
                        + "if (!window.__neosferaStorageListener) {"
                        + "  window.__neosferaStorageListener = true;"
                        + "  window.addEventListener('storage', function(ev) {"
                        + "    if (ev.key === window.notificationsKey) window.applyTaskNotificationState();"
                        + "  });"
                        + "}"
                        + "setTimeout(function() { window.applyTaskNotificationState(); }, 150);",
                currentUsername());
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

    /** Page heading with title, subtitle and optional right-side actions. */
    protected HorizontalLayout buildPageHeading(String title, String subtitle, Component... actions) {
        H2 heading = new H2(title);
        heading.addClassName("app-page-title");
        VerticalLayout headingBox = new VerticalLayout();
        headingBox.addClassName("app-page-heading");
        headingBox.setPadding(false);
        headingBox.setSpacing(false);
        headingBox.add(heading);
        if (subtitle != null && !subtitle.isBlank()) {
            Span sub = new Span(subtitle);
            sub.addClassName("app-page-subtitle");
            headingBox.add(sub);
        }
        HorizontalLayout header = new HorizontalLayout(headingBox);
        header.addClassName("app-page-header");
        header.setWidthFull();
        header.setAlignItems(FlexComponent.Alignment.END);
        header.setFlexGrow(1, headingBox);
        for (Component action : actions) {
            if (action != null) {
                header.add(action);
            }
        }
        return header;
    }

    protected Component buildTopBar(Class<?> activeView) {
        Span brand = new Span("Менеджер задач NeoSfera");
        brand.addClassName("app-brand");

        Span version = new Span("v" + (appVersion.isBlank() ? "dev" : appVersion));
        version.addClassName("app-version");
        if (!buildDate.isBlank()) {
            version.getElement().setAttribute("title", "Сборка от " + buildDate);
        }
        Span brandSpacer = new Span(" ");
        Div brandRow = new Div(version, brand, brandSpacer);
        brandRow.addClassName("app-brand-row");

        Tab tasksTab = new Tab("Задачи");
        Tab archiveTab = new Tab("Архив");
        Tab usersTab = new Tab("Пользователи");
        Tab profileTab = new Tab("Профиль");

        Tabs tabs = new Tabs();
        tabs.addClassName("app-tabs");
        tabs.add(tasksTab);
        tabs.add(archiveTab);
        if (isAdmin() || isManager()) {
            tabs.add(usersTab);
        }
        tabs.add(profileTab);
        if (activeView == ArchiveView.class) {
            tabs.setSelectedTab(archiveTab);
        } else if ((isAdmin() || isManager()) && activeView == UsersView.class) {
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
            } else if (selected == archiveTab && activeView != ArchiveView.class) {
                UI.getCurrent().navigate(ArchiveView.class);
            } else if (selected == usersTab && activeView != UsersView.class) {
                UI.getCurrent().navigate(UsersView.class);
            } else if (selected == profileTab && activeView != ProfileView.class) {
                UI.getCurrent().navigate(ProfileView.class);
            }
        });
        HorizontalLayout nav = new HorizontalLayout(tabs);
        nav.addClassName("app-nav");
        nav.setAlignItems(FlexComponent.Alignment.CENTER);
        nav.setSpacing(false);

        Span user = new Span("Вы: " + currentUsername());
        user.addClassName("app-user-chip");

        Button notifications = new Button();
        notifications.setIcon(new Icon(VaadinIcon.BELL_SLASH_O));
        notifications.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        notifications.addClassName("app-icon-btn");
        notifications.getElement().setAttribute("data-notifications-btn", "");
        notifications.getElement().setAttribute("aria-label", "Включить уведомления");
        notifications.getElement().setAttribute("aria-pressed", "false");
        notifications.getElement().setAttribute("title", "Включить уведомления");
        notifications.getElement().executeJs(
                "this.addEventListener('click', function() {"
                        + " if (window.toggleTaskNotifications) window.toggleTaskNotifications();"
                        + " });"
                        + "setTimeout(function() {"
                        + " if (window.applyTaskNotificationState) window.applyTaskNotificationState();"
                        + " }, 200);");

        Button logout = new Button("Выйти", e -> logout());
        logout.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        logout.addClassName("app-logout-btn");

        AppUser me = baseUsers == null ? null : baseUsers.get();
        ThemeMode startMode = me == null ? ThemeMode.DARK : me.getTheme();
        Button themeToggle = new Button();
        themeToggle.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        themeToggle.addClassName("app-theme-btn");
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
        right.addClassName("app-actions");
        right.setAlignItems(FlexComponent.Alignment.CENTER);
        right.setSpacing(false);

        HorizontalLayout bar = new HorizontalLayout(nav, right);
        bar.addClassName("app-nav-row");
        bar.setWidthFull();
        bar.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        bar.setAlignItems(FlexComponent.Alignment.CENTER);

        VerticalLayout header = new VerticalLayout(brandRow, bar);
        header.addClassName("app-header");
        header.setPadding(false);
        header.setSpacing(false);
        header.setWidthFull();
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
