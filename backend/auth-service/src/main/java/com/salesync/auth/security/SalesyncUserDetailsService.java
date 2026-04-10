package com.salesync.auth.security;

import com.salesync.auth.repository.AppUserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class SalesyncUserDetailsService implements UserDetailsService {

    private final AppUserRepository appUserRepository;

    public SalesyncUserDetailsService(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        return appUserRepository.findByUsernameIgnoreCase(username)
                .map(AuthUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid username or password"));
    }
}

