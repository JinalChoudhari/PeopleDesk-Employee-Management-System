package com.peopledesk.dashboard;

import com.peopledesk.attendance.AttendanceRepository;
import com.peopledesk.attendance.AttendanceService;
import com.peopledesk.attendance.AttendanceStatus;
import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.employee.Employee;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.employee.EmploymentStatus;
import com.peopledesk.leave.LeaveRequestRepository;
import com.peopledesk.leave.LeaveService;
import com.peopledesk.leave.LeaveStatus;
import com.peopledesk.notification.AnnouncementService;
import com.peopledesk.task.TaskRepository;
import com.peopledesk.task.TaskStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;

/** Every user lands here after login and sees the dashboard for their role. Cards are summaries and shortcuts only. */
@Controller
@RequiredArgsConstructor
public class DashboardController {

    private final EmployeeRepository employees;
    private final AttendanceRepository attendance;
    private final AttendanceService attendanceService;
    private final LeaveRequestRepository leaveRequests;
    private final LeaveService leaveService;
    private final TaskRepository tasks;
    private final AnnouncementService announcements;

    @GetMapping("/dashboard")
    public String dashboard(@AuthenticationPrincipal AppUserDetails me, Model model) {
        Employee self = me.getEmployeeId() == null ? null : employees.findById(me.getEmployeeId()).orElse(null);
        Long deptId = self == null ? null : self.getDepartment().getId();
        model.addAttribute("announcements", announcements.recentFor(me, deptId));

        if (me.isAdminOrHr()) {
            LocalDate today = LocalDate.now();
            model.addAttribute("totalEmployees", employees.count());
            model.addAttribute("activeEmployees", employees.countByStatus(EmploymentStatus.ACTIVE));
            model.addAttribute("inactiveEmployees", employees.countByStatus(EmploymentStatus.INACTIVE));
            model.addAttribute("pendingLeave", leaveRequests.countByStatus(LeaveStatus.PENDING));
            model.addAttribute("checkedInToday", attendance.countByWorkDateAndCheckInIsNotNull(today));
            model.addAttribute("presentToday", attendance.countByWorkDateAndStatus(today, AttendanceStatus.PRESENT));
            model.addAttribute("halfDayToday", attendance.countByWorkDateAndStatus(today, AttendanceStatus.HALF_DAY));
            model.addAttribute("leaveToday", attendance.countByWorkDateAndStatus(today, AttendanceStatus.LEAVE));
            model.addAttribute("tasksAssigned", tasks.countByStatus(TaskStatus.ASSIGNED));
            model.addAttribute("tasksInProgress", tasks.countByStatus(TaskStatus.IN_PROGRESS));
            model.addAttribute("tasksCompleted", tasks.countByStatus(TaskStatus.COMPLETED));
            model.addAttribute("tasksOverdue", tasks.countOverdue(today));
            model.addAttribute("hasProfile", self != null);
            if (self != null) model.addAttribute("today", attendanceService.today(self.getId()).orElse(null));
            return me.isAdmin() ? "dashboard/admin" : "dashboard/hr";
        }

        model.addAttribute("hasProfile", self != null);
        if (self != null) {
            model.addAttribute("today", attendanceService.today(self.getId()).orElse(null));
            model.addAttribute("balances", leaveService.balances(self.getId()));
            model.addAttribute("pendingLeave", leaveRequests.search(self.getId(), LeaveStatus.PENDING, null, null, null,
                    org.springframework.data.domain.PageRequest.of(0, 1)).getTotalElements());
            model.addAttribute("upcomingTasks", tasks.findTop5ByAssignedToIdAndStatusNotOrderByDueDateAsc(self.getId(), TaskStatus.COMPLETED));
            model.addAttribute("openTasks", tasks.countByAssignedToIdAndStatusNot(self.getId(), TaskStatus.COMPLETED));
        }
        return "dashboard/employee";
    }
}
