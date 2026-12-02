package com.peopledesk.payroll;

import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.PageUrl;
import com.peopledesk.settings.SettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Employees see only their own payslips (ownership is checked in PayrollService). */
@Controller
@RequestMapping("/payslips")
@RequiredArgsConstructor
public class PayslipController {

    private final PayrollService service;
    private final PayslipPdfService pdf;
    private final SettingsService settings;

    @GetMapping
    public String mine(@RequestParam(defaultValue = "0") int page, @AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("hasProfile", me.getEmployeeId() != null);
        if (me.getEmployeeId() != null) model.addAttribute("page", service.forEmployee(me.getEmployeeId(), page));
        model.addAttribute("pagerUrl", PageUrl.build("/payslips"));
        return "payslips/list";
    }

    @GetMapping("/{id}")
    public String view(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("payroll", service.viewPayslip(id, me));
        return "payslips/view";
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> download(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me) {
        Payroll p = service.viewPayslip(id, me);
        byte[] bytes = pdf.build(p, settings.get("company_name", "PeopleDesk"));
        String name = "payslip-" + p.getEmployee().getEmployeeCode() + "-" + p.getPayMonth().toString().substring(0, 7) + ".pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }
}
