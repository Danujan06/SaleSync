package com.salesync.auth.service;

import org.springframework.security.authentication.DisabledException;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.AuditEventType;
import com.salesync.auth.domain.RefreshToken;
import com.salesync.auth.repository.AppUserRepository;
import com.salesync.auth.security.AuthUser;
import com.salesync.auth.security.JwtService;
import com.salesync.common.dto.AuthRequest;
import com.salesync.common.dto.AuthResponse;
import com.salesync.common.dto.RefreshTokenRequest;
import com.salesync.common.dto.UserResponse;
import jakarta.transaction.Transactional;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final AuthenticationManager authenticationManager;
    private final AppUserRepository appUserRepository;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AuthMapper authMapper;
    private final AuditService auditService;

    public AuthService(
            AuthenticationManager authenticationManager,
            AppUserRepository appUserRepository,
            JwtService jwtService,
            RefreshTokenService refreshTokenService,
            AuthMapper authMapper,
            AuditService auditService) {
        this.authenticationManager = authenticationManager;
        this.appUserRepository = appUserRepository;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.authMapper = authMapper;
        this.auditService = auditService;
    }

    @Transactional
    public AuthResponse login(AuthRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        } catch (AuthenticationException ex) {
            log.warn("Authentication failed for user '{}': {}", request.username(), ex.getMessage());
            auditService.logFailure(AuditEventType.LOGIN_FAILURE, request.username(), ex.getMessage());
            throw ex;
        }

        AuthUser authUser = (AuthUser) authentication.getPrincipal();
        AppUser user = appUserRepository.findById(authUser.getId()).orElseThrow();
        refreshTokenService.revokeAllActiveTokens(user.getId());
        RefreshToken refreshToken = refreshTokenService.createToken(user);

        auditService.log(AuditEventType.LOGIN_SUCCESS, authUser, "USER", authUser.getId(), authUser.getUsername(), null);

        return new AuthResponse(
                jwtService.generateAccessToken(authUser),
                refreshToken.getToken(),
                authMapper.toUserResponse(user));
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        RefreshToken refreshToken = refreshTokenService.verify(request.refreshToken());
        AppUser user = refreshToken.getUser();
        if (!user.isActive()) {
            throw new DisabledException("This account has been deactivated");
        }
        AuthUser authUser = new AuthUser(user);

        refreshTokenService.revokeAllActiveTokens(user.getId());
        RefreshToken rotatedToken = refreshTokenService.createToken(user);

        auditService.log(AuditEventType.TOKEN_REFRESHED, authUser, "USER", authUser.getId(), authUser.getUsername(), null);

        return new AuthResponse(
                jwtService.generateAccessToken(authUser),
                rotatedToken.getToken(),
                authMapper.toUserResponse(user));
    }

    @Transactional
    public void logout(String refreshToken, AuthUser currentUser) {
        refreshTokenService.revoke(refreshToken);
        auditService.log(AuditEventType.LOGOUT, currentUser, "USER", currentUser.getId(), currentUser.getUsername(), null);
    }

    public UserResponse currentUser(AuthUser user) {
        AppUser appUser = appUserRepository.findById(user.getId()).orElseThrow();
        return authMapper.toUserResponse(appUser);
    }
}

