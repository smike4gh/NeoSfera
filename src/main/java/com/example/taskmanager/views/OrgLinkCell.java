package com.example.taskmanager.views;

import com.example.taskmanager.model.UserOrgLink;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.util.List;

/** Renders a user's org-structure links as readable cards (used in Users grid and Profile). */
public final class OrgLinkCell {

    private OrgLinkCell() {
    }

    public static VerticalLayout create(List<UserOrgLink> links) {
        VerticalLayout box = new VerticalLayout();
        box.addClassName("org-links");
        box.setPadding(false);
        box.setSpacing(false);
        if (links == null || links.isEmpty()) {
            Span none = new Span("Связки не указаны");
            none.addClassName("org-value-empty");
            box.add(none);
            return box;
        }
        for (UserOrgLink link : links) {
            Div card = new Div();
            card.addClassName("org-link-card");
            card.add(line(
                    pair("Управление", nameOf(link.getDivision())),
                    pair("Стрим", nameOf(link.getStream()))));
            card.add(line(
                    pair("Кластер", nameOf(link.getCluster())),
                    pair("Команда", nameOf(link.getTeam()))));
            card.add(line(pair("Роль в команде", nameOf(link.getTeamRole()))));
            box.add(card);
        }
        return box;
    }

    private static Div line(Component... pairs) {
        Div line = new Div();
        line.addClassName("org-link-line");
        for (Component pair : pairs) {
            line.add(pair);
        }
        return line;
    }

    private static Div pair(String label, String value) {
        Div pair = new Div();
        pair.addClassName("org-pair");
        Span l = new Span(label);
        l.addClassName("org-label");
        Span v = new Span(value);
        v.addClassName("org-value");
        if ("—".equals(value)) {
            v.addClassName("org-value-empty");
        }
        pair.add(l, v);
        return pair;
    }

    private static String nameOf(Object entity) {
        return entity == null ? "—" : entity.toString();
    }
}
