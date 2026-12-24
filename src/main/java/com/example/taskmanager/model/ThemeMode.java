package com.example.taskmanager.model;

/** User-selectable UI colour scheme. Dark is the default. */
public enum ThemeMode {

    DARK("Тёмная"),
    LIGHT("Светлая");

    private final String label;

    ThemeMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** The other scheme (for the toggle button). */
    public ThemeMode other() {
        return this == DARK ? LIGHT : DARK;
    }

    @Override
    public String toString() {
        return label;
    }
}
