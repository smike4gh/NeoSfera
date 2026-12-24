package com.example.taskmanager.views;

import com.example.taskmanager.model.AppRole;
import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Cluster;
import com.example.taskmanager.model.Division;
import com.example.taskmanager.model.Stream;
import com.example.taskmanager.model.Team;
import com.example.taskmanager.model.TeamRole;
import com.example.taskmanager.repository.AppRoleRepository;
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
import java.util.stream.Collectors;

/**
 * Six linked dictionary selectors of a user's org structure:
 * Управление → Стрим → Кластер → Команда + Роль в команде + Роль в приложении.
 */
public class OrgFields {

    private final DivisionRepository divisions;
    private final StreamRepository streams;
    private final ClusterRepository clusters;
    private final TeamRepository teams;
    private final TeamRoleRepository teamRoles;
    private final AppRoleRepository appRoles;

    private final ComboBox<Division> division = new ComboBox<>("Управление");
    private final ComboBox<Stream> stream = new ComboBox<>("Стрим");
    private final ComboBox<Cluster> cluster = new ComboBox<>("Кластер");
    private final ComboBox<Team> team = new ComboBox<>("Команда");
    private final ComboBox<TeamRole> teamRole = new ComboBox<>("Роль в команде");
    private final ComboBox<AppRole> appRole = new ComboBox<>("Роль в приложении");

    private boolean loading;

    public OrgFields(DivisionRepository divisions, StreamRepository streams,
                     ClusterRepository clusters, TeamRepository teams,
                     TeamRoleRepository teamRoles, AppRoleRepository appRoles) {
        this.divisions = divisions;
        this.streams = streams;
        this.clusters = clusters;
        this.teams = teams;
        this.teamRoles = teamRoles;
        this.appRoles = appRoles;

        for (ComboBox<?> box : Arrays.asList(division, stream, cluster, team, teamRole, appRole)) {
            box.setWidthFull();
        }
        // Управление и Кластер необязательны и могут быть пустыми.
        division.setRequiredIndicatorVisible(false);
        cluster.setRequiredIndicatorVisible(false);
        division.setClearButtonVisible(true);
        cluster.setClearButtonVisible(true);
        for (ComboBox<?> box : Arrays.asList(stream, team, teamRole, appRole)) {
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
        return Arrays.asList(division, stream, cluster, team, teamRole, appRole);
    }

    /** Prefills the selectors from a persisted user; missing links stay empty. */
    public void setUser(AppUser user) {
        loading = true;
        List<Division> allDivisions = sorted(divisions.findAll(), Division::getId);
        division.setItems(allDivisions);
        Division d = user == null ? null : match(allDivisions, user.getDivision(), Division::getId);
        division.setValue(d);

        List<Stream> streamItems = filteredStreams(d);
        stream.setItems(streamItems);
        Stream s = user == null ? null : match(streamItems, user.getStream(), Stream::getId);
        stream.setValue(s);

        List<Cluster> clusterItems = filteredClusters(s);
        cluster.setItems(clusterItems);
        Cluster c = user == null ? null : match(clusterItems, user.getCluster(), Cluster::getId);
        cluster.setValue(c);

        List<Team> teamItems = filteredTeams(c);
        team.setItems(teamItems);
        Team t = user == null ? null : match(teamItems, user.getTeam(), Team::getId);
        team.setValue(t);

        List<TeamRole> roleItems = sorted(teamRoles.findAll(), TeamRole::getId);
        teamRole.setItems(roleItems);
        teamRole.setValue(user == null ? null : match(roleItems, user.getTeamRole(), TeamRole::getId));

        List<AppRole> appRoleItems = sorted(appRoles.findAll(), AppRole::getId);
        appRole.setItems(appRoleItems);
        appRole.setValue(user == null ? null : match(appRoleItems, user.getAppRole(), AppRole::getId));
        loading = false;
    }

    /** Copies the selected dictionary values onto the user. */
    public void applyTo(AppUser user) {
        user.setDivision(division.getValue());
        user.setStream(stream.getValue());
        user.setCluster(cluster.getValue());
        user.setTeam(team.getValue());
        user.setTeamRole(teamRole.getValue());
        user.setAppRole(appRole.getValue());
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
        if (appRole.getValue() == null) {
            return "Выберите роль в приложении";
        }
        return null;
    }

    public void setReadOnly(boolean readOnly) {
        for (ComboBox<?> box : Arrays.asList(division, stream, cluster, team, teamRole, appRole)) {
            box.setReadOnly(readOnly);
        }
        division.setRequiredIndicatorVisible(false);
        cluster.setRequiredIndicatorVisible(false);
        for (ComboBox<?> box : Arrays.asList(stream, team, teamRole, appRole)) {
            box.setRequiredIndicatorVisible(!readOnly);
        }
    }

    /** The application role may be locked (e.g. when an administrator edits their own record). */
    public void setAppRoleEnabled(boolean enabled) {
        appRole.setEnabled(enabled);
    }

    public void setAppRoleDefault(String code) {
        for (AppRole r : appRole.getListDataView().getItems().collect(Collectors.toList())) {
            if (r.getCode() != null && r.getCode().equalsIgnoreCase(code)) {
                appRole.setValue(r);
                return;
            }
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
        List<Team> items = filteredTeams(cluster.getValue());
        loading = true;
        Team current = team.getValue();
        team.setItems(items);
        team.setValue(match(items, current, Team::getId));
        loading = false;
    }

    private List<Stream> filteredStreams(Division d) {
        List<Stream> result = new ArrayList<>();
        if (d == null || d.getId() == null) {
            // Управление не выбрано — доступны все стримы справочника.
            result.addAll(streams.findAll());
        } else {
            for (Stream s : streams.findAll()) {
                if (s.getDivision() == null || d.getId().equals(s.getDivision().getId())) {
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
            result.addAll(clusters.findAll());
        } else {
            for (Cluster c : clusters.findAll()) {
                if (c.getStream() == null || s.getId().equals(c.getStream().getId())) {
                    result.add(c);
                }
            }
        }
        result.sort(Comparator.comparing(Cluster::getId));
        return result;
    }

    private List<Team> filteredTeams(Cluster c) {
        List<Team> result = new ArrayList<>();
        if (c == null || c.getId() == null) {
            // Кластер не выбран — доступны все команды справочника.
            result.addAll(teams.findAll());
        } else {
            for (Team t : teams.findAll()) {
                if (t.getCluster() == null || c.getId().equals(t.getCluster().getId())) {
                    result.add(t);
                }
            }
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
