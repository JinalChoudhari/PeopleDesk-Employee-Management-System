package com.peopledesk.auth;

import com.peopledesk.common.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class AuthController {

    private final PasswordService passwordService;

    @GetMapping("/")
    public String root() {
        return "redirect:/dashboard";
    }

    @GetMapping("/login")
    public String login(Authentication auth) {
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            return "redirect:/dashboard";
        }
        return "auth/login";
    }

    @GetMapping("/forgot-password")
    public String forgotForm() {
        return "auth/forgot-password";
    }

    @PostMapping("/forgot-password")
    public String forgot(@RequestParam String identifier, RedirectAttributes ra) {
        passwordService.requestReset(identifier);
        // Same message whether or not the account exists.
        ra.addFlashAttribute("success", "If an account matches, a password reset link has been sent to its registered email address.");
        return "redirect:/forgot-password";
    }

    @GetMapping("/reset-password")
    public String resetForm(@RequestParam(required = false) String token, Model model) {
        model.addAttribute("token", token);
        model.addAttribute("valid", passwordService.isTokenValid(token));
        return "auth/reset-password";
    }

    @PostMapping("/reset-password")
    public String reset(@RequestParam String token, @RequestParam String password,
                        @RequestParam String confirmPassword, Model model, RedirectAttributes ra) {
        try {
            if (!password.equals(confirmPassword)) throw new BusinessException("The two passwords do not match.");
            passwordService.resetPassword(token, password);
            ra.addFlashAttribute("success", "Your password has been saved. You can sign in now.");
            return "redirect:/login";
        } catch (BusinessException ex) {
            model.addAttribute("token", token);
            model.addAttribute("valid", passwordService.isTokenValid(token));
            model.addAttribute("error", ex.getMessage());
            return "auth/reset-password";
        }
    }
}
