package com.example.taskmanager.views;

import com.example.taskmanager.model.Cluster;
import com.example.taskmanager.model.Division;
import com.example.taskmanager.model.Stream;
import com.example.taskmanager.model.Team;
import com.example.taskmanager.model.TeamRole;
import com.example.taskmanager.repository.ClusterRepository;
import com.example.taskmanager.repository.DivisionRepository;
import com.example.taskmanager.repository.StreamRepository;
import com.example.taskmanager.repository.TeamRepository;
import com.example.taskmanager.repository.TeamRoleRepository;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Optional filter fields for multiple task assignment:
 * Управление → Стрим → Кластер → Команда (cascading) + Роль в команде.
 * All fields are optional and empty by default; a selected parent narrows child lists.
 */
public class OrgFilterFields {

    private final List<Division> allDivisions;
    private final List<Stream> allStreams;
    private final List<Cluster> allClusters;
    private final List<Team> allTeams;
    private final List<TeamRole> allTeamRoles;

    private final ComboBox<Division> division = new ComboBox<>("Управление");
    private final ComboBox<Stream> stream = new ComboBox<>("Стрим");
    private final ComboBox<Cluster> cluster = new ComboBox<>("Кластер");
    private final ComboBox<Team> team = new ComboBox<>("Команда");
    private final ComboBox<TeamRole> teamRole = new ComboBox<>("Роль в команде");
    private boolean loading;

    public OrgFilterFields(DivisionRepository divisions, StreamRepository streams,
                           ClusterRepository clusters, TeamRepository teams,
                           TeamRoleRepository teamRoles) {
        allDivisions = sorted(divisions.findAll(), Division::getId);
        allStreams = sorted(streams.findAll(), Stream::getId);
        allClusters = sorted(clusters.findAll(), Cluster::getId);
        allTeams = sorted(teams.findAll(), Team::getId);
        allTeamRoles = sorted(teamRoles.findAll(), TeamRole::getId);

        division.setItems(allDivisions);
        stream.setItems(allStreams);
        cluster.setItems(allClusters);
        team.setItems(allTeams);
        teamRole.setItems(allTeamRoles);
        for (ComboBox<?> box : getCombos()) {
            box.setWidthFull();
            box.setClearButtonVisible(true);
            box.setPlaceholder("не выбран");
        }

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
    }

    public List<Component> getFields() {
        return Arrays.asList(division, stream, cluster, team, teamRole);
    }

    /** Returns the filter fields arranged as a vertical tree: Управление → Стрим → Кластер → Команда → Роль. */
    public Div getTreeComponent() {
        Div roleNode = treeNode(teamRole, null);
        Div teamNode = treeNode(team, roleNode);
        Div clusterNode = treeNode(cluster, teamNode);
        Div streamNode = treeNode(stream, clusterNode);
        Div divisionNode = treeNode(division, streamNode);
        divisionNode.addClassName("org-tree-root");
        Div tree = new Div(divisionNode);
        tree.addClassName("org-tree");
        tree.setWidthFull();
        return tree;
    }

    private static Div treeNode(Component field, Div child) {
        Div node = new Div(field);
        node.addClassName("org-tree-node");
        if (child != null) {
            Div children = new Div(child);
            children.addClassName("org-tree-children");
            node.add(children);
        }
        return node;
    }

    public Division getDivision() {
        return division.getValue();
    }

    public Stream getStream() {
        return stream.getValue();
    }

    public Cluster getCluster() {
        return cluster.getValue();
    }

    public Team getTeam() {
        return team.getValue();
    }

    public TeamRole getTeamRole() {
        return teamRole.getValue();
    }

    /** Enables/disables all five filter fields (e.g. when an assignee is selected). */
    public void setEnabled(boolean enabled) {
        for (ComboBox<?> box : getCombos()) {
            box.setEnabled(enabled);
        }
    }

    /** True when none of the filter fields is selected. */
    public boolean isEmpty() {
        return division.getValue() == null && stream.getValue() == null
                && cluster.getValue() == null && team.getValue() == null
                && teamRole.getValue() == null;
    }

    // ---- hierarchical cascading ----

    private void refreshStreams() {
        List<Stream> items = filteredStreams(division.getValue());
        loading = true;
        Stream prev = stream.getValue();
        stream.setItems(items);
        stream.setValue(match(items, prev, Stream::getId));
        loading = false;
        refreshClusters();
    }

    private void refreshClusters() {
        List<Cluster> items = filteredClusters(division.getValue(), stream.getValue());
        loading = true;
        Cluster prev = cluster.getValue();
        Cluster matched = match(items, prev, Cluster::getId);
        cluster.setItems(items);
        cluster.setValue(matched);
        loading = false;
        refreshTeams();
    }

    private void refreshTeams() {
        List<Team> items = filteredTeams(division.getValue(), stream.getValue(), cluster.getValue());
        loading = true;
        Team prev = team.getValue();
        team.setItems(items);
        team.setValue(match(items, prev, Team::getId));
        loading = false;
    }

    private List<Stream> filteredStreams(Division d) {
        if (d == null || d.getId() == null) {
            return new ArrayList<>(allStreams);
        }
        List<Stream> result = new ArrayList<>();
        for (Stream s : allStreams) {
            if (s.getDivision() != null && d.getId().equals(s.getDivision().getId())) {
                result.add(s);
            }
        }
        return result;
    }

    private List<Cluster> filteredClusters(Division d, Stream s) {
        List<Cluster> result = new ArrayList<>();
        if (s != null && s.getId() != null) {
            for (Cluster c : allClusters) {
                if (c.getStream() != null && s.getId().equals(c.getStream().getId())) {
                    result.add(c);
                }
            }
            return result;
        }
        if (d == null || d.getId() == null) {
            return new ArrayList<>(allClusters);
        }
        for (Cluster c : allClusters) {
            if (c.getStream() != null && c.getStream().getDivision() != null
                    && d.getId().equals(c.getStream().getDivision().getId())) {
                result.add(c);
            }
        }
        return result;
    }

    private List<Team> filteredTeams(Division d, Stream s, Cluster c) {
        List<Team> result = new ArrayList<>();
        if (c != null && c.getId() != null) {
            for (Team t : allTeams) {
                if (t.getCluster() != null && c.getId().equals(t.getCluster().getId())) {
                    result.add(t);
                }
            }
            return result;
        }
        if (s != null && s.getId() != null) {
            for (Team t : allTeams) {
                if (teamStreamId(t) != null && s.getId().equals(teamStreamId(t))) {
                    result.add(t);
                }
            }
            return result;
        }
        if (d != null && d.getId() != null) {
            for (Team t : allTeams) {
                Stream ts = teamStream(t);
                if (ts != null && ts.getDivision() != null
                        && d.getId().equals(ts.getDivision().getId())) {
                    result.add(t);
                }
            }
            return result;
        }
        return new ArrayList<>(allTeams);
    }

    private static Stream teamStream(Team t) {
        return t.getCluster() == null ? null : t.getCluster().getStream();
    }

    private static Long teamStreamId(Team t) {
        Stream s = teamStream(t);
        return s == null ? null : s.getId();
    }

    private List<ComboBox<?>> getCombos() {
        return Arrays.asList(division, stream, cluster, team, teamRole);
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
