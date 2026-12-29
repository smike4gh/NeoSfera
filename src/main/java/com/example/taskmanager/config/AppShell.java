package com.example.taskmanager.config;

import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.ColorScheme;
import com.vaadin.flow.theme.aura.Aura;

/** Application shell: Aura theme and dark colour scheme by default. */
@StyleSheet(Aura.STYLESHEET)
@StyleSheet("public/styles/app.css")
@ColorScheme(ColorScheme.Value.DARK)
public class AppShell implements AppShellConfigurator {
}
