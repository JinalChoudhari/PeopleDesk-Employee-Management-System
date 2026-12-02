package com.peopledesk.auth;

import com.peopledesk.user.AppUser;
import com.peopledesk.user.Role;
import lombok.Getter;
import lombok.Setter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** The signed-in user as Spring Security sees them (kept small; no password after login). */
@Getter
public class AppUserDetails implements UserDetails {

    private final Long id;
    private final String username;
    private final String passwordHash;
    private final Role role;
    private final boolean enabled;
    private final LocalDateTime lockedUntil;
    private final Long employeeId;
    private final String displayName;

    @Setter
    private boolean mustChangePassword;

    public AppUserDetails(AppUser user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.passwordHash = user.getPasswordHash();
        this.role = user.getRole();
        this.enabled = user.isEnabled();
        this.lockedUntil = user.getLockedUntil();
        this.employeeId = user.getEmployee() != null ? user.getEmployee().getId() : null;
        this.displayName = user.getDisplayName();
        this.mustChangePassword = user.isMustChangePassword();
    }

    public boolean isAdmin() { return role == Role.ADMIN; }

    public boolean isAdminOrHr() { return role == Role.ADMIN || role == Role.HR; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() { return passwordHash; }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return lockedUntil == null || lockedUntil.isBefore(LocalDateTime.now()); }

    @Override
    public boolean isCredentialsNonExpired() { return true; }
}
