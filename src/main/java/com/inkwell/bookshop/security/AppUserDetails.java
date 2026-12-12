package com.inkwell.bookshop.security;

import com.inkwell.bookshop.model.User;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * The logged-in user. Carries the database id and display name, so controllers can use
 * {@code @AuthenticationPrincipal AppUserDetails me} instead of looking the user up by
 * username on every request. Profile ids equal user ids.
 */
public class AppUserDetails implements UserDetails, CredentialsContainer {

    private final Long id;
    private final String username;
    private String password;
    private final String displayName;
    private final List<GrantedAuthority> authorities;

    public AppUserDetails(Long id, String username, String password, String displayName,
                          List<GrantedAuthority> authorities) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.displayName = displayName;
        this.authorities = List.copyOf(authorities);
    }

    public static AppUserDetails from(User user) {
        List<GrantedAuthority> authorities = user.getRoles().stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(role.getName()))
                .toList();
        return new AppUserDetails(user.getId(), user.getUsername(), user.getPassword(), user.getName(), authorities);
    }

    public Long getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** e.g. hasRole("CUSTOMER") */
    public boolean hasRole(String role) {
        String authority = "ROLE_" + role;
        return authorities.stream().anyMatch(a -> a.getAuthority().equals(authority));
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    // Called by Spring Security after login so the hash isn't kept in the session
    @Override
    public void eraseCredentials() {
        password = null;
    }
}
