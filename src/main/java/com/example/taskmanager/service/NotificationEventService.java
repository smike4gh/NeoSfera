package com.example.taskmanager.service;

import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.NotificationEvent;
import com.example.taskmanager.model.Task;
import com.example.taskmanager.repository.NotificationEventRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Writes notification events to the notification_events table for the external
 * notification delivery application. Each event targets the task assignee.
 */
@Service
public class NotificationEventService {

    private final NotificationEventRepository repository;

    public NotificationEventService(NotificationEventRepository repository) {
        this.repository = repository;
    }

    /**
     * Queues a notification to the task assignee. Self-actions (the assignee is
     * also the actor) are not queued; tasks without an assignee are ignored.
     */
    public void notifyAssignee(Task task, AppUser actor, String message) {
        if (task == null || message == null || message.isBlank()) {
            return;
        }
        AppUser assignee = task.getAssignee();
        if (assignee == null || assignee.getUsername() == null || assignee.getUsername().isBlank()) {
            return;
        }
        if (actor != null && assignee.getId() != null && assignee.getId().equals(actor.getId())) {
            return;
        }
        notifyUser(assignee, message);
    }

    /**
     * Queues a notification to an arbitrary application user (for example,
     * password reset instructions). Unlike task events, self-notification is allowed.
     */
    public void notifyUser(AppUser recipient, String message) {
        if (recipient == null || message == null || message.isBlank()) {
            return;
        }
        if (recipient.getUsername() == null || recipient.getUsername().isBlank()) {
            return;
        }
        NotificationEvent event = new NotificationEvent();
        event.setAssigneeLogin(recipient.getUsername());
        event.setAssigneeEmail(recipient.getEmail());
        event.setMessage(message);
        event.setCreatedAt(LocalDateTime.now());
        // sent_at намеренно остаётся пустым: его заполнит приложение нотификаций
        event.setSentAt(null);
        repository.save(event);
    }
}
