package com.salesync.auth.security;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.Role;
import com.salesync.auth.domain.RoleName;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class AuthUser implements UserDetails {

    private final Long id;
    private final Long branchId;
    private final String username;
    private final String password;
    private final boolean active;
    private final Set<RoleName> roles;
    private final Collection<? extends GrantedAuthority> authorities;

    public AuthUser(AppUser user) {
        this.id = user.getId();
        this.branchId = user.getBranch() != null ? user.getBranch().getId() : null;
        this.username = user.getUsername();
        this.password = user.getPasswordHash();
        this.active = user.isActive();
        this.roles = user.getRoles().stream().map(Role::getName).collect(Collectors.toSet());
        this.authorities = roles.stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
                .toList();
    }

    public Long getId() {
        return id;
    }

    public Long getBranchId() {
        return branchId;
    }

    public Set<RoleName> getRoleNames() {
        return roles;
    }

    public boolean hasRole(RoleName roleName) {
        return roles.contains(roleName);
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

    @Override
    public boolean isAccountNonExpired() {
        return active;
    }

    @Override
    public boolean isAccountNonLocked() {
        return active;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return active;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }
}

