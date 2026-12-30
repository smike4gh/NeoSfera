package com.example.taskmanager.views;

import com.example.taskmanager.model.Cluster;
import com.example.taskmanager.model.Division;
import com.example.taskmanager.model.Stream;
import com.example.taskmanager.model.Team;
import com.example.taskmanager.model.TeamRole;
import com.example.taskmanager.model.UserOrgLink;
import com.example.taskmanager.repository.ClusterRepository;
import com.example.taskmanager.repository.DivisionRepository;
import com.example.taskmanager.repository.StreamRepository;
import com.example.taskmanager.repository.TeamRepository;
import com.example.taskmanager.repository.TeamRoleRepository;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Five linked dictionary selectors of one user org link:
 * Управление → Стрим → Кластер → Команда → Роль в структуре.
 * All fields are required; selection is strictly sequential: each next field
 * becomes available only after the previous one is selected.
 */
public class OrgFields {

    private final DivisionRepository divisions;
    private final StreamRepository streams;
    private final ClusterRepository clusters;
    private final TeamRepository teams;
    private final TeamRoleRepository teamRoles;

    private final ComboBox<Division> division = new ComboBox<>();
    private final ComboBox<Stream> stream = new ComboBox<>();
    private final ComboBox<Cluster> cluster = new ComboBox<>();
    private final ComboBox<Team> team = new ComboBox<>();
    private final ComboBox<TeamRole> teamRole = new ComboBox<>();
    private final List<Division> allowedDivisions;
    private final List<Stream> allowedStreams;
    private final List<Cluster> allowedClusters;
    private final List<Team> allowedTeams;

    private boolean loading;
    private boolean readOnly;

    public OrgFields(DivisionRepository divisions, StreamRepository streams,
                     ClusterRepository clusters, TeamRepository teams,
                     TeamRoleRepository teamRoles) {
        this(divisions, streams, clusters, teams, teamRoles, null, null, null, null);
    }

    /** Overload with allowed dictionary subsets (null = no restriction, empty = none allowed). */
    public OrgFields(DivisionRepository divisions, StreamRepository streams,
                     ClusterRepository clusters, TeamRepository teams,
                     TeamRoleRepository teamRoles, List<Division> allowedDivisions,
                     List<Stream> allowedStreams, List<Cluster> allowedClusters,
                     List<Team> allowedTeams) {
        this.divisions = divisions;
        this.streams = streams;
        this.clusters = clusters;
        this.teams = teams;
        this.teamRoles = teamRoles;
        this.allowedDivisions = allowedDivisions;
        this.allowedStreams = allowedStreams;
        this.allowedClusters = allowedClusters;
        this.allowedTeams = allowedTeams;

        for (ComboBox<?> box : Arrays.asList(division, stream, cluster, team, teamRole)) {
            box.setWidthFull();
            box.setRequiredIndicatorVisible(true);
            box.setClearButtonVisible(false);
        }
        division.getElement().setAttribute("aria-label", "Управление");
        stream.getElement().setAttribute("aria-label", "Стрим");
        cluster.getElement().setAttribute("aria-label", "Кластер");
        team.getElement().setAttribute("aria-label", "Команда");
        teamRole.getElement().setAttribute("aria-label", "Роль в структуре");

        division.addValueChangeListener(e -> {
            if (!loading && e.isFromClient()) {
                refreshStreams();
            }
        });
        stream.addValueChangeListener(e -> {
            if (!loading && e.isFromClient()) {
                refreshClusters();
            }
        });
        cluster.addValueChangeListener(e -> {
            if (!loading && e.isFromClient()) {
                refreshTeams();
            }
        });
        team.addValueChangeListener(e -> {
            if (!loading && e.isFromClient()) {
                if (team.getValue() == null) {
                    teamRole.clear();
                }
                updateEnabledState();
            }
        });
        updateEnabledState();
    }

    public List<Component> getFields() {
        return Arrays.asList(division, stream, cluster, team, teamRole);
    }

    /**
     * Returns the selectors arranged as a photo-style card, one field per line:
     * Управление → Стрим → Кластер → Команда → Роль в структуре.
     */
    public Div getTreeComponent() {
        Div card = new Div();
        card.addClassName("org-tree");
        card.addClassName("org-card");
        card.add(row("Управление", division, true));
        card.add(row("Стрим", stream, true));
        card.add(row("Кластер", cluster, true));
        card.add(row("Команда", team, true));
        card.add(row("Роль в структуре", teamRole, true));
        return card;
    }

    private static Div row(String label, Component field, boolean required) {
        Div row = new Div();
        row.addClassName("org-row");
        Span l = new Span(label);
        l.addClassName("org-label");
        if (required) {
            Span star = new Span("*");
            star.addClassName("org-required");
            l.add(star);
        }
        Div value = new Div(field);
        value.addClassName("org-value");
        value.addClassName("org-field");
        row.add(l, value);
        return row;
    }

    /** Prefills the selectors from a link (or empty for a new one). */
    public void setLink(UserOrgLink link) {
        loading = true;
        List<Division> allDivisions = allDivisions();
        division.setItems(allDivisions);
        Division d = link == null ? null : match(allDivisions, link.getDivision(), Division::getId);
        division.setValue(d);

        List<Stream> streamItems = filteredStreams(d);
        stream.setItems(streamItems);
        Stream s = link == null ? null : match(streamItems, link.getStream(), Stream::getId);
        stream.setValue(s);

        List<Cluster> clusterItems = filteredClusters(s);
        cluster.setItems(clusterItems);
        Cluster c = link == null ? null : match(clusterItems, link.getCluster(), Cluster::getId);
        cluster.setValue(c);

        List<Team> teamItems = filteredTeams(s, c);
        team.setItems(teamItems);
        Team t = link == null ? null : match(teamItems, link.getTeam(), Team::getId);
        team.setValue(t);

        List<TeamRole> roleItems = sorted(teamRoles.findAll(), TeamRole::getId);
        teamRole.setItems(roleItems);
        teamRole.setValue(link == null ? null : match(roleItems, link.getTeamRole(), TeamRole::getId));
        loading = false;
        updateEnabledState();
    }

    /** Copies the selected dictionary values onto the link. */
    public void applyTo(UserOrgLink link) {
        link.setDivision(division.getValue());
        link.setStream(stream.getValue());
        link.setCluster(cluster.getValue());
        link.setTeam(team.getValue());
        link.setTeamRole(teamRole.getValue());
    }

    /** Returns a validation error text or null when all required values are selected. */
    public String validate() {
        if (division.getValue() == null) {
            return "Выберите управление";
        }
        if (stream.getValue() == null) {
            return "Выберите стрим";
        }
        if (cluster.getValue() == null) {
            return "Выберите кластер";
        }
        if (team.getValue() == null) {
            return "Выберите команду";
        }
        if (teamRole.getValue() == null) {
            return "Выберите роль в структуре";
        }
        return null;
    }

    public void setReadOnly(boolean readOnly) {
        this.readOnly = readOnly;
        for (ComboBox<?> box : Arrays.asList(division, stream, cluster, team, teamRole)) {
            box.setReadOnly(readOnly);
            box.setRequiredIndicatorVisible(!readOnly);
        }
        updateEnabledState();
    }

    /** Enables only the next step of the chain: Управление → Стрим → Кластер → Команда → Роль. */
    private void updateEnabledState() {
        if (readOnly) {
            for (ComboBox<?> box : Arrays.asList(division, stream, cluster, team, teamRole)) {
                box.setEnabled(true);
            }
            return;
        }
        boolean hasDivision = division.getValue() != null;
        boolean hasStream = hasDivision && stream.getValue() != null;
        boolean hasCluster = hasStream && cluster.getValue() != null;
        boolean hasTeam = hasCluster && team.getValue() != null;
        division.setEnabled(true);
        stream.setEnabled(hasDivision);
        cluster.setEnabled(hasStream);
        team.setEnabled(hasCluster);
        teamRole.setEnabled(hasTeam);
    }

    // ---- cascading filters ----

    private void refreshStreams() {
        loading = true;
        List<Stream> items = filteredStreams(division.getValue());
        stream.setItems(items);
        stream.setValue(null);
        cluster.setItems(List.of());
        cluster.setValue(null);
        team.setItems(List.of());
        team.setValue(null);
        teamRole.setValue(null);
        loading = false;
        updateEnabledState();
    }

    private void refreshClusters() {
        loading = true;
        List<Cluster> items = filteredClusters(stream.getValue());
        cluster.setItems(items);
        cluster.setValue(null);
        team.setItems(List.of());
        team.setValue(null);
        teamRole.setValue(null);
        loading = false;
        updateEnabledState();
    }

    private void refreshTeams() {
        loading = true;
        List<Team> items = filteredTeams(stream.getValue(), cluster.getValue());
        team.setItems(items);
        team.setValue(null);
        teamRole.setValue(null);
        loading = false;
        updateEnabledState();
    }

    private List<Division> allDivisions() {
        if (allowedDivisions != null) {
            return sorted(allowedDivisions, Division::getId);
        }
        return sorted(divisions.findAll(), Division::getId);
    }

    private List<Stream> allStreams() {
        if (allowedStreams != null) {
            return sorted(allowedStreams, Stream::getId);
        }
        return sorted(streams.findAll(), Stream::getId);
    }

    private List<Cluster> allClusters() {
        if (allowedClusters != null) {
            return sorted(allowedClusters, Cluster::getId);
        }
        return sorted(clusters.findAll(), Cluster::getId);
    }

    private List<Team> allTeams() {
        if (allowedTeams != null) {
            return sorted(allowedTeams, Team::getId);
        }
        return sorted(teams.findAll(), Team::getId);
    }

    private List<Stream> filteredStreams(Division d) {
        List<Stream> result = new ArrayList<>();
        if (d == null || d.getId() == null) {
            result.addAll(allStreams());
        } else {
            for (Stream s : allStreams()) {
                if (s.getDivision() != null && d.getId().equals(s.getDivision().getId())) {
                    result.add(s);
                }
            }
        }
        result.sort(Comparator.comparing(Stream::getId));
        return result;
    }

    private List<Cluster> filteredClusters(Stream s) {
        List<Cluster> result = new ArrayList<>();
        if (s == null || s.getId() == null) {
            result.addAll(allClusters());
        } else {
            for (Cluster c : allClusters()) {
                if (c.getStream() != null && s.getId().equals(c.getStream().getId())) {
                    result.add(c);
                }
            }
        }
        result.sort(Comparator.comparing(Cluster::getId));
        return result;
    }

    private List<Team> filteredTeams(Stream s, Cluster c) {
        List<Team> result = new ArrayList<>();
        if (c != null && c.getId() != null) {
            for (Team t : allTeams()) {
                if (t.getCluster() != null && c.getId().equals(t.getCluster().getId())) {
                    result.add(t);
                }
            }
        } else if (s != null && s.getId() != null) {
            for (Team t : allTeams()) {
                if (t.getCluster() != null && t.getCluster().getStream() != null
                        && s.getId().equals(t.getCluster().getStream().getId())) {
                    result.add(t);
                }
            }
        } else {
            result.addAll(allTeams());
        }
        result.sort(Comparator.comparing(Team::getId));
        return result;
    }

    private static <T> List<T> sorted(List<T> items, Function<T, Long> idFn) {
        List<T> copy = new ArrayList<>(items);
        copy.sort(Comparator.comparing(idFn, Comparator.nullsLast(Comparator.naturalOrder())));
        return copy;
    }

    private static <T> T match(List<T> items, T target, Function<T, Long> idFn) {
        if (target == null || idFn.apply(target) == null) {
            return null;
        }
        Long targetId = idFn.apply(target);
        for (T item : items) {
            if (targetId.equals(idFn.apply(item))) {
                return item;
            }
        }
        return null;
    }
}
