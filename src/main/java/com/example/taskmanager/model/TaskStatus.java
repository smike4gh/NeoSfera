package com.example.taskmanager.model;

public enum TaskStatus {
    ASSIGNED("Назначено", "#1565c0"),
    IN_PROGRESS("В работе", "#ed6c02"),
    DONE("Выполнено", "#2e7d32");

    private final String label;
    private final String color;

    TaskStatus(String label, String color) {
        this.label = label;
        this.color = color;
    }

    public String getLabel() {
        return label;
    }

    public String getColor() {
        return color;
    }

    @Override
    public String toString() {
        return label;
    }
}
