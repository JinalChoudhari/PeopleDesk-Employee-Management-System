package com.peopledesk.auth;

import com.peopledesk.common.BusinessException;
import com.peopledesk.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** After a correct password every user must also enter the code emailed to them (compulsory second step). */
@Component
@RequiredArgsConstructor
public class LoginSuccessHandler implements AuthenticationSuccessHandler {

    public static final String OTP_PENDING = "OTP_PENDING";

    private final AppProperties props;
    private final OtpService otp;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        if (props.getSecurity().isLoginOtpRequired() && authentication.getPrincipal() instanceof AppUserDetails user) {
            request.getSession().setAttribute(OTP_PENDING, Boolean.TRUE);
            try {
                otp.send(user.getId());
            } catch (BusinessException ignored) {
                // a code was sent moments ago; the user can still enter it or press "Resend"
            }
            response.sendRedirect(request.getContextPath() + "/login/otp");
            return;
        }
        response.sendRedirect(request.getContextPath() + "/dashboard");
    }
}
