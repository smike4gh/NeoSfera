package com.example.taskmanager.config;

import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.ColorScheme;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.theme.aura.Aura;

/** Application shell: Aura theme, dark colour scheme by default, server push for notifications. */
@Push
@StyleSheet(Aura.STYLESHEET)
@StyleSheet("public/styles/app.css")
@ColorScheme(ColorScheme.Value.DARK)
public class AppShell implements AppShellConfigurator {
}
