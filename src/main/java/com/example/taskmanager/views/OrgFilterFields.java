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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Optional filter fields for multiple task assignment:
 * Управление, Стрим, Кластер, Команда, Роль в команде — all independent and empty by default.
 */
public class OrgFilterFields {

    private final ComboBox<Division> division = new ComboBox<>("Управление");
    private final ComboBox<Stream> stream = new ComboBox<>("Стрим");
    private final ComboBox<Cluster> cluster = new ComboBox<>("Кластер");
    private final ComboBox<Team> team = new ComboBox<>("Команда");
    private final ComboBox<TeamRole> teamRole = new ComboBox<>("Роль в команде");

    public OrgFilterFields(DivisionRepository divisions, StreamRepository streams,
                           ClusterRepository clusters, TeamRepository teams,
                           TeamRoleRepository teamRoles) {
        division.setItems(sorted(divisions.findAll(), Division::getId));
        stream.setItems(sorted(streams.findAll(), Stream::getId));
        cluster.setItems(sorted(clusters.findAll(), Cluster::getId));
        team.setItems(sorted(teams.findAll(), Team::getId));
        teamRole.setItems(sorted(teamRoles.findAll(), TeamRole::getId));
        for (ComboBox<?> box : getCombos()) {
            box.setWidthFull();
            box.setClearButtonVisible(true);
            box.setPlaceholder("не выбран");
        }
    }

    public List<Component> getFields() {
        return Arrays.asList(division, stream, cluster, team, teamRole);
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

    private List<ComboBox<?>> getCombos() {
        return Arrays.asList(division, stream, cluster, team, teamRole);
    }

    private static <T> List<T> sorted(List<T> items, Function<T, Long> idFn) {
        List<T> copy = new ArrayList<>(items);
        copy.sort(Comparator.comparing(idFn, Comparator.nullsLast(Comparator.naturalOrder())));
        return copy;
    }
}
