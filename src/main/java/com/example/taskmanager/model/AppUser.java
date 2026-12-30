package com.example.taskmanager.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "app_users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", length = 200)
    private String fullName;

    @Column(length = 200)
    private String email;

    @Column(nullable = false, unique = true, length = 100)
    private String username;

    @Column(nullable = false, length = 200)
    private String password;

    /** UI colour scheme; null (rows created before the field existed) is treated as DARK. */
    @Enumerated(EnumType.STRING)
    @Column(name = "theme", length = 10)
    private ThemeMode theme = ThemeMode.DARK;

    /** Роль в приложении (администратор / руководитель / исполнитель). */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "app_role_id")
    private AppRole appRole;

    /** Время последнего успешного входа в приложение. */
    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    /** Время последнего изменения пароля (создание пользователя или смена/сброс пароля). */
    @Column(name = "password_changed_at")
    private LocalDateTime passwordChangedAt;

    /** Связки с оргструктурой: Управление, Стрим, Кластер, Команда, Роль в структуре. */
    @OneToMany(mappedBy = "user", fetch = FetchType.EAGER)
    @OrderBy("id")
    private List<UserOrgLink> orgLinks = new ArrayList<>();

    public AppUser() {
    }

    public AppUser(String username, String password) {
        this.username = username;
        this.password = password;
    }

    /**
     * Application role derived from the «Роли в приложении» dictionary entry.
     * Used by Spring Security (@RolesAllowed) and the task permission service.
     */
    @Transient
    public Role getRole() {
        if (appRole == null || appRole.getCode() == null) {
            return null;
        }
        try {
            return Role.valueOf(appRole.getCode().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Human-readable application role name from the dictionary. */
    @Transient
    public String getAppRoleName() {
        if (appRole != null && appRole.getName() != null && !appRole.getName().isBlank()) {
            return appRole.getName();
        }
        Role role = getRole();
        return role == null ? "" : role.getLabel();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public ThemeMode getTheme() {
        return theme == null ? ThemeMode.DARK : theme;
    }

    public void setTheme(ThemeMode theme) {
        this.theme = theme;
    }

    public LocalDateTime getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(LocalDateTime lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
    }

    public LocalDateTime getPasswordChangedAt() {
        return passwordChangedAt;
    }

    public void setPasswordChangedAt(LocalDateTime passwordChangedAt) {
        this.passwordChangedAt = passwordChangedAt;
    }

    public AppRole getAppRole() {
        return appRole;
    }

    public void setAppRole(AppRole appRole) {
        this.appRole = appRole;
    }

    public List<UserOrgLink> getOrgLinks() {
        return orgLinks == null ? new ArrayList<>() : orgLinks;
    }

    public void setOrgLinks(List<UserOrgLink> orgLinks) {
        this.orgLinks = orgLinks == null ? new ArrayList<>() : orgLinks;
    }

    /** Display name for combo boxes and tables. */
    public String displayName() {
        if (fullName != null && !fullName.isBlank()) {
            return fullName;
        }
        return username;
    }

    @Override
    public String toString() {
        return displayName();
    }
}
