package com.example.taskmanager.views;

import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.login.LoginForm;
import com.vaadin.flow.component.login.LoginI18n;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

@Route(value = "login", autoLayout = false)
@PageTitle("Вход — Менеджер задач NeoSfera")
@AnonymousAllowed
public class LoginView extends VerticalLayout implements BeforeEnterObserver {

    private final LoginForm login = new LoginForm();

    public LoginView() {
        setSizeFull();
        setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        setAlignItems(FlexComponent.Alignment.CENTER);
        getStyle().set("background", "var(--lumo-contrast-5pct)");

        H1 title = new H1("Менеджер задач NeoSfera");
        title.getStyle().set("margin-bottom", "var(--lumo-space-m)");

        LoginI18n i18n = LoginI18n.createDefault();
        LoginI18n.Header header = new LoginI18n.Header();
        header.setTitle("Вход");
        header.setDescription("Войдите, чтобы управлять задачами");
        i18n.setHeader(header);
        if (i18n.getForm() == null) {
            i18n.setForm(new LoginI18n.Form());
        }
        i18n.getForm().setTitle("Вход");
        i18n.getForm().setUsername("Логин");
        i18n.getForm().setPassword("Пароль");
        i18n.getForm().setSubmit("Войти");
        i18n.getForm().setForgotPassword("");
        login.setI18n(i18n);

        login.setAction("login");
        login.setForgotPasswordButtonVisible(false);
        login.getStyle().set("background", "var(--lumo-base-color)")
                .set("border-radius", "12px")
                .set("padding", "var(--lumo-space-m)")
                .set("box-shadow", "var(--lumo-box-shadow-m)");

        add(title, login);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (event.getLocation().getQueryParameters().getParameters().containsKey("error")) {
            login.setError(true);
        }
    }
}
