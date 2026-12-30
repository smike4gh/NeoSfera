package com.example.taskmanager.views;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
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
        addClassName("login-page");
        setSizeFull();
        setJustifyContentMode(FlexComponent.JustifyContentMode.CENTER);
        setAlignItems(FlexComponent.Alignment.CENTER);
        getStyle().set("gap", "0");

        Div logo = new Div(new Icon(VaadinIcon.TASKS));
        logo.addClassName("login-logo");
        H1 title = new H1("Менеджер задач NeoSfera");
        title.addClassName("login-title");
        Span subtitle = new Span("Корпоративная система управления задачами");
        subtitle.addClassName("login-subtitle");
        VerticalLayout brand = new VerticalLayout(logo, title, subtitle);
        brand.addClassName("login-brand");
        brand.setPadding(false);
        brand.setSpacing(false);
        brand.setAlignItems(FlexComponent.Alignment.CENTER);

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
        LoginI18n.ErrorMessage error = i18n.getErrorMessage() == null
                ? new LoginI18n.ErrorMessage()
                : i18n.getErrorMessage();
        error.setTitle("Неправильный логин или пароль");
        error.setMessage("Проверьте правильность ввода логина и пароля и попробуйте ещё раз.");
        error.setUsername("Логин");
        error.setPassword("Пароль");
        i18n.setErrorMessage(error);
        login.setI18n(i18n);

        login.setAction("login");
        login.setForgotPasswordButtonVisible(false);
        login.addClassName("login-form-card");

        add(brand, login);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (event.getLocation().getQueryParameters().getParameters().containsKey("error")) {
            login.setError(true);
        }
    }
}
