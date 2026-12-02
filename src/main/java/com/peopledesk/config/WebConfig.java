package com.peopledesk.config;

import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.auth.LoginSuccessHandler;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Gates: (1) unfinished OTP step, (2) forced password change. Nothing else can be opened until they are done. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws Exception {
                String requestPath = req.getRequestURI().substring(req.getContextPath().length());
                HttpSession session = req.getSession(false);
                if (session != null && session.getAttribute(LoginSuccessHandler.OTP_PENDING) != null
                        && !requestPath.startsWith("/login/otp") && !requestPath.equals("/logout") && !requestPath.startsWith("/error")) {
                    resp.sendRedirect(req.getContextPath() + "/login/otp");
                    return false;
                }
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getPrincipal() instanceof AppUserDetails user && user.isMustChangePassword()) {
                    String path = req.getRequestURI().substring(req.getContextPath().length());
                    boolean allowed = path.startsWith("/profile/password") || path.equals("/logout") || path.startsWith("/error");
                    if (!allowed) {
                        resp.sendRedirect(req.getContextPath() + "/profile/password");
                        return false;
                    }
                }
                return true;
            }
        }).excludePathPatterns("/css/**", "/js/**", "/img/**");
    }
}
