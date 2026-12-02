package com.peopledesk.auth;

import com.peopledesk.user.AppUser;
import com.peopledesk.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Login accepts either the username or the registered email. */
@Service
@RequiredArgsConstructor
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        String id = identifier == null ? "" : identifier.trim();
        AppUser user = users.findByUsernameIgnoreCase(id)
                .or(() -> users.findByEmailIgnoreCase(id))
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
        return new AppUserDetails(user);
    }
}
