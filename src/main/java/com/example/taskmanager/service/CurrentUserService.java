package com.example.taskmanager.service;

import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.ThemeMode;
import com.example.taskmanager.repository.AppUserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

    private final AppUserRepository users;

    public CurrentUserService(AppUserRepository users) {
        this.users = users;
    }

    /** Currently authenticated AppUser, or null when anonymous (e.g. on the login view). */
    public AppUser get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return null;
        }
        return users.findByUsername(auth.getName()).orElse(null);
    }

    /** Saves the user's chosen colour scheme (DARK or LIGHT). */
    public void updateTheme(AppUser user, ThemeMode theme) {
        if (user == null || user.getId() == null || theme == null) {
            return;
        }
        user.setTheme(theme);
        users.save(user);
    }
}
