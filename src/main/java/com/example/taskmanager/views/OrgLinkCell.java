package com.example.taskmanager.views;

import com.example.taskmanager.model.UserOrgLink;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import java.util.List;

/** Renders a user's org-structure links as photo-style cards: label + value on its own line. */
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
            box.add(card(link));
        }
        return box;
    }

    /** One photo-style card with all five fields, each on a separate row. */
    public static Div card(UserOrgLink link) {
        Div card = new Div();
        card.addClassName("org-link-card");
        if (link == null) {
            return card;
        }
        card.add(
                row("Управление", nameOf(link.getDivision())),
                row("Стрим", nameOf(link.getStream())),
                row("Кластер", nameOf(link.getCluster())),
                row("Команда", nameOf(link.getTeam())),
                row("Роль в структуре", nameOf(link.getTeamRole())));
        return card;
    }

    private static Div row(String label, String value) {
        Div row = new Div();
        row.addClassName("org-row");
        Span l = new Span(label);
        l.addClassName("org-label");
        Span v = new Span(value);
        v.addClassName("org-value");
        if ("—".equals(value) || "-".equals(value)) {
            v.addClassName("org-value-empty");
        }
        row.add(l, v);
        return row;
    }

    private static String nameOf(Object entity) {
        return entity == null ? "—" : entity.toString();
    }
}
