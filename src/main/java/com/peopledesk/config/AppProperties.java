package com.peopledesk.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.HashMap;
import java.util.Map;

/** Typed access to everything under "peopledesk.*" in application.yml. */
@ConfigurationProperties(prefix = "peopledesk")
@Getter
@Setter
public class AppProperties {

    private String baseUrl = "http://localhost:8080";
    private String uploadDir = "./uploads";
    private Admin admin = new Admin();
    private Security security = new Security();
    private Sms sms = new Sms();
    private Mail mail = new Mail();

    @Getter @Setter
    public static class Admin {
        private String username = "";
        private String email = "";
        private String password = "";
    }

    @Getter @Setter
    public static class Security {
        private int maxFailedAttempts = 5;
        private int lockoutMinutes = 15;
        private int resetTokenMinutes = 30;
        private int setPasswordHours = 24;
        /** Login always needs the emailed code. Only switch off (LOGIN_OTP_REQUIRED=false) for emergencies. */
        private boolean loginOtpRequired = true;
    }

    @Getter @Setter
    public static class Sms {
        private String mode = "mock";
        private Msg91 msg91 = new Msg91();
    }

    @Getter @Setter
    public static class Msg91 {
        private String authKey = "";
        private String baseUrl = "https://control.msg91.com/api/v5/flow";
        private Map<String, String> templates = new HashMap<>();
    }

    @Getter @Setter
    public static class Mail {
        private String mode = "log";
        private String from = "no-reply@peopledesk.local";
    }
}
