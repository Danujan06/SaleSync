package com.salesync.auth.service;

import com.salesync.auth.domain.AppUser;
import com.salesync.common.dto.UserResponse;
import java.util.LinkedHashSet;
import org.springframework.stereotype.Component;

@Component
public class AuthMapper {

    public UserResponse toUserResponse(AppUser user) {
        return new UserResponse(
                user.getId(),
                user.getBranch() != null ? user.getBranch().getId() : null,
                user.getBranch() != null ? user.getBranch().getName() : null,
                user.getUsername(),
                user.getFullName(),
                user.getEmail(),
                user.isActive(),
                user.getRoles().stream()
                        .map(role -> role.getName().name())
                        .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new)));
    }
}

