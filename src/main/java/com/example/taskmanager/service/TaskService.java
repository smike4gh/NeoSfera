package com.example.taskmanager.service;

import com.example.taskmanager.model.AppUser;
import com.example.taskmanager.model.Cluster;
import com.example.taskmanager.model.Division;
import com.example.taskmanager.model.Role;
import com.example.taskmanager.model.Stream;
import com.example.taskmanager.model.Task;
import com.example.taskmanager.model.TaskComment;
import com.example.taskmanager.model.TaskStatus;
import com.example.taskmanager.model.Team;
import com.example.taskmanager.model.TeamRole;
import com.example.taskmanager.model.UserOrgLink;
import com.example.taskmanager.repository.AppUserRepository;
import com.example.taskmanager.repository.StreamRepository;
import com.example.taskmanager.repository.TaskCommentRepository;
import com.example.taskmanager.repository.TaskRepository;
import com.example.taskmanager.repository.UserOrgLinkRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TaskService {

    private final TaskRepository repository;
    private final AppUserRepository users;
    private final TaskCommentRepository comments;
    private final StreamRepository streamRepository;
    private final UserOrgLinkRepository orgLinkRepository;
    private final NotificationEventService notificationEvents;

    public TaskService(TaskRepository repository, AppUserRepository users,
                       TaskCommentRepository comments, StreamRepository streamRepository,
                       UserOrgLinkRepository orgLinkRepository,
                       NotificationEventService notificationEvents) {
        this.repository = repository;
        this.users = users;
        this.comments = comments;
        this.streamRepository = streamRepository;
        this.orgLinkRepository = orgLinkRepository;
        this.notificationEvents = notificationEvents;
    }

    /** Human-readable task reference used in notification texts. */
    private static String taskRef(Task task) {
        Object number = task.getNumber() == null ? task.getId() : task.getNumber();
        return "№" + number + " «" + (task.getTitle() == null ? "" : task.getTitle()) + "»";
    }

    private static boolean sameUser(AppUser a, AppUser b) {
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }

    /**
     * Tasks visible to the user (active tasks only; archived tasks are returned by
     * {@link #visibleForArchived(AppUser)}):
     * ADMIN — everything;
     * MANAGER — tasks assigned to them, tasks they created and their subtasks;
     * EXECUTOR — only tasks assigned to them.
     */
    public List<Task> visibleFor(AppUser user) {
        return visibleFor(user, false);
    }

    /** All tasks (including archived) for aggregate reports available to ADMIN/MANAGER. */
    public List<Task> allTasksForReports() {
        return repository.findAll();
    }

    /** Archived tasks visible to the user, with the same role-based scope as {@link #visibleFor(AppUser)}. */
    public List<Task> visibleForArchived(AppUser user) {
        return visibleFor(user, true);
    }

    private List<Task> visibleFor(AppUser user, boolean archived) {
        if (user == null) {
            return List.of();
        }
        List<Task> all = repository.findAll();
        List<Task> result = new ArrayList<>();
        for (Task t : all) {
            if (t.isArchived() != archived) {
                continue;
            }
            if (user.getRole() == Role.ADMIN) {
                result.add(t);
            } else if (user.getRole() == Role.MANAGER) {
                if (sameUser(t.getAssignee(), user) || sameUser(t.getCreatedBy(), user)) {
                    result.add(t);
                }
            } else if (sameUser(t.getAssignee(), user)) {
                result.add(t);
            }
        }
        result.sort(Comparator.comparing(Task::isDone)
                .thenComparing(t -> t.getPriority().ordinal(), Comparator.reverseOrder())
                .thenComparing(t -> t.getDueDate() == null ? LocalDate.MAX : t.getDueDate())
                .thenComparing(Task::getId));
        return result;
    }

    /**
     * Only users with a leadership team role in their org profile may create tasks.
     * Participants and other team roles cannot create tasks.
     */
    private static final Set<String> TASK_CREATOR_TEAM_ROLES = Set.of(
            "ит-куратор стрима", "ит-лидер стрима", "лидер стрима", "куратор стрима",
            "ит-лидер кластера", "лидер кластера",
            "ит-лидер команды", "лидер команды");

    private static final Set<String> STREAM_SCOPED_ROLES = Set.of(
            "ит-куратор стрима", "ит-лидер стрима", "лидер стрима", "куратор стрима");
    private static final Set<String> CLUSTER_SCOPED_ROLES = Set.of(
            "ит-лидер кластера", "лидер кластера");
    private static final Set<String> TEAM_SCOPED_ROLES = Set.of(
            "ит-лидер команды", "лидер команды");

    public boolean canCreate(AppUser user) {
        if (user == null) {
            return false;
        }
        if (user.getOrgLinks() != null) {
            for (UserOrgLink link : user.getOrgLinks()) {
                if (link != null && link.getTeamRole() != null && link.getTeamRole().getName() != null) {
                    String role = link.getTeamRole().getName().trim().toLowerCase(java.util.Locale.ROOT)
                            .replaceAll("\\s+", " ");
                    if (TASK_CREATOR_TEAM_ROLES.contains(role)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Status may be changed by an administrator, the assignee or the task's creator. */
    public boolean canChangeStatus(Task task, AppUser user) {
        if (task == null || user == null) {
            return false;
        }
        return user.getRole() == Role.ADMIN || sameUser(task.getAssignee(), user)
                || sameUser(task.getCreatedBy(), user);
    }

    /**
     * A completed task may be returned to work (or another status) only by
     * an administrator or a manager; executors cannot reopen completed tasks.
     */
    public boolean canReopenCompleted(AppUser user) {
        return user != null && (user.getRole() == Role.ADMIN || user.getRole() == Role.MANAGER);
    }

    /** Only the task's creator (initiator) may archive or restore it. */
    public boolean canArchive(Task task, AppUser user) {
        if (task == null || user == null) {
            return false;
        }
        return sameUser(task.getCreatedBy(), user);
    }

    /**
     * Archive is allowed only to the initiator and only for a root task (no parent)
     * in status DONE whose entire subtree is also DONE; it is archived together
     * with all child tasks.
     */
    public boolean isArchivable(Task task, AppUser user) {
        if (task == null || task.getId() == null || !canArchive(task, user)) {
            return false;
        }
        if (task.getParent() != null || !task.isDone()) {
            return false;
        }
        return allDescendantsDone(task);
    }

    /** True when the task has at least one child/descendant that is not in status DONE. */
    public boolean hasIncompleteSubtasks(Task task) {
        return task != null && task.getId() != null && !allDescendantsDone(task);
    }

    private boolean allDescendantsDone(Task task) {
        if (task == null || task.getId() == null) {
            return true;
        }
        for (Task child : repository.findByParentId(task.getId())) {
            if (!child.isDone() || !allDescendantsDone(child)) {
                return false;
            }
        }
        return true;
    }

    /** Restore from archive: the initiator may restore an archived root task with its subtree. */
    public boolean canRestore(Task task, AppUser user) {
        if (task == null || user == null) {
            return false;
        }
        return task.isArchived() && task.getParent() == null && sameUser(task.getCreatedBy(), user);
    }

    /**
     * Viewing the task card in read-only mode follows task visibility:
     * ADMIN — any task; MANAGER — assigned or created by them; EXECUTOR — assigned to them.
     */
    public boolean canView(Task task, AppUser user) {
        if (task == null || user == null) {
            return false;
        }
        if (user.getRole() == Role.ADMIN) {
            return true;
        }
        if (user.getRole() == Role.MANAGER) {
            return sameUser(task.getAssignee(), user) || sameUser(task.getCreatedBy(), user);
        }
        return sameUser(task.getAssignee(), user);
    }

    /** Edit rights: an administrator or the task's creator. */
    public boolean canEdit(Task task, AppUser user) {
        if (task == null || user == null) {
            return false;
        }
        return user.getRole() == Role.ADMIN || sameUser(task.getCreatedBy(), user);
    }

    /** Users selectable as assignee while editing: same as for creation, plus the current assignee. */
    public List<AppUser> assignableForEdit(Task task, AppUser user) {
        List<AppUser> result = new ArrayList<>(assignableFor(user));
        if (task != null && task.getAssignee() != null
                && result.stream().noneMatch(u -> sameUser(u, task.getAssignee()))) {
            result.add(task.getAssignee());
        }
        return result;
    }

    /** Parent-task options for {@code task}: visible, active and neither itself nor its descendants. */
    public List<Task> parentOptionsFor(Task task, AppUser user) {
        List<Task> visible = visibleFor(user);
        List<Task> result = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        Set<Long> excluded = new HashSet<>();
        if (task != null && task.getId() != null) {
            List<Task> all = repository.findAll();
            excluded.add(task.getId());
            boolean changed = true;
            while (changed) {
                changed = false;
                for (Task t : all) {
                    if (t.getParent() != null && t.getParent().getId() != null
                            && excluded.contains(t.getParent().getId()) && excluded.add(t.getId())) {
                        changed = true;
                    }
                }
            }
            // Keep the current parent selectable even if it is outside this user's visible set.
            Task currentParent = task.getParent();
            if (currentParent != null && currentParent.getId() != null
                    && !excluded.contains(currentParent.getId()) && seen.add(currentParent.getId())) {
                result.add(currentParent);
            }
        }
        List<Task> candidates = visible.stream()
                .filter(t -> !t.isDone() && !excluded.contains(t.getId()) && seen.add(t.getId()))
                // A user cannot create a child task under a parent task they initiated themselves.
                .filter(t -> task != null || !sameUser(t.getCreatedBy(), user))
                .sorted(Comparator.comparing(Task::getTitle, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
        result.addAll(candidates);
        return result;
    }

    /** Streams from the «Стрим» dictionary, alphabetically. */
    public List<String> streamOptions() {
        List<String> result = new ArrayList<>();
        for (Stream s : streamRepository.findAll()) {
            if (s.getName() != null && !s.getName().isBlank()) {
                String name = s.getName().trim();
                if (!result.contains(name)) {
                    result.add(name);
                }
            }
        }
        result.sort(String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    /** Managers (руководители) of the given stream, excluding {@code exclude} (the task creator). */
    public List<AppUser> streamManagers(String stream, AppUser exclude) {
        if (stream == null || stream.isBlank()) {
            return List.of();
        }
        String normalized = stream.trim();
        List<AppUser> result = new ArrayList<>();
        for (AppUser u : users.findAll()) {
            if (u.getRole() != Role.MANAGER || sameUser(u, exclude)) {
                continue;
            }
            boolean managesStream = false;
            for (UserOrgLink link : orgLinkRepository.findByUserIdOrderByIdAsc(u.getId())) {
                if (link.getStream() != null && link.getStream().getName() != null
                        && normalized.equalsIgnoreCase(link.getStream().getName().trim())) {
                    managesStream = true;
                    break;
                }
            }
            if (managesStream) {
                result.add(u);
            }
        }
        result.sort(Comparator.comparing(AppUser::displayName, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    /**
     * Users matching all selected org filter values (stream, team, etc.).
     * One of the user's org links must satisfy every non-null criterion;
     * null criteria are ignored. Each user appears once.
     */
    public List<AppUser> usersMatchingOrgFilter(Division division,
                                                java.util.Collection<Stream> streams,
                                                java.util.Collection<Cluster> clusters,
                                                java.util.Collection<Team> teams,
                                                java.util.Collection<TeamRole> teamRoles) {
        Long divisionId = division == null ? null : division.getId();
        Set<Long> streamIds = idSet(streams, Stream::getId);
        Set<Long> clusterIds = idSet(clusters, Cluster::getId);
        Set<Long> teamIds = idSet(teams, Team::getId);
        Set<Long> teamRoleIds = idSet(teamRoles, TeamRole::getId);
        List<AppUser> result = new ArrayList<>();
        for (AppUser u : users.findAll()) {
            boolean matched = false;
            for (UserOrgLink link : u.getOrgLinks()) {
                if (divisionId != null && (link.getDivision() == null
                        || !divisionId.equals(link.getDivision().getId()))) {
                    continue;
                }
                if (!streamIds.isEmpty() && (link.getStream() == null
                        || !streamIds.contains(link.getStream().getId()))) {
                    continue;
                }
                if (!clusterIds.isEmpty() && (link.getCluster() == null
                        || !clusterIds.contains(link.getCluster().getId()))) {
                    continue;
                }
                if (!teamIds.isEmpty() && (link.getTeam() == null
                        || !teamIds.contains(link.getTeam().getId()))) {
                    continue;
                }
                if (!teamRoleIds.isEmpty() && (link.getTeamRole() == null
                        || !teamRoleIds.contains(link.getTeamRole().getId()))) {
                    continue;
                }
                matched = true;
                break;
            }
            if (matched) {
                result.add(u);
            }
        }
        result.sort(Comparator.comparing(AppUser::displayName, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    private static <T> Set<Long> idSet(java.util.Collection<T> items,
                                       java.util.function.Function<T, Long> idFn) {
        Set<Long> ids = new HashSet<>();
        if (items != null) {
            for (T item : items) {
                if (item != null && idFn.apply(item) != null) {
                    ids.add(idFn.apply(item));
                }
            }
        }
        return ids;
    }

    /**
     * Users this user may assign a task to in the single-assignee list: only users
     * positioned below the initiator in the org structure. A user can never assign
     * a task to themselves.
     */
    public List<AppUser> assignableFor(AppUser user) {
        if (user == null) {
            return List.of();
        }
        boolean admin = user.getRole() == Role.ADMIN;
        boolean manager = user.getRole() == Role.MANAGER;
        if (!admin && !manager && !canCreate(user)) {
            return List.of();
        }
        List<AppUser> result = new ArrayList<>();
        for (AppUser u : users.findAll()) {
            if (sameUser(u, user)) {
                continue;
            }
            if (!admin && u.getRole() != Role.EXECUTOR) {
                continue;
            }
            if (isBelowInOrgStructure(u, user)) {
                result.add(u);
            }
        }
        return result;
    }

    /**
     * True when at least one org link of {@code candidate} lies inside the
     * initiator's structural scope. The upper-hierarchy role of the initiator
     * determines the scope level: stream > cluster > team.
     */
    private static boolean isBelowInOrgStructure(AppUser candidate, AppUser initiator) {
        if (candidate == null || initiator == null
                || candidate.getOrgLinks() == null || initiator.getOrgLinks() == null
                || candidate.getOrgLinks().isEmpty() || initiator.getOrgLinks().isEmpty()) {
            return false;
        }
        List<UserOrgLink> links = initiator.getOrgLinks();
        boolean streamScope = hasRoleIn(links, STREAM_SCOPED_ROLES);
        boolean clusterScope = !streamScope && hasRoleIn(links, CLUSTER_SCOPED_ROLES);
        boolean teamScope = !streamScope && !clusterScope && hasRoleIn(links, TEAM_SCOPED_ROLES);
        if (!streamScope && !clusterScope && !teamScope) {
            return false;
        }
        Set<String> scopeRoles = streamScope ? STREAM_SCOPED_ROLES
                : clusterScope ? CLUSTER_SCOPED_ROLES : TEAM_SCOPED_ROLES;
        for (UserOrgLink scope : links) {
            if (!roleIn(scope, scopeRoles)) {
                continue;
            }
            for (UserOrgLink cand : candidate.getOrgLinks()) {
                if (cand == null) {
                    continue;
                }
                if (scope.getDivision() != null && (cand.getDivision() == null
                        || !scope.getDivision().getId().equals(cand.getDivision().getId()))) {
                    continue;
                }
                if (scope.getStream() != null && (cand.getStream() == null
                        || !scope.getStream().getId().equals(cand.getStream().getId()))) {
                    continue;
                }
                if ((clusterScope || teamScope) && scope.getCluster() != null
                        && (cand.getCluster() == null
                        || !scope.getCluster().getId().equals(cand.getCluster().getId()))) {
                    continue;
                }
                if (teamScope && scope.getTeam() != null && (cand.getTeam() == null
                        || !scope.getTeam().getId().equals(cand.getTeam().getId()))) {
                    continue;
                }
                return true;
            }
        }
        return false;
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
        String role = link.getTeamRole().getName().trim().toLowerCase(java.util.Locale.ROOT)
                .replaceAll("\\s+", " ");
        return roles.contains(role);
    }

    public Task add(Task task, AppUser creator) {
        if (task == null || creator == null) {
            return null;
        }
        if (task.getDueDate() != null && task.getDueDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Срок задачи не может быть в прошлом");
        }
        if (sameUser(task.getAssignee(), creator)) {
            throw new IllegalArgumentException("Нельзя назначить задачу самому себе");
        }
        if (task.getParent() != null) {
            Task parent = task.getParent().getId() == null ? task.getParent()
                    : repository.findById(task.getParent().getId()).orElse(task.getParent());
            if (sameUser(parent.getCreatedBy(), creator)) {
                throw new IllegalArgumentException(
                        "Нельзя создать дочернюю задачу от родительской задачи, инициатором которой является сам пользователь");
            }
        }
        task.setId(null);
        task.setCreatedBy(creator);
        Task saved = repository.save(task);
        Task persisted = repository.findById(saved.getId()).orElse(saved);
        notificationEvents.notifyAssignee(persisted, creator,
                "Вам назначена задача " + taskRef(persisted));
        return persisted;
    }

    public boolean update(Task changes, AppUser user) {
        if (changes == null || changes.getId() == null || user == null) {
            return false;
        }
        return repository.findById(changes.getId())
                .filter(t -> canEdit(t, user))
                .map(t -> {
                    boolean wasDone = t.isDone();
                    if (!wasDone && changes.getStatus() == TaskStatus.DONE && !allDescendantsDone(t)) {
                        return false;
                    }
                    if (wasDone && changes.getStatus() != null && changes.getStatus() != TaskStatus.DONE
                            && !canReopenCompleted(user)) {
                        return false;
                    }
                    if (changes.getDueDate() != null && changes.getDueDate().isBefore(LocalDate.now())
                            && !changes.getDueDate().equals(t.getDueDate())) {
                        return false;
                    }
                    TaskStatus oldStatus = t.getStatus();
                    AppUser oldAssignee = t.getAssignee();
                    Long oldAssigneeId = oldAssignee == null ? null : oldAssignee.getId();
                    Long oldParentId = t.getParent() == null ? null : t.getParent().getId();
                    t.setTitle(changes.getTitle());
                    t.setDescription(changes.getDescription());
                    t.setPriority(changes.getPriority());
                    t.setDueDate(changes.getDueDate());
                    t.setStatus(changes.getStatus());
                    boolean nowDone = t.isDone();
                    if (nowDone) {
                        if (!wasDone || t.getCompletedAt() == null) {
                            t.setCompletedAt(LocalDateTime.now());
                        }
                    } else {
                        t.setCompletedAt(null);
                    }
                    t.setAssignee(changes.getAssignee());
                    t.setParent(changes.getParent());
                    repository.save(t);
                    Long newAssigneeId = t.getAssignee() == null ? null : t.getAssignee().getId();
                    if (newAssigneeId != null && !newAssigneeId.equals(oldAssigneeId)) {
                        notificationEvents.notifyAssignee(t, user, (oldAssigneeId != null
                                ? "Вам переназначена задача " : "Вам назначена задача ") + taskRef(t));
                    }
                    if (oldStatus != t.getStatus() && t.getStatus() != null) {
                        notificationEvents.notifyAssignee(t, user,
                                "Статус задачи " + taskRef(t) + " изменён на «" + t.getStatus().getLabel() + "»");
                    }
                    Long newParentId = t.getParent() == null ? null : t.getParent().getId();
                    if (t.isDone()) {
                        completeParentChain(newParentId);
                    }
                    if (wasDone && !t.isDone()) {
                        reopenParentChain(newParentId);
                        reopenDescendants(t.getId());
                    }
                    if (oldParentId != null && !oldParentId.equals(newParentId)) {
                        completeParentChain(oldParentId);
                    }
                    return true;
                }).orElse(false);
    }

    /** Moves the root task and all its subtasks to the archive (no data is deleted). */
    public boolean archive(Task task, AppUser user) {
        if (task == null || task.getId() == null || !isArchivable(task, user)) {
            return false;
        }
        boolean archived = setArchivedTree(task.getId(), true);
        if (archived) {
            Task persisted = repository.findById(task.getId()).orElse(task);
            notificationEvents.notifyAssignee(persisted, user,
                    "Задача " + taskRef(persisted) + " перенесена в архив");
        }
        return archived;
    }

    /** Restores the archived root task and all its subtasks back to the active task list. */
    public boolean restoreFromArchive(Task task, AppUser user) {
        if (task == null || task.getId() == null || !canRestore(task, user)) {
            return false;
        }
        boolean restored = setArchivedTree(task.getId(), false);
        if (restored) {
            Task persisted = repository.findById(task.getId()).orElse(task);
            notificationEvents.notifyAssignee(persisted, user,
                    "Задача " + taskRef(persisted) + " возвращена из архива");
        }
        return restored;
    }

    private boolean setArchivedTree(Long rootId, boolean archived) {
        Task root = repository.findById(rootId).orElse(null);
        if (root == null) {
            return false;
        }
        setArchivedRecursive(root, archived, new HashSet<>());
        return true;
    }

    private void setArchivedRecursive(Task task, boolean archived, Set<Long> visited) {
        if (task == null || task.getId() == null || !visited.add(task.getId())) {
            return;
        }
        if (task.isArchived() != archived) {
            task.setArchived(archived);
            repository.save(task);
        }
        for (Task child : repository.findByParentId(task.getId())) {
            setArchivedRecursive(child, archived, visited);
        }
    }

    /**
     * Auto-completion: if all direct children of the parent are DONE, the parent becomes DONE
     * too, and the check continues upward through the ancestor chain.
     */
    /**
     * When a completed task is returned to work, its completed ancestors are also
     * returned from DONE to IN_PROGRESS, walking up the tree.
     */
    /**
     * Returning a parent task from DONE to work reopens all its descendants too:
     * every non-archived child / grandchild becomes IN_PROGRESS with completedAt cleared.
     */
    private void reopenDescendants(Long taskId) {
        reopenDescendants(taskId, new HashSet<>());
    }

    private void reopenDescendants(Long taskId, Set<Long> visited) {
        if (taskId == null || !visited.add(taskId)) {
            return;
        }
        for (Task child : repository.findByParentId(taskId)) {
            if (child == null || child.getId() == null || child.isArchived()) {
                continue;
            }
            if (child.getStatus() != TaskStatus.IN_PROGRESS || child.getCompletedAt() != null) {
                child.setStatus(TaskStatus.IN_PROGRESS);
                child.setCompletedAt(null);
                repository.save(child);
            }
            reopenDescendants(child.getId(), visited);
        }
    }

    private void reopenParentChain(Long parentId) {
        Long currentId = parentId;
        while (currentId != null) {
            Task parent = repository.findById(currentId).orElse(null);
            if (parent == null || parent.isArchived() || !parent.isDone()) {
                return;
            }
            parent.setStatus(TaskStatus.IN_PROGRESS);
            parent.setCompletedAt(null);
            repository.save(parent);
            currentId = parent.getParent() == null ? null : parent.getParent().getId();
        }
    }

    private void completeParentChain(Long parentId) {
        Long currentId = parentId;
        while (currentId != null) {
            Task parent = repository.findById(currentId).orElse(null);
            if (parent == null) {
                return;
            }
            List<Task> children = repository.findByParentId(currentId).stream()
                    .filter(c -> !c.isArchived())
                    .collect(Collectors.toList());
            if (children.isEmpty()) {
                return;
            }
            boolean allDone = true;
            for (Task child : children) {
                if (!child.isDone()) {
                    allDone = false;
                    break;
                }
            }
            if (!allDone) {
                return;
            }
            if (!parent.isDone()) {
                parent.setStatus(TaskStatus.DONE);
                parent.setCompletedAt(LocalDateTime.now());
                repository.save(parent);
            }
            currentId = parent.getParent() == null ? null : parent.getParent().getId();
        }
    }

    // ---- Comments ----

    /** A user may comment on any task they can see. */
    public boolean canComment(Task task, AppUser user) {
        if (task == null || user == null) {
            return false;
        }
        if (user.getRole() == Role.ADMIN) {
            return true;
        }
        if (user.getRole() == Role.MANAGER) {
            return sameUser(task.getAssignee(), user) || sameUser(task.getCreatedBy(), user);
        }
        return sameUser(task.getAssignee(), user);
    }

    public List<TaskComment> commentsFor(Task task) {
        if (task == null || task.getId() == null) {
            return List.of();
        }
        return comments.findByTaskIdOrderByCreatedAtAscIdAsc(task.getId());
    }

    public long commentCount(Task task) {
        if (task == null || task.getId() == null) {
            return 0;
        }
        return comments.countByTaskId(task.getId());
    }

    public TaskComment addComment(Task task, AppUser author, String text) {
        if (task == null || task.getId() == null || author == null || text == null
                || text.isBlank() || !canComment(task, author)) {
            return null;
        }
        Task persisted = repository.findById(task.getId()).orElse(null);
        if (persisted == null) {
            return null;
        }
        TaskComment comment = new TaskComment();
        comment.setTask(persisted);
        comment.setAuthor(author);
        comment.setText(text.trim());
        comment.setCreatedAt(LocalDateTime.now());
        TaskComment saved = comments.save(comment);
        notificationEvents.notifyAssignee(persisted, author,
                "Новый комментарий к задаче " + taskRef(persisted) + ": " + comment.getText());
        return saved;
    }

    public boolean changeStatus(Task task, TaskStatus status, AppUser user) {
        if (task == null || task.getId() == null || status == null || !canChangeStatus(task, user)) {
            return false;
        }
        return repository.findById(task.getId()).map(t -> {
            boolean wasDone = t.isDone();
            if (!wasDone && status == TaskStatus.DONE && !allDescendantsDone(t)) {
                return false;
            }
            if (wasDone && status != TaskStatus.DONE && !canReopenCompleted(user)) {
                return false;
            }
            TaskStatus oldStatus = t.getStatus();
            t.setStatus(status);
            if (status == TaskStatus.DONE) {
                if (!wasDone || t.getCompletedAt() == null) {
                    t.setCompletedAt(LocalDateTime.now());
                }
            } else {
                t.setCompletedAt(null);
            }
            repository.save(t);
            if (oldStatus != status) {
                notificationEvents.notifyAssignee(t, user,
                        "Статус задачи " + taskRef(t) + " изменён на «" + status.getLabel() + "»");
            }
            if (status == TaskStatus.DONE) {
                completeParentChain(t.getParent() == null ? null : t.getParent().getId());
            } else if (wasDone) {
                reopenParentChain(t.getParent() == null ? null : t.getParent().getId());
                reopenDescendants(t.getId());
            }
            return true;
        }).orElse(false);
    }
}
