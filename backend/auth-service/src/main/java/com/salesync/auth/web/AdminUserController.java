package com.salesync.auth.web;

import com.salesync.auth.security.AuthUser;
import com.salesync.auth.service.UserAdminService;
import com.salesync.common.dto.UserResponse;
import com.salesync.common.dto.UserSummaryResponse;
import com.salesync.common.dto.UserUpsertRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/users")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER')")
public class AdminUserController {

    private final UserAdminService userAdminService;

    public AdminUserController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    public UserSummaryResponse list(@AuthenticationPrincipal AuthUser currentUser) {
        return new UserSummaryResponse(userAdminService.listUsers(currentUser));
    }

    @PostMapping
    public UserResponse create(
            @Valid @RequestBody UserUpsertRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return userAdminService.createUser(request, currentUser);
    }

    @PutMapping("/{userId}")
    public UserResponse update(
            @PathVariable Long userId,
            @Valid @RequestBody UserUpsertRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return userAdminService.updateUser(userId, request, currentUser);
    }

    @DeleteMapping("/{userId}")
    public void deactivate(
            @PathVariable Long userId,
            @AuthenticationPrincipal AuthUser currentUser) {
        userAdminService.deactivateUser(userId, currentUser);
    }
}
