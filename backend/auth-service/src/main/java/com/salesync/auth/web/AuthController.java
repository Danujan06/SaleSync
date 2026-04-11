package com.salesync.auth.web;

import com.salesync.auth.security.AuthUser;
import com.salesync.auth.service.AuthService;
import com.salesync.common.dto.AuthRequest;
import com.salesync.common.dto.AuthResponse;
import com.salesync.common.dto.LogoutRequest;
import com.salesync.common.dto.RefreshTokenRequest;
import com.salesync.common.dto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody AuthRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/logout")
    public void logout(@Valid @RequestBody LogoutRequest request, @AuthenticationPrincipal AuthUser currentUser) {
        authService.logout(request.refreshToken(), currentUser);
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthUser user) {
        return authService.currentUser(user);
    }
}

