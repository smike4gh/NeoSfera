package com.example.taskmanager.service;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Tracks active Vaadin UIs per user and delivers browser notifications
 * about newly assigned tasks via Vaadin server push.
 */
@Service
public class NotificationHub {

    public static class Subscription {
        final Long userId;
        final UI ui;
        final Component target;

        Subscription(Long userId, UI ui, Component target) {
            this.userId = userId;
            this.ui = ui;
            this.target = target;
        }
    }

    private final Map<Long, CopyOnWriteArrayList<Subscription>> subscriptions = new ConcurrentHashMap<>();

    public void register(Long userId, UI ui, Component target) {
        if (userId == null || ui == null || target == null) {
            return;
        }
        subscriptions.computeIfAbsent(userId, k -> new CopyOnWriteArrayList<>())
                .add(new Subscription(userId, ui, target));
    }

    public void unregister(Long userId, Component target) {
        if (userId == null || target == null) {
            return;
        }
        CopyOnWriteArrayList<Subscription> list = subscriptions.get(userId);
        if (list == null) {
            return;
        }
        list.removeIf(s -> s.target == target);
        if (list.isEmpty()) {
            subscriptions.remove(userId, list);
        }
    }

    @EventListener
    public void onTaskAssigned(TaskAssignedEvent event) {
        if (event == null || event.getAssigneeId() == null) {
            return;
        }
        List<Subscription> list = subscriptions.get(event.getAssigneeId());
        if (list == null || list.isEmpty()) {
            return;
        }
        String title = event.getTaskNumber() == null
                ? "Вам назначена задача"
                : "Вам назначена задача № " + event.getTaskNumber();
        String body = event.getTitle() == null ? "" : event.getTitle();
        for (Subscription sub : list) {
            UI ui = sub.ui;
            try {
                if (ui == null || ui.isClosing()) {
                    continue;
                }
                ui.access(() -> sub.target.getElement().executeJs(
                        "window.showTaskNotification && window.showTaskNotification($0, $1)",
                        title, body));
            } catch (Exception ignored) {
                // UI may have been closed concurrently — nothing to do.
            }
        }
    }
}
