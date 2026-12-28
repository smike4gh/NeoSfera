package com.example.taskmanager.security;

import com.example.taskmanager.repository.AppUserRepository;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** Records the time of every successful sign-in in app_users.last_login_at. */
@Component
public class LastLoginListener {

    private final AppUserRepository users;

    public LastLoginListener(AppUserRepository users) {
        this.users = users;
    }

    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        Authentication auth = event.getAuthentication();
        if (auth == null || auth.getName() == null || auth.getName().isBlank()) {
            return;
        }
        users.updateLastLoginAt(auth.getName(), LocalDateTime.now());
    }
}
