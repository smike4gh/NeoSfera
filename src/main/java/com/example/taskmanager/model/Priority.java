package com.example.taskmanager.model;

public enum Priority {
    LOW("Низкий", "#2e7d32"),
    MEDIUM("Средний", "#ed6c02"),
    HIGH("Высокий", "#c62828");

    private final String label;
    private final String color;

    Priority(String label, String color) {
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
