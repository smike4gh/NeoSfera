package com.example.taskmanager.service;

import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Cluster;
import com.example.taskmanager.model.Division;
import com.example.taskmanager.model.Role;
import com.example.taskmanager.model.Stream;
import com.example.taskmanager.model.Team;
import com.example.taskmanager.model.UserOrgLink;
import com.example.taskmanager.repository.AppUserRepository;
import com.example.taskmanager.repository.UserOrgLinkRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Scoped user management for the MANAGER application role:
 * a manager sees and edits only users whose org link matches one of the manager's
 * links by Управление / Стрим / Кластер / Команда (non-empty manager fields are compared).
 */
@Service
public class UserScopeService {

    private final AppUserRepository users;
    private final UserOrgLinkRepository links;

    public UserScopeService(AppUserRepository users, UserOrgLinkRepository links) {
        this.users = users;
        this.links = links;
    }

    public List<AppUser> visibleUsers(AppUser actor) {
        List<AppUser> result = new ArrayList<>();
        if (actor == null) {
            return result;
        }
        List<AppUser> all = users.findAll();
        if (actor.getRole() == Role.ADMIN) {
            return all;
        }
        if (actor.getRole() != Role.MANAGER) {
            return result;
        }
        for (AppUser u : all) {
            if (u.getRole() == Role.ADMIN) {
                continue;
            }
            if (sameUser(actor, u) || hasScopeLink(u, actor)) {
                result.add(u);
            }
        }
        result.sort(Comparator.comparing(AppUser::displayName, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    public boolean canCreateUser(AppUser actor) {
        return actor != null && (actor.getRole() == Role.ADMIN || actor.getRole() == Role.MANAGER);
    }

    /**
     * ADMIN manages everyone (including self); MANAGER manages only EXECUTOR users
     * with at least one org link inside the manager's scope.
     */
    public boolean canManageUser(AppUser actor, AppUser target) {
        if (actor == null || target == null) {
            return false;
        }
        if (actor.getRole() == Role.ADMIN) {
            return true;
        }
        if (actor.getRole() != Role.MANAGER) {
            return false;
        }
        if (target.getRole() != Role.EXECUTOR || sameUser(actor, target)) {
            return false;
        }
        return hasScopeLink(target, actor);
    }

    /** True when the link belongs to at least one of the manager's assigned org links. */
    public boolean linkWithinScope(AppUser actor, UserOrgLink candidate) {
        if (actor == null || candidate == null) {
            return false;
        }
        if (actor.getRole() == Role.ADMIN) {
            return true;
        }
        if (actor.getRole() != Role.MANAGER) {
            return false;
        }
        return candidateMatchesScope(candidate, actor);
    }

    // ---- allowed dictionary values for a manager's link editors ----
    // null means "no restriction" (administrator), empty list means "nothing allowed".

    public List<Division> allowedDivisions(AppUser actor) {
        if (actor == null || actor.getRole() == Role.ADMIN) {
            return null;
        }
        if (actor.getRole() != Role.MANAGER) {
            return new ArrayList<>();
        }
        Map<Long, Division> map = new LinkedHashMap<>();
        for (UserOrgLink scope : managerLinks(actor)) {
            if (scope.getDivision() == null) {
                return null;
            }
            map.put(scope.getDivision().getId(), scope.getDivision());
        }
        return sortById(new ArrayList<>(map.values()), Division::getId);
    }

    public List<Stream> allowedStreams(AppUser actor) {
        if (actor == null || actor.getRole() == Role.ADMIN) {
            return null;
        }
        if (actor.getRole() != Role.MANAGER) {
            return new ArrayList<>();
        }
        Map<Long, Stream> map = new LinkedHashMap<>();
        for (UserOrgLink scope : managerLinks(actor)) {
            if (scope.getStream() != null) {
                map.put(scope.getStream().getId(), scope.getStream());
            }
        }
        return sortById(new ArrayList<>(map.values()), Stream::getId);
    }

    public List<Cluster> allowedClusters(AppUser actor) {
        if (actor == null || actor.getRole() == Role.ADMIN) {
            return null;
        }
        if (actor.getRole() != Role.MANAGER) {
            return new ArrayList<>();
        }
        Map<Long, Cluster> map = new LinkedHashMap<>();
        for (UserOrgLink scope : managerLinks(actor)) {
            if (scope.getCluster() == null) {
                return null;
            }
            map.put(scope.getCluster().getId(), scope.getCluster());
        }
        return sortById(new ArrayList<>(map.values()), Cluster::getId);
    }

    public List<Team> allowedTeams(AppUser actor) {
        if (actor == null || actor.getRole() == Role.ADMIN) {
            return null;
        }
        if (actor.getRole() != Role.MANAGER) {
            return new ArrayList<>();
        }
        Map<Long, Team> map = new LinkedHashMap<>();
        for (UserOrgLink scope : managerLinks(actor)) {
            if (scope.getTeam() != null) {
                map.put(scope.getTeam().getId(), scope.getTeam());
            }
        }
        return sortById(new ArrayList<>(map.values()), Team::getId);
    }

    // ---- internal ----

    private List<UserOrgLink> managerLinks(AppUser manager) {
        if (manager == null || manager.getId() == null) {
            return new ArrayList<>();
        }
        return links.findByUserIdOrderByIdAsc(manager.getId());
    }

    private static final Set<String> STREAM_SCOPED_ROLES = Set.of(
            "ит-куратор стрима", "ит-лидер стрима", "лидер стрима", "куратор стрима");
    private static final Set<String> CLUSTER_SCOPED_ROLES = Set.of(
            "ит-лидер кластера", "лидер кластера");
    private static final Set<String> TEAM_SCOPED_ROLES = Set.of(
            "ит-лидер команды", "лидер команды");

    private enum ScopeLevel { NONE, STREAM, CLUSTER, TEAM }

    private static ScopeLevel scopeLevel(AppUser manager) {
        List<UserOrgLink> links = manager == null || manager.getOrgLinks() == null
                ? List.of() : manager.getOrgLinks();
        if (hasRoleIn(links, STREAM_SCOPED_ROLES)) {
            return ScopeLevel.STREAM;
        }
        if (hasRoleIn(links, CLUSTER_SCOPED_ROLES)) {
            return ScopeLevel.CLUSTER;
        }
        if (hasRoleIn(links, TEAM_SCOPED_ROLES)) {
            return ScopeLevel.TEAM;
        }
        return ScopeLevel.NONE;
    }

    private List<UserOrgLink> scopedLinks(AppUser manager, ScopeLevel level) {
        List<UserOrgLink> all = managerLinks(manager);
        if (level == ScopeLevel.NONE) {
            return all;
        }
        Set<String> roles = level == ScopeLevel.STREAM ? STREAM_SCOPED_ROLES
                : level == ScopeLevel.CLUSTER ? CLUSTER_SCOPED_ROLES : TEAM_SCOPED_ROLES;
        List<UserOrgLink> result = new ArrayList<>();
        for (UserOrgLink l : all) {
            if (roleIn(l, roles)) {
                result.add(l);
            }
        }
        return result.isEmpty() ? all : result;
    }

    private boolean hasScopeLink(AppUser target, AppUser manager) {
        ScopeLevel level = scopeLevel(manager);
        List<UserOrgLink> scope = scopedLinks(manager, level);
        if (target == null || target.getOrgLinks() == null) {
            return false;
        }
        for (UserOrgLink candidate : target.getOrgLinks()) {
            for (UserOrgLink s : scope) {
                if (matchesScope(candidate, s, level)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean candidateMatchesScope(UserOrgLink candidate, AppUser manager) {
        ScopeLevel level = scopeLevel(manager);
        for (UserOrgLink s : scopedLinks(manager, level)) {
            if (matchesScope(candidate, s, level)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Role-based manager scope: stream-level role covers the whole stream,
     * cluster-level role covers the cluster, team-level role covers the team.
     * Without a leadership structural role, all non-null fields must match.
     */
    private static boolean matchesScope(UserOrgLink candidate, UserOrgLink scope, ScopeLevel level) {
        if (scope.getDivision() != null && (candidate.getDivision() == null
                || !sameId(scope.getDivision().getId(), candidate.getDivision().getId()))) {
            return false;
        }
        if (scope.getStream() != null && (candidate.getStream() == null
                || !sameId(scope.getStream().getId(), candidate.getStream().getId()))) {
            return false;
        }
        if ((level == ScopeLevel.CLUSTER || level == ScopeLevel.TEAM)
                && scope.getCluster() != null && (candidate.getCluster() == null
                || !sameId(scope.getCluster().getId(), candidate.getCluster().getId()))) {
            return false;
        }
        if (level == ScopeLevel.TEAM && scope.getTeam() != null && (candidate.getTeam() == null
                || !sameId(scope.getTeam().getId(), candidate.getTeam().getId()))) {
            return false;
        }
        return true;
    }

    /** Candidate link matches a scope link when every non-null field of the scope link is equal. */
    private static boolean matchesScope(UserOrgLink candidate, UserOrgLink scope) {
        if (scope.getDivision() != null && (candidate.getDivision() == null
                || !sameId(scope.getDivision().getId(), candidate.getDivision().getId()))) {
            return false;
        }
        if (scope.getStream() != null && (candidate.getStream() == null
                || !sameId(scope.getStream().getId(), candidate.getStream().getId()))) {
            return false;
        }
        if (scope.getCluster() != null && (candidate.getCluster() == null
                || !sameId(scope.getCluster().getId(), candidate.getCluster().getId()))) {
            return false;
        }
        if (scope.getTeam() != null && (candidate.getTeam() == null
                || !sameId(scope.getTeam().getId(), candidate.getTeam().getId()))) {
            return false;
        }
        return true;
    }

    private static boolean sameId(Long a, Long b) {
        return a != null && a.equals(b);
    }

    private static boolean sameUser(AppUser a, AppUser b) {
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }

    private static <T> List<T> sortById(List<T> items, java.util.function.Function<T, Long> idFn) {
        items.sort(Comparator.comparing(idFn, Comparator.nullsLast(Comparator.naturalOrder())));
        return items;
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
}
