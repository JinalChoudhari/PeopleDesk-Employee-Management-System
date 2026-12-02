package com.peopledesk.notification;

import com.peopledesk.audit.AuditService;
import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.department.Department;
import com.peopledesk.department.DepartmentRepository;
import com.peopledesk.user.AppUser;
import com.peopledesk.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AnnouncementService {

    private final AnnouncementRepository announcements;
    private final DepartmentRepository departments;
    private final UserRepository users;
    private final Notifier notifier;
    private final AuditService audit;

    /** Admin/HR see everything; employees see company-wide items plus their own department's. */
    @Transactional(readOnly = true)
    public Page<Announcement> visibleTo(AppUserDetails me, Long deptId, int page) {
        PageRequest pr = PageRequest.of(Math.max(page, 0), 10);
        if (me.isAdminOrHr() || deptId == null) {
            return me.isAdminOrHr() ? announcements.findAllByOrderByCreatedAtDesc(pr) : announcements.findVisibleTo(-1L, pr);
        }
        return announcements.findVisibleTo(deptId, pr);
    }

    @Transactional(readOnly = true)
    public List<Announcement> recentFor(AppUserDetails me, Long deptId) {
        if (me.isAdminOrHr()) return announcements.findTop3ByOrderByCreatedAtDesc();
        return announcements.findRecentVisibleTo(deptId == null ? -1L : deptId, PageRequest.of(0, 3));
    }

    @Transactional
    public Announcement publish(String title, String message, Long departmentId, boolean sendSms, AppUserDetails actor) {
        String t = title == null ? "" : title.trim();
        String m = message == null ? "" : message.trim();
        if (t.isEmpty() || t.length() > 150) throw new BusinessException("Enter a title of up to 150 characters.");
        if (m.isEmpty() || m.length() > 2000) throw new BusinessException("Enter a message of up to 2000 characters.");

        Department dept = null;
        if (departmentId != null) {
            dept = departments.findById(departmentId).orElseThrow(() -> new BusinessException("Department not found."));
        }
        AppUser author = users.findById(actor.getId()).orElseThrow(() -> new BusinessException("Account not found."));

        Announcement a = new Announcement();
        a.setTitle(t);
        a.setMessage(m);
        a.setDepartment(dept);
        a.setCreatedBy(author);
        a.setSendSms(sendSms);
        announcements.save(a);

        for (AppUser u : users.findAll()) {
            if (!u.isEnabled()) continue;
            boolean inScope = dept == null
                    || (u.getEmployee() != null && u.getEmployee().getDepartment().getId().equals(dept.getId()))
                    || u.getRole() != com.peopledesk.user.Role.EMPLOYEE;   // Admin/HR always see announcements
            if (!inScope) continue;
            notifier.announcement(u, a);
            if (sendSms && u.getEmployee() != null) notifier.announcementSms(u.getEmployee(), a);
        }
        audit.log("ANNOUNCEMENT_PUBLISHED", "Announcement", a.getId(),
                t + " (" + (dept == null ? "company-wide" : dept.getName()) + (sendSms ? ", SMS" : "") + ")");
        return a;
    }
}
