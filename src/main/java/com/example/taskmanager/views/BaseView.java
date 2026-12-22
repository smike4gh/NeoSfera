package com.example.taskmanager.views;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.server.VaadinServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

public abstract class BaseView extends VerticalLayout {

    protected BaseView() {
        setSizeFull();
        setPadding(true);
        setSpacing(true);
        getStyle().set("max-width", "1320px").set("margin", "0 auto");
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

    protected Component buildTopBar(Class<?> activeView) {
        Span brand = new Span("Менеджер задач NeoSfera");
        brand.getStyle()
                .set("font-size", "clamp(24px, 3vw, 32px)")
                .set("font-weight", "700")
                .set("letter-spacing", "0.2px")
                .set("line-height", "1.15")
                .set("text-align", "center")
                .set("color", "var(--lumo-body-text-color)");

        HorizontalLayout brandRow = new HorizontalLayout(brand);
        brandRow.setWidthFull();
        brandRow.setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        brandRow.setAlignItems(FlexComponent.Alignment.CENTER);
        brandRow.setPadding(false);
        brandRow.setSpacing(false);

        Tab tasksTab = new Tab("Задачи");
        Tab usersTab = new Tab("Пользователи");
        Tab profileTab = new Tab("Профиль");

        Tabs tabs = new Tabs();
        tabs.add(tasksTab);
        if (isAdmin()) {
            tabs.add(usersTab);
        }
        tabs.add(profileTab);
        if (isAdmin() && activeView == UsersView.class) {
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

        Button logout = new Button("Выйти", e -> logout());
        logout.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);

        HorizontalLayout right = new HorizontalLayout(user, logout);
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

    protected void logout() {
        VaadinServletRequest request = VaadinServletRequest.getCurrent();
        if (request != null) {
            new SecurityContextLogoutHandler().logout(request.getHttpServletRequest(), null, null);
        }
        UI.getCurrent().getPage().setLocation("/login");
    }
}
