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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Five linked dictionary selectors of one user org link:
 * Управление → Стрим → Кластер → Команда + Роль в команде.
 */
public class OrgFields {

    private final DivisionRepository divisions;
    private final StreamRepository streams;
    private final ClusterRepository clusters;
    private final TeamRepository teams;
    private final TeamRoleRepository teamRoles;

    private final ComboBox<Division> division = new ComboBox<>("Управление");
    private final ComboBox<Stream> stream = new ComboBox<>("Стрим");
    private final ComboBox<Cluster> cluster = new ComboBox<>("Кластер");
    private final ComboBox<Team> team = new ComboBox<>("Команда");
    private final ComboBox<TeamRole> teamRole = new ComboBox<>("Роль в команде");
    private final List<Division> allowedDivisions;
    private final List<Stream> allowedStreams;
    private final List<Cluster> allowedClusters;
    private final List<Team> allowedTeams;

    private boolean loading;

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
        }
        // Управление и Кластер необязательны и могут быть пустыми.
        division.setRequiredIndicatorVisible(false);
        cluster.setRequiredIndicatorVisible(false);
        division.setClearButtonVisible(true);
        cluster.setClearButtonVisible(true);
        for (ComboBox<?> box : Arrays.asList(stream, team, teamRole)) {
            box.setRequiredIndicatorVisible(true);
        }

        division.addValueChangeListener(e -> {
            if (!loading) {
                refreshStreams();
            }
        });
        stream.addValueChangeListener(e -> {
            if (!loading) {
                refreshClusters();
            }
        });
        cluster.addValueChangeListener(e -> {
            if (!loading) {
                refreshTeams();
            }
        });
    }

    public List<Component> getFields() {
        return Arrays.asList(division, stream, cluster, team, teamRole);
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
        if (stream.getValue() == null) {
            return "Выберите стрим";
        }
        if (team.getValue() == null) {
            return "Выберите команду";
        }
        if (teamRole.getValue() == null) {
            return "Выберите роль в команде";
        }
        return null;
    }

    public void setReadOnly(boolean readOnly) {
        for (ComboBox<?> box : Arrays.asList(division, stream, cluster, team, teamRole)) {
            box.setReadOnly(readOnly);
        }
        division.setRequiredIndicatorVisible(false);
        cluster.setRequiredIndicatorVisible(false);
        for (ComboBox<?> box : Arrays.asList(stream, team, teamRole)) {
            box.setRequiredIndicatorVisible(!readOnly);
        }
    }

    // ---- cascading filters ----

    private void refreshStreams() {
        List<Stream> items = filteredStreams(division.getValue());
        loading = true;
        Stream current = stream.getValue();
        stream.setItems(items);
        stream.setValue(match(items, current, Stream::getId));
        loading = false;
        refreshClusters();
    }

    private void refreshClusters() {
        List<Cluster> items = filteredClusters(stream.getValue());
        loading = true;
        Cluster current = cluster.getValue();
        Cluster matched = match(items, current, Cluster::getId);
        cluster.setItems(items);
        cluster.setValue(matched);
        if (current != null && matched == null) {
            team.clear();
        }
        loading = false;
        refreshTeams();
    }

    private void refreshTeams() {
        List<Team> items = filteredTeams(stream.getValue(), cluster.getValue());
        loading = true;
        Team current = team.getValue();
        team.setItems(items);
        team.setValue(match(items, current, Team::getId));
        loading = false;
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

    /**
     * Teams of the selected cluster, or — when the stream has no cluster (e.g. КИБ, СМБ) —
     * teams attached directly to the selected stream. Without stream/cluster filters all teams.
     */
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
                boolean matchesStream = t.getStream() != null && s.getId().equals(t.getStream().getId());
                if (!matchesStream && t.getStream() == null && t.getCluster() != null
                        && t.getCluster().getStream() != null) {
                    matchesStream = s.getId().equals(t.getCluster().getStream().getId());
                }
                if (matchesStream) {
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
