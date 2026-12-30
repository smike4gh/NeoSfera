package com.example.taskmanager.views;

import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Cluster;
import com.example.taskmanager.model.Division;
import com.example.taskmanager.model.Role;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Five linked dictionary selectors of one user org link:
 * Управление → Стрим → Кластер → Команда → Роль в структуре.
 *
 * For a manager adding/editing an org link, the rules mirror multiple task assignment:
 * Управление is fixed from the actor's profile; the actor's upper-hierarchy role
 * determines which structure levels are prefilled/locked (stream → cluster → team);
 * the remaining fields are selectable; «Роль в структуре» shows only roles of the
 * levels still available for filling (team roles when every level is locked).
 * Administrators keep unrestricted access to all dictionaries.
 */
public class OrgFields {

    private static final Set<String> STREAM_SCOPED_ROLES = Set.of(
            "ит-куратор стрима", "ит-лидер стрима", "лидер стрима", "куратор стрима");
    private static final Set<String> CLUSTER_SCOPED_ROLES = Set.of(
            "ит-лидер кластера", "лидер кластера");
    private static final Set<String> TEAM_SCOPED_ROLES = Set.of(
            "ит-лидер команды", "лидер команды");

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
    private final List<TeamRole> allRoles;

    private final boolean scoped;
    private final boolean streamScopeLevel;
    private final boolean clusterScopeLevel;
    private final boolean teamScopeLevel;
    private final List<Stream> lockedStreams = new ArrayList<>();
    private final List<Cluster> lockedClusters = new ArrayList<>();
    private final List<Team> lockedTeams = new ArrayList<>();
    private final List<TeamRole> availableRoles = new ArrayList<>();
    private Division profileDivision;

    private boolean loading;
    private boolean readOnly;

    public OrgFields(DivisionRepository divisions, StreamRepository streams,
                     ClusterRepository clusters, TeamRepository teams,
                     TeamRoleRepository teamRoles) {
        this(divisions, streams, clusters, teams, teamRoles, null, null, null, null, null);
    }

    /** Overload with allowed dictionary subsets (null = no restriction, empty = none allowed). */
    public OrgFields(DivisionRepository divisions, StreamRepository streams,
                     ClusterRepository clusters, TeamRepository teams,
                     TeamRoleRepository teamRoles, List<Division> allowedDivisions,
                     List<Stream> allowedStreams, List<Cluster> allowedClusters,
                     List<Team> allowedTeams) {
        this(divisions, streams, clusters, teams, teamRoles,
                allowedDivisions, allowedStreams, allowedClusters, allowedTeams, null);
    }

    /** Actor-aware constructor: applies the same scope rules as multiple assignment. */
    public OrgFields(DivisionRepository divisions, StreamRepository streams,
                     ClusterRepository clusters, TeamRepository teams,
                     TeamRoleRepository teamRoles, AppUser actor) {
        this(divisions, streams, clusters, teams, teamRoles, null, null, null, null, actor);
    }

    private OrgFields(DivisionRepository divisions, StreamRepository streams,
                      ClusterRepository clusters, TeamRepository teams,
                      TeamRoleRepository teamRoles, List<Division> allowedDivisions,
                      List<Stream> allowedStreams, List<Cluster> allowedClusters,
                      List<Team> allowedTeams, AppUser actor) {
        this.divisions = divisions;
        this.streams = streams;
        this.clusters = clusters;
        this.teams = teams;
        this.teamRoles = teamRoles;
        this.allowedDivisions = allowedDivisions;
        this.allowedStreams = allowedStreams;
        this.allowedClusters = allowedClusters;
        this.allowedTeams = allowedTeams;
        this.allRoles = sorted(teamRoles.findAll(), TeamRole::getId);

        List<UserOrgLink> links = actor == null || actor.getOrgLinks() == null
                ? List.of() : actor.getOrgLinks();
        boolean actorScopable = actor != null && actor.getRole() != Role.ADMIN && !links.isEmpty();
        boolean streamLevel = actorScopable && hasRoleIn(links, STREAM_SCOPED_ROLES);
        boolean clusterLevel = actorScopable && !streamLevel && hasRoleIn(links, CLUSTER_SCOPED_ROLES);
        boolean teamLevel = actorScopable && !streamLevel && !clusterLevel && hasRoleIn(links, TEAM_SCOPED_ROLES);
        this.streamScopeLevel = streamLevel;
        this.clusterScopeLevel = clusterLevel;
        this.teamScopeLevel = teamLevel;
        this.scoped = streamLevel || clusterLevel || teamLevel;

        if (scoped) {
            Set<String> scopeRoles = streamLevel ? STREAM_SCOPED_ROLES
                    : clusterLevel ? CLUSTER_SCOPED_ROLES : TEAM_SCOPED_ROLES;
            List<UserOrgLink> scopeLinks = new ArrayList<>();
            for (UserOrgLink l : links) {
                if (roleIn(l, scopeRoles)) {
                    scopeLinks.add(l);
                }
            }
            addUnique(lockedStreams, scopeLinks, UserOrgLink::getStream, Stream::getId);
            if (clusterLevel || teamLevel) {
                addUnique(lockedClusters, scopeLinks, UserOrgLink::getCluster, Cluster::getId);
            }
            if (teamLevel) {
                addUnique(lockedTeams, scopeLinks, UserOrgLink::getTeam, Team::getId);
            }
            profileDivision = firstDivision(scopeLinks);
            if (profileDivision == null) {
                profileDivision = firstDivision(links);
            }
            for (TeamRole role : allRoles) {
                String level = roleLevel(role);
                boolean available = streamLevel
                        ? ("CLUSTER".equals(level) || "TEAM".equals(level))
                        : ("TEAM".equals(level));
                if (available) {
                    availableRoles.add(role);
                }
            }
        } else {
            availableRoles.addAll(allRoles);
        }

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
        stream.setItemLabelGenerator(OrgFields::nameOf);
        cluster.setItemLabelGenerator(OrgFields::nameOf);
        team.setItemLabelGenerator(OrgFields::nameOf);
        teamRole.setItemLabelGenerator(OrgFields::nameOf);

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
        setLink(null);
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

    /** Prefills the selectors from a link (or from the actor's profile scope for a new one). */
    public void setLink(UserOrgLink link) {
        loading = true;

        List<Division> divItems;
        if (scoped && profileDivision != null) {
            divItems = List.of(profileDivision);
            division.setItems(divItems);
            division.setValue(profileDivision);
        } else {
            divItems = allDivisions();
            division.setItems(divItems);
            division.setValue(link == null ? null : match(divItems, link.getDivision(), Division::getId));
        }

        List<Stream> streamItems = streamOptions(division.getValue());
        stream.setItems(streamItems);
        Stream s = link != null ? match(streamItems, link.getStream(), Stream::getId)
                : autoSingle(streamItems, streamRestricted());
        stream.setValue(s);

        List<Cluster> clusterItems = clusterOptions(s);
        cluster.setItems(clusterItems);
        Cluster c = link != null ? match(clusterItems, link.getCluster(), Cluster::getId)
                : autoSingle(clusterItems, clusterRestricted());
        cluster.setValue(c);

        List<Team> teamItems = teamOptions(s, c);
        team.setItems(teamItems);
        Team t = link != null ? match(teamItems, link.getTeam(), Team::getId)
                : autoSingle(teamItems, teamRestricted());
        team.setValue(t);

        List<TeamRole> roleItems = new ArrayList<>(availableRoles);
        if (link != null && link.getTeamRole() != null) {
            TeamRole current = match(allRoles, link.getTeamRole(), TeamRole::getId);
            if (current != null && roleItems.stream().noneMatch(r -> idsEqual(r.getId(), current.getId()))) {
                roleItems.add(current);
                roleItems.sort(Comparator.comparing(TeamRole::getId, Comparator.nullsLast(Comparator.naturalOrder())));
            }
        }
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

    private boolean streamRestricted() {
        return scoped && !lockedStreams.isEmpty();
    }

    private boolean clusterRestricted() {
        return scoped && (clusterScopeLevel || teamScopeLevel) && !lockedClusters.isEmpty();
    }

    private boolean teamRestricted() {
        return scoped && teamScopeLevel && !lockedTeams.isEmpty();
    }

    private boolean singleValueLocked(List<?> values) {
        return values.size() == 1;
    }

    /** Enables the next field of the chain; prefilled single-value scope fields stay locked. */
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
        division.setEnabled(!(scoped && profileDivision != null));
        stream.setEnabled(hasDivision && !(streamRestricted() && singleValueLocked(lockedStreams)));
        cluster.setEnabled(hasStream && !(clusterRestricted() && singleValueLocked(lockedClusters)));
        team.setEnabled(hasCluster && !(teamRestricted() && singleValueLocked(lockedTeams)));
        teamRole.setEnabled(hasTeam);
    }

    // ---- cascading filters ----

    private void refreshStreams() {
        loading = true;
        List<Stream> items = streamOptions(division.getValue());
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
        List<Cluster> items = clusterOptions(stream.getValue());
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
        List<Team> items = teamOptions(stream.getValue(), cluster.getValue());
        team.setItems(items);
        team.setValue(null);
        teamRole.setValue(null);
        loading = false;
        updateEnabledState();
    }

    private List<Stream> streamOptions(Division d) {
        List<Stream> base;
        if (streamRestricted()) {
            base = sorted(lockedStreams, Stream::getId);
        } else {
            base = dictionariesStreams();
        }
        List<Stream> result = new ArrayList<>();
        if (d == null || d.getId() == null) {
            result.addAll(base);
        } else {
            for (Stream s : base) {
                if (s.getDivision() != null && d.getId().equals(s.getDivision().getId())) {
                    result.add(s);
                }
            }
        }
        result.sort(Comparator.comparing(Stream::getId, Comparator.nullsLast(Comparator.naturalOrder())));
        return result;
    }

    private List<Cluster> clusterOptions(Stream s) {
        List<Cluster> base;
        if (clusterRestricted()) {
            base = sorted(lockedClusters, Cluster::getId);
        } else {
            base = dictionariesClusters();
        }
        List<Cluster> result = new ArrayList<>();
        if (s == null || s.getId() == null) {
            result.addAll(base);
        } else {
            for (Cluster c : base) {
                if (c.getStream() != null && s.getId().equals(c.getStream().getId())) {
                    result.add(c);
                }
            }
        }
        result.sort(Comparator.comparing(Cluster::getId, Comparator.nullsLast(Comparator.naturalOrder())));
        return result;
    }

    private List<Team> teamOptions(Stream s, Cluster c) {
        List<Team> base;
        if (teamRestricted()) {
            base = sorted(lockedTeams, Team::getId);
        } else {
            base = dictionariesTeams();
        }
        List<Team> result = new ArrayList<>();
        if (c != null && c.getId() != null) {
            for (Team t : base) {
                if (t.getCluster() != null && c.getId().equals(t.getCluster().getId())) {
                    result.add(t);
                }
            }
        } else if (s != null && s.getId() != null) {
            for (Team t : base) {
                if (t.getCluster() != null && t.getCluster().getStream() != null
                        && s.getId().equals(t.getCluster().getStream().getId())) {
                    result.add(t);
                }
            }
        } else {
            result.addAll(base);
        }
        result.sort(Comparator.comparing(Team::getId, Comparator.nullsLast(Comparator.naturalOrder())));
        return result;
    }

    private static <T> T autoSingle(List<T> items, boolean restricted) {
        return restricted && items.size() == 1 ? items.get(0) : null;
    }

    private List<Division> allDivisions() {
        if (allowedDivisions != null) {
            return sorted(allowedDivisions, Division::getId);
        }
        return sorted(divisions.findAll(), Division::getId);
    }

    private List<Stream> dictionariesStreams() {
        if (scoped) {
            return sorted(streams.findAll(), Stream::getId);
        }
        return allStreams();
    }

    private List<Cluster> dictionariesClusters() {
        if (scoped) {
            return sorted(clusters.findAll(), Cluster::getId);
        }
        return allClusters();
    }

    private List<Team> dictionariesTeams() {
        if (scoped) {
            return sorted(teams.findAll(), Team::getId);
        }
        return allTeams();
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

    private static boolean idsEqual(Long a, Long b) {
        return a != null && a.equals(b);
    }

    private static <T, V> void addUnique(List<T> target, List<UserOrgLink> links,
                                         Function<UserOrgLink, T> extractor, Function<T, Long> idFn) {
        Map<Long, T> map = new LinkedHashMap<>();
        for (UserOrgLink link : links) {
            T value = extractor.apply(link);
            if (value != null && idFn.apply(value) != null) {
                map.putIfAbsent(idFn.apply(value), value);
            }
        }
        target.addAll(map.values());
    }

    private static Division firstDivision(List<UserOrgLink> links) {
        if (links != null) {
            for (UserOrgLink l : links) {
                if (l != null && l.getDivision() != null) {
                    return l.getDivision();
                }
            }
        }
        return null;
    }

    private static boolean hasRoleIn(List<UserOrgLink> links, Set<String> roles) {
        if (links != null) {
            for (UserOrgLink link : links) {
                if (roleIn(link, roles)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean roleIn(UserOrgLink link, Set<String> roles) {
        if (link == null || link.getTeamRole() == null || link.getTeamRole().getName() == null) {
            return false;
        }
        String role = link.getTeamRole().getName().trim().toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");
        return roles.contains(role);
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

    private static String nameOf(Object o) {
        if (o instanceof Division d) {
            return d.getName();
        }
        if (o instanceof Stream s) {
            return s.getName();
        }
        if (o instanceof Cluster c) {
            return c.getName();
        }
        if (o instanceof Team t) {
            return t.getName();
        }
        if (o instanceof TeamRole r) {
            return r.getName();
        }
        return String.valueOf(o);
    }
}
