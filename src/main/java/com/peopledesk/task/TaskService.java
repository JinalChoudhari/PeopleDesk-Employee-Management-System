package com.peopledesk.task;

import com.peopledesk.audit.AuditService;
import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.employee.Employee;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.notification.Notifier;
import com.peopledesk.user.AppUser;
import com.peopledesk.user.Role;
import com.peopledesk.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository tasks;
    private final TaskUpdateRepository updates;
    private final EmployeeRepository employees;
    private final UserRepository users;
    private final Notifier notifier;
    private final AuditService audit;

    @Transactional
    public Task create(TaskForm f, AppUserDetails actor) {
        Employee assignee = employees.findById(f.getAssignedToId()).filter(Employee::isActive)
                .orElseThrow(() -> new BusinessException("Choose an active employee."));
        if (actor.getRole() == Role.HR
                && users.findByEmployeeId(assignee.getId()).map(u -> u.getRole() == Role.ADMIN).orElse(false)) {
            throw new BusinessException("HR cannot assign tasks to Admin accounts.");
        }
        LocalDate start = f.getStartDate() != null ? f.getStartDate() : LocalDate.now();
        if (f.getDueDate().isBefore(start)) throw new BusinessException("The due date cannot be before the start date.");

        AppUser assigner = users.findById(actor.getId()).orElseThrow(() -> new BusinessException("Account not found."));
        Task t = new Task();
        t.setTitle(f.getTitle().trim());
        t.setDescription(f.getDescription() == null || f.getDescription().isBlank() ? null : f.getDescription().trim());
        t.setAssignedTo(assignee);
        t.setAssignedBy(assigner);
        t.setStartDate(start);
        t.setDueDate(f.getDueDate());
        t.setPriority(f.getPriority());
        t.setStatus(TaskStatus.ASSIGNED);
        tasks.save(t);

        addHistory(t, assigner, null, TaskStatus.ASSIGNED, "Task created and assigned");
        audit.log("TASK_CREATED", "Task", t.getId(), "'" + t.getTitle() + "' assigned to " + assignee.getEmployeeCode());
        notifier.taskAssigned(t);
        return t;
    }

    /** Assignee may update their own task; Admin/HR may update any task. Every change is kept in the history. */
    @Transactional
    public void update(Long taskId, TaskStatus newStatus, String comment, AppUserDetails actor) {
        Task t = get(taskId);
        checkAccess(t, actor);
        String clean = comment == null ? "" : comment.trim();
        if (clean.length() > 500) throw new BusinessException("Keep the comment under 500 characters.");
        boolean statusChanged = newStatus != null && newStatus != t.getStatus();
        if (!statusChanged && clean.isEmpty()) throw new BusinessException("Choose a new status or write a comment.");

        AppUser user = users.findById(actor.getId()).orElseThrow(() -> new BusinessException("Account not found."));
        TaskStatus old = t.getStatus();
        if (statusChanged) {
            t.setStatus(newStatus);
            t.setCompletedAt(newStatus == TaskStatus.COMPLETED ? LocalDateTime.now() : null);
        }
        addHistory(t, user, statusChanged ? old : null, statusChanged ? newStatus : null, clean.isEmpty() ? null : clean);
        if (statusChanged) {
            audit.log("TASK_STATUS_CHANGED", "Task", taskId, "'" + t.getTitle() + "': " + old + " to " + newStatus);
            notifier.taskStatusChanged(t, user, old);
        }
    }

    @Transactional(readOnly = true)
    public Task view(Long taskId, AppUserDetails actor) {
        Task t = get(taskId);
        checkAccess(t, actor);
        return t;
    }

    @Transactional(readOnly = true)
    public List<TaskUpdate> history(Long taskId) {
        return updates.findByTaskIdOrderByCreatedAtDesc(taskId);
    }

    @Transactional(readOnly = true)
    public Page<Task> search(Long empId, Long deptId, TaskStatus status, TaskPriority priority,
                             LocalDate dueFrom, LocalDate dueTo, boolean overdueOnly, int page) {
        return tasks.search(empId, deptId, status, priority, dueFrom, dueTo, overdueOnly, LocalDate.now(),
                PageRequest.of(Math.max(page, 0), 10));
    }

    private void checkAccess(Task t, AppUserDetails actor) {
        boolean owner = actor.getEmployeeId() != null && actor.getEmployeeId().equals(t.getAssignedTo().getId());
        if (!owner && !actor.isAdminOrHr()) throw new AccessDeniedException("This task is not assigned to you.");
    }

    private void addHistory(Task t, AppUser by, TaskStatus oldS, TaskStatus newS, String comment) {
        TaskUpdate u = new TaskUpdate();
        u.setTask(t);
        u.setUpdatedBy(by);
        u.setOldStatus(oldS);
        u.setNewStatus(newS);
        u.setComment(comment);
        updates.save(u);
    }

    private Task get(Long id) {
        return tasks.findById(id).orElseThrow(() -> new BusinessException("Task not found."));
    }
}
