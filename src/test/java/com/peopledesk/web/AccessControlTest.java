package com.peopledesk.web;

import com.peopledesk.auth.LoginSuccessHandler;
import com.peopledesk.config.SecurityConfig;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.notification.NotificationService;
import com.peopledesk.settings.SettingsService;
import com.peopledesk.user.UserController;
import com.peopledesk.user.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Proves the backend enforces roles; hiding menu items is not relied on. */
@WebMvcTest(UserController.class)
@Import(SecurityConfig.class)
class AccessControlTest {

    @Autowired MockMvc mvc;

    @MockBean UserService userService;
    @MockBean EmployeeRepository employeeRepository;
    @MockBean NotificationService notificationService;
    @MockBean SettingsService settingsService;
    @MockBean LoginSuccessHandler loginSuccessHandler;

    @Test
    void anonymousUserIsSentToLogin() throws Exception {
        mvc.perform(get("/users")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void employeeCannotOpenUserAdministration() throws Exception {
        mvc.perform(get("/users")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "HR")
    void hrCannotCreateAccountsOrChangeRoles() throws Exception {
        mvc.perform(post("/users/1/role").param("role", "ADMIN").with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void postWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/users/1/unlock")).andExpect(status().isForbidden());
    }
}
