package com.example.taskmanager.views;

import com.example.taskmanager.model.AppUser;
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
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

/**
 * Filter fields for multiple task assignment:
 * Управление is always fixed from the current user's profile;
 * Стрим / Кластер / Команда / Роль в структуре support multiple selection.
 * An empty multi-select means "all values of the dictionary" within the selected parent scope.
 * Depending on the user's role in the structure (the upper-hierarchy role wins when there are several org links),
 * stream / cluster / team can be prefilled and locked.
 */
public class OrgFilterFields {

    private static final Set<String> STREAM_SCOPED_ROLES = Set.of(
            "ит-куратор стрима", "ит-лидер стрима", "лидер стрима", "куратор стрима");
    private static final Set<String> CLUSTER_SCOPED_ROLES = Set.of(
            "ит-лидер кластера", "лидер кластера");
    private static final Set<String> TEAM_SCOPED_ROLES = Set.of(
            "ит-лидер команды", "лидер команды");

    private final List<Division> allDivisions;
    private final List<Stream> allStreams;
    private final List<Cluster> allClusters;
    private final List<Team> allTeams;
    private final List<TeamRole> allTeamRoles;

    private final ComboBox<Division> division = new ComboBox<>();
    private final MultiSelectComboBox<Stream> stream = new MultiSelectComboBox<>();
    private final MultiSelectComboBox<Cluster> cluster = new MultiSelectComboBox<>();
    private final MultiSelectComboBox<Team> team = new MultiSelectComboBox<>();
    private final MultiSelectComboBox<TeamRole> teamRole = new MultiSelectComboBox<>();
    private final boolean streamLocked;
    private final boolean clusterLocked;
    private final boolean teamLocked;
    private boolean fieldsEnabled = true;
    private boolean loading;

    public OrgFilterFields(DivisionRepository divisions, StreamRepository streams,
                           ClusterRepository clusters, TeamRepository teams,
                           TeamRoleRepository teamRoles, AppUser actor) {
        allDivisions = sorted(divisions.findAll(), Division::getId);
        allStreams = sorted(streams.findAll(), Stream::getId);
        allClusters = sorted(clusters.findAll(), Cluster::getId);
        allTeams = sorted(teams.findAll(), Team::getId);
        allTeamRoles = sorted(teamRoles.findAll(), TeamRole::getId);

        List<UserOrgLink> links = actor == null || actor.getOrgLinks() == null
                ? List.of() : actor.getOrgLinks();
        // If a user has several org links, the upper-hierarchy role wins:
        // stream-level role > cluster-level role > team-level role.
        boolean streamScope = hasRoleIn(links, STREAM_SCOPED_ROLES);
        boolean clusterScope = !streamScope && hasRoleIn(links, CLUSTER_SCOPED_ROLES);
        boolean teamScope = !streamScope && !clusterScope && hasRoleIn(links, TEAM_SCOPED_ROLES);
        Set<String> scopeRoles = streamScope ? STREAM_SCOPED_ROLES
                : clusterScope ? CLUSTER_SCOPED_ROLES
                : teamScope ? TEAM_SCOPED_ROLES : Set.of();
        List<UserOrgLink> scopeLinks = teamScope || clusterScope || streamScope
                ? links.stream().filter(l -> roleIn(l, scopeRoles)).toList()
                : links;

        Division profileDivision = firstDivision(scopeLinks);
        if (profileDivision == null) {
            profileDivision = firstDivision(links);
        }

        Set<Stream> lockedStreams = new LinkedHashSet<>();
        Set<Cluster> lockedClusters = new LinkedHashSet<>();
        Set<Team> lockedTeams = new LinkedHashSet<>();
        if (streamScope || clusterScope || teamScope) {
            for (UserOrgLink link : scopeLinks) {
                if (link.getStream() != null) {
                    lockedStreams.add(link.getStream());
                }
            }
        }
        if (clusterScope || teamScope) {
            for (UserOrgLink link : scopeLinks) {
                if (link.getCluster() != null) {
                    lockedClusters.add(link.getCluster());
                }
            }
        }
        if (teamScope) {
            for (UserOrgLink link : scopeLinks) {
                if (link.getTeam() != null) {
                    lockedTeams.add(link.getTeam());
                }
            }
        }
        streamLocked = (streamScope || clusterScope || teamScope) && !lockedStreams.isEmpty();
        clusterLocked = (clusterScope || teamScope) && !lockedClusters.isEmpty();
        teamLocked = teamScope && !lockedTeams.isEmpty();

        division.setItems(profileDivision == null ? allDivisions : List.of(profileDivision));
        division.setValue(profileDivision);
        division.setItemLabelGenerator(OrgFilterFields::nameOf);
        division.setWidthFull();
        division.setPlaceholder("не указано в профиле");
        division.setEnabled(false);

        for (MultiSelectComboBox<?> box : getMultiBoxes()) {
            box.setWidthFull();
            box.setClearButtonVisible(true);
            box.setPlaceholder("все значения");
        }
        stream.setItemLabelGenerator(OrgFilterFields::nameOf);
        cluster.setItemLabelGenerator(OrgFilterFields::nameOf);
        team.setItemLabelGenerator(OrgFilterFields::nameOf);
        teamRole.setItemLabelGenerator(OrgFilterFields::nameOf);

        stream.setItems(filteredStreams());
        if (streamLocked) {
            stream.setValue(lockedStreams);
            stream.setEnabled(false);
        }
        cluster.setItems(filteredClusters());
        if (clusterLocked) {
            cluster.setValue(lockedClusters);
            cluster.setEnabled(false);
        }
        team.setItems(filteredTeams());
        if (teamLocked) {
            team.setValue(lockedTeams);
            team.setEnabled(false);
        }
        refreshTeamRoles();

        division.getElement().setAttribute("aria-label", "Управление");
        stream.getElement().setAttribute("aria-label", "Стрим");
        cluster.getElement().setAttribute("aria-label", "Кластер");
        team.getElement().setAttribute("aria-label", "Команда");
        teamRole.getElement().setAttribute("aria-label", "Роль в структуре");

        stream.addValueChangeListener(e -> {
            if (!loading && e.isFromClient()) {
                refreshClusters();
                refreshTeams();
                refreshTeamRoles();
            }
        });
        cluster.addValueChangeListener(e -> {
            if (!loading && e.isFromClient()) {
                refreshTeams();
                refreshTeamRoles();
            }
        });
        team.addValueChangeListener(e -> {
            if (!loading && e.isFromClient()) {
                refreshTeamRoles();
            }
        });
    }

    public List<Component> getFields() {
        return Arrays.asList(division, stream, cluster, team, teamRole);
    }

    /** Returns the filter fields as a photo-style card, one field per line. */
    public Div getTreeComponent() {
        Div card = new Div();
        card.addClassName("org-tree");
        card.addClassName("org-card");
        card.add(row("Управление", division));
        card.add(row("Стрим", stream));
        card.add(row("Кластер", cluster));
        card.add(row("Команда", team));
        card.add(row("Роль в структуре", teamRole));
        return card;
    }

    private static Div row(String label, Component field) {
        Div row = new Div();
        row.addClassName("org-row");
        Span l = new Span(label);
        l.addClassName("org-label");
        Div value = new Div(field);
        value.addClassName("org-value");
        value.addClassName("org-field");
        row.add(l, value);
        return row;
    }

    public Division getDivision() {
        return division.getValue();
    }

    public Set<Stream> getStreams() {
        Set<Stream> value = stream.getValue();
        return value == null ? new LinkedHashSet<>() : new LinkedHashSet<>(value);
    }

    public Set<Cluster> getClusters() {
        Set<Cluster> value = cluster.getValue();
        return value == null ? new LinkedHashSet<>() : new LinkedHashSet<>(value);
    }

    public Set<Team> getTeams() {
        Set<Team> value = team.getValue();
        return value == null ? new LinkedHashSet<>() : new LinkedHashSet<>(value);
    }

    public Set<TeamRole> getTeamRoles() {
        Set<TeamRole> value = teamRole.getValue();
        return value == null ? new LinkedHashSet<>() : new LinkedHashSet<>(value);
    }

    /** Enables/disables editable filter fields; locked profile fields always stay disabled. */
    public void setEnabled(boolean enabled) {
        fieldsEnabled = enabled;
        division.setEnabled(false);
        stream.setEnabled(enabled && !streamLocked);
        cluster.setEnabled(enabled && !clusterLocked);
        team.setEnabled(enabled && !teamLocked);
        teamRole.setEnabled(enabled && !availableTeamRoles.isEmpty());
    }

    /** True when none of the editable multi-select filters is selected (empty = all values). */
    public boolean isEmpty() {
        return getStreams().isEmpty() && getClusters().isEmpty()
                && getTeams().isEmpty() && getTeamRoles().isEmpty();
    }

    // ---- cascading / multi-selection ----

    private void refreshClusters() {
        loading = true;
        List<Cluster> items = filteredClusters();
        Set<Cluster> valid = retainValid(cluster.getValue(), items, Cluster::getId);
        cluster.setItems(items);
        cluster.setValue(valid);
        loading = false;
    }

    private void refreshTeams() {
        loading = true;
        List<Team> items = filteredTeams();
        Set<Team> valid = retainValid(team.getValue(), items, Team::getId);
        team.setItems(items);
        team.setValue(valid);
        loading = false;
    }

    private final List<TeamRole> availableTeamRoles = new ArrayList<>();

    /**
     * «Роль в структуре» shows all roles that belong to structure levels whose
     * fields are still available for filling (not locked/prefilled by the profile).
     * If all structure fields are locked, team-level roles are shown.
     */
    private void refreshTeamRoles() {
        loading = true;
        boolean allLocked = streamLocked && clusterLocked && teamLocked;
        List<TeamRole> items = new ArrayList<>();
        for (TeamRole role : allTeamRoles) {
            String level = roleLevel(role);
            boolean available;
            if (allLocked) {
                // All structure fields are fixed: fall back to team-level roles.
                available = "TEAM".equals(level);
            } else {
                available = switch (level) {
                    case "STREAM" -> !streamLocked;
                    case "CLUSTER" -> !clusterLocked;
                    case "TEAM" -> !teamLocked;
                    default -> false;
                };
            }
            if (available) {
                items.add(role);
            }
        }
        availableTeamRoles.clear();
        availableTeamRoles.addAll(items);
        Set<TeamRole> valid = retainValid(teamRole.getValue(), items, TeamRole::getId);
        teamRole.setItems(items);
        teamRole.setValue(valid);
        teamRole.setPlaceholder(items.isEmpty() ? "нет доступных значений" : "все значения");
        teamRole.setEnabled(fieldsEnabled && !items.isEmpty());
        loading = false;
    }

    private static String roleLevel(TeamRole role) {
        if (role == null || role.getName() == null) {
            return "";
        }
        String n = role.getName().trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (n.contains("стрим")) {
            return "STREAM";
        }
        if (n.contains("кластер")) {
            return "CLUSTER";
        }
        if (n.contains("команд")) {
            return "TEAM";
        }
        return "";
    }

    private List<Stream> filteredStreams() {
        Division d = division.getValue();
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

    private List<Cluster> filteredClusters() {
        Set<Stream> selectedStreams = stream.getValue();
        if (selectedStreams != null && !selectedStreams.isEmpty()) {
            Set<Long> streamIds = new HashSet<>();
            for (Stream s : selectedStreams) {
                if (s != null && s.getId() != null) {
                    streamIds.add(s.getId());
                }
            }
            List<Cluster> result = new ArrayList<>();
            for (Cluster c : allClusters) {
                if (c.getStream() != null && c.getStream().getId() != null
                        && streamIds.contains(c.getStream().getId())) {
                    result.add(c);
                }
            }
            return result;
        }
        Division d = division.getValue();
        if (d == null || d.getId() == null) {
            return new ArrayList<>(allClusters);
        }
        List<Cluster> result = new ArrayList<>();
        for (Cluster c : allClusters) {
            if (c.getStream() != null && c.getStream().getDivision() != null
                    && d.getId().equals(c.getStream().getDivision().getId())) {
                result.add(c);
            }
        }
        return result;
    }

    private List<Team> filteredTeams() {
        Set<Cluster> selectedClusters = cluster.getValue();
        if (selectedClusters != null && !selectedClusters.isEmpty()) {
            Set<Long> clusterIds = new HashSet<>();
            for (Cluster c : selectedClusters) {
                if (c != null && c.getId() != null) {
                    clusterIds.add(c.getId());
                }
            }
            List<Team> result = new ArrayList<>();
            for (Team t : allTeams) {
                if (t.getCluster() != null && t.getCluster().getId() != null
                        && clusterIds.contains(t.getCluster().getId())) {
                    result.add(t);
                }
            }
            return result;
        }
        Set<Stream> selectedStreams = stream.getValue();
        if (selectedStreams != null && !selectedStreams.isEmpty()) {
            Set<Long> streamIds = new HashSet<>();
            for (Stream s : selectedStreams) {
                if (s != null && s.getId() != null) {
                    streamIds.add(s.getId());
                }
            }
            List<Team> result = new ArrayList<>();
            for (Team t : allTeams) {
                Long streamId = teamStreamId(t);
                if (streamId != null && streamIds.contains(streamId)) {
                    result.add(t);
                }
            }
            return result;
        }
        Division d = division.getValue();
        if (d == null || d.getId() == null) {
            return new ArrayList<>(allTeams);
        }
        List<Team> result = new ArrayList<>();
        for (Team t : allTeams) {
            Stream ts = teamStream(t);
            if (ts != null && ts.getDivision() != null
                    && d.getId().equals(ts.getDivision().getId())) {
                result.add(t);
            }
        }
        return result;
    }

    private static Stream teamStream(Team t) {
        return t.getCluster() == null ? null : t.getCluster().getStream();
    }

    private static Long teamStreamId(Team t) {
        Stream s = teamStream(t);
        return s == null ? null : s.getId();
    }

    private List<MultiSelectComboBox<?>> getMultiBoxes() {
        return Arrays.asList(stream, cluster, team, teamRole);
    }

    private static <T> Set<T> retainValid(Set<T> selected, List<T> items, Function<T, Long> idFn) {
        LinkedHashSet<T> result = new LinkedHashSet<>();
        if (selected == null || selected.isEmpty()) {
            return result;
        }
        Set<Long> ids = new HashSet<>();
        for (T item : selected) {
            if (item != null && idFn.apply(item) != null) {
                ids.add(idFn.apply(item));
            }
        }
        for (T item : items) {
            if (item != null && idFn.apply(item) != null && ids.contains(idFn.apply(item))) {
                result.add(item);
            }
        }
        return result;
    }

    private static boolean hasRoleIn(List<UserOrgLink> links, Set<String> names) {
        for (UserOrgLink link : links) {
            if (roleIn(link, names)) {
                return true;
            }
        }
        return false;
    }

    private static boolean roleIn(UserOrgLink link, Set<String> names) {
        if (link == null || link.getTeamRole() == null || link.getTeamRole().getName() == null) {
            return false;
        }
        String role = link.getTeamRole().getName().trim().toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");
        return names.contains(role);
    }

    private static Division firstDivision(List<UserOrgLink> links) {
        for (UserOrgLink link : links) {
            if (link != null && link.getDivision() != null) {
                return link.getDivision();
            }
        }
        return null;
    }

    private static String nameOf(Object entity) {
        if (entity instanceof Division d) {
            return d.getName() == null ? "" : d.getName();
        }
        if (entity instanceof Stream s) {
            return s.getName() == null ? "" : s.getName();
        }
        if (entity instanceof Cluster c) {
            return c.getName() == null ? "" : c.getName();
        }
        if (entity instanceof Team t) {
            return t.getName() == null ? "" : t.getName();
        }
        if (entity instanceof TeamRole r) {
            return r.getName() == null ? "" : r.getName();
        }
        return entity == null ? "" : entity.toString();
    }

    private static <T> List<T> sorted(List<T> items, Function<T, Long> idFn) {
        List<T> copy = new ArrayList<>(items);
        copy.sort(Comparator.comparing(idFn, Comparator.nullsLast(Comparator.naturalOrder())));
        return copy;
    }
}
