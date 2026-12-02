package com.peopledesk.report;

import com.peopledesk.audit.AuditService;
import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.PageUrl;
import com.peopledesk.department.DepartmentRepository;
import com.peopledesk.employee.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/** Reports for Admin and HR. Payroll reports and exports are Admin-only. Exports contain exactly what the screen shows. */
@Controller
@RequestMapping("/reports")
@PreAuthorize("hasAnyRole('ADMIN','HR')")
@RequiredArgsConstructor
public class ReportController {

    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final ReportService reports;
    private final ReportExportService exporter;
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final AuditService audit;

    @GetMapping
    public String index(Model model) {
        model.addAttribute("types", ReportType.values());
        return "reports/index";
    }

    @GetMapping("/{key}")
    public String view(@PathVariable String key,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(required = false) Long employeeId, @RequestParam(required = false) Long departmentId,
                       @RequestParam(required = false) String status, @RequestParam(required = false) String leaveType,
                       @RequestParam(required = false) String priority, @RequestParam(defaultValue = "false") boolean overdue,
                       @RequestParam(required = false) String month,
                       @AuthenticationPrincipal AppUserDetails me, Model model) {
        ReportType type = authorise(key, me);
        ReportFilter f = filter(from, to, employeeId, departmentId, status, leaveType, priority, overdue, month);
        ReportData data = reports.build(type, f);

        String base = PageUrl.build("/reports/" + type.getKey(), "from", f.getFrom(), "to", f.getTo(), "employeeId", employeeId,
                "departmentId", departmentId, "status", status, "leaveType", leaveType, "priority", priority,
                "overdue", overdue ? "true" : null, "month", month);
        model.addAttribute("type", type);
        model.addAttribute("report", data);
        model.addAttribute("f", f);
        model.addAttribute("capped", data.getRows().size() >= ReportService.MAX_ROWS);
        model.addAttribute("statusOptions", reports.statusOptions(type));
        model.addAttribute("departments", departments.findAllByOrderByNameAsc());
        model.addAttribute("employees", employees.findAll(Sort.by("fullName")));
        model.addAttribute("excelUrl", base.replaceFirst("/reports/" + type.getKey(), "/reports/" + type.getKey() + "/export/xlsx"));
        model.addAttribute("pdfUrl", base.replaceFirst("/reports/" + type.getKey(), "/reports/" + type.getKey() + "/export/pdf"));
        return "reports/view";
    }

    @GetMapping("/{key}/export/{format}")
    public ResponseEntity<byte[]> export(@PathVariable String key, @PathVariable String format,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                         @RequestParam(required = false) Long employeeId, @RequestParam(required = false) Long departmentId,
                                         @RequestParam(required = false) String status, @RequestParam(required = false) String leaveType,
                                         @RequestParam(required = false) String priority, @RequestParam(defaultValue = "false") boolean overdue,
                                         @RequestParam(required = false) String month,
                                         @AuthenticationPrincipal AppUserDetails me) {
        ReportType type = authorise(key, me);
        boolean excel = "xlsx".equals(format);
        if (!excel && !"pdf".equals(format)) throw new com.peopledesk.common.BusinessException("Unknown export format.");

        ReportData data = reports.build(type, filter(from, to, employeeId, departmentId, status, leaveType, priority, overdue, month));
        byte[] bytes = excel ? exporter.toExcel(data) : exporter.toPdf(data);
        audit.log("REPORT_EXPORTED", "Report", null, type.getKey() + " as " + format + " (" + data.getRows().size() + " rows)");

        String name = "peopledesk-" + type.getKey() + "-" + LocalDate.now() + (excel ? ".xlsx" : ".pdf");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .contentType(MediaType.parseMediaType(excel ? XLSX : MediaType.APPLICATION_PDF_VALUE))
                .body(bytes);
    }

    private ReportType authorise(String key, AppUserDetails me) {
        ReportType type = ReportType.fromKey(key);
        if (type.isAdminOnly() && !me.isAdmin()) throw new AccessDeniedException("Only an Admin can view payroll reports.");
        return type;
    }

    private ReportFilter filter(LocalDate from, LocalDate to, Long employeeId, Long departmentId, String status,
                                String leaveType, String priority, boolean overdue, String month) {
        ReportFilter f = new ReportFilter();
        f.setFrom(from);
        f.setTo(to);
        f.setEmployeeId(employeeId);
        f.setDepartmentId(departmentId);
        f.setStatus(status);
        f.setLeaveType(leaveType);
        f.setPriority(priority);
        f.setOverdue(overdue);
        f.setMonth(month);
        return f;
    }
}
