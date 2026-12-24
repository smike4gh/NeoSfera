package com.example.taskmanager.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Build information injected from Maven-filtered application.properties. */
@Component
public class BuildInfo {

    @Value("${app.version:dev}")
    private String version;

    @Value("${app.build.date:}")
    private String buildDate;

    public String getVersion() {
        return version;
    }

    /** Build date normalised to dd.MM.yyyy (Maven writes an ISO-8601 timestamp). */
    public String getBuildDate() {
        if (buildDate == null || buildDate.isBlank()) {
            return "";
        }
        try {
            String datePart = buildDate.length() >= 10 ? buildDate.substring(0, 10) : buildDate;
            return java.time.LocalDate.parse(datePart)
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        } catch (RuntimeException e) {
            return buildDate;
        }
    }
}
