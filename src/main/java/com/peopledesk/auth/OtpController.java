package com.peopledesk.auth;

import com.peopledesk.common.BusinessException;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Second login step. Until the code is verified, WebConfig blocks every other page. */
@Controller
@RequestMapping("/login/otp")
@RequiredArgsConstructor
public class OtpController {

    private final OtpService otp;
    private final com.peopledesk.user.UserRepository users;

    @GetMapping
    public String form(HttpSession session, @AuthenticationPrincipal AppUserDetails me, Model model) {
        if (session.getAttribute(LoginSuccessHandler.OTP_PENDING) == null) return "redirect:/dashboard";
        model.addAttribute("maskedEmail", mask(me));
        return "auth/otp";
    }

    @PostMapping
    public String verify(@RequestParam String code, HttpSession session, @AuthenticationPrincipal AppUserDetails me, Model model) {
        if (session.getAttribute(LoginSuccessHandler.OTP_PENDING) == null) return "redirect:/dashboard";
        OtpService.Result result = otp.verify(me.getId(), code);
        if (result.ok()) {
            session.removeAttribute(LoginSuccessHandler.OTP_PENDING);
            return "redirect:/dashboard";
        }
        model.addAttribute("error", result.message());
        model.addAttribute("maskedEmail", mask(me));
        return "auth/otp";
    }

    @PostMapping("/resend")
    public String resend(HttpSession session, @AuthenticationPrincipal AppUserDetails me, RedirectAttributes ra) {
        if (session.getAttribute(LoginSuccessHandler.OTP_PENDING) == null) return "redirect:/dashboard";
        try {
            otp.send(me.getId());
            ra.addFlashAttribute("success", "A new code has been sent to your email.");
        } catch (BusinessException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/login/otp";
    }

    private String mask(AppUserDetails me) {
        String email = users.findById(me.getId()).map(u -> u.getEmail()).orElse("");
        int at = email.indexOf('@');
        if (at < 2) return "your registered email";
        return email.charAt(0) + "***" + email.substring(at);
    }
}
