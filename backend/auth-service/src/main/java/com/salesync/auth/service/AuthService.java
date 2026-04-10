package com.salesync.auth.service;

import com.salesync.auth.domain.AppUser;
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
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final AppUserRepository appUserRepository;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AuthMapper authMapper;

    public AuthService(
            AuthenticationManager authenticationManager,
            AppUserRepository appUserRepository,
            JwtService jwtService,
            RefreshTokenService refreshTokenService,
            AuthMapper authMapper) {
        this.authenticationManager = authenticationManager;
        this.appUserRepository = appUserRepository;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.authMapper = authMapper;
    }

    @Transactional
    public AuthResponse login(AuthRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password()));

        AuthUser authUser = (AuthUser) authentication.getPrincipal();
        AppUser user = appUserRepository.findById(authUser.getId()).orElseThrow();
        refreshTokenService.revokeAllActiveTokens(user.getId());
        RefreshToken refreshToken = refreshTokenService.createToken(user);

        return new AuthResponse(
                jwtService.generateAccessToken(authUser),
                refreshToken.getToken(),
                authMapper.toUserResponse(user));
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        RefreshToken refreshToken = refreshTokenService.verify(request.refreshToken());
        AppUser user = refreshToken.getUser();
        AuthUser authUser = new AuthUser(user);

        refreshTokenService.revokeAllActiveTokens(user.getId());
        RefreshToken rotatedToken = refreshTokenService.createToken(user);

        return new AuthResponse(
                jwtService.generateAccessToken(authUser),
                rotatedToken.getToken(),
                authMapper.toUserResponse(user));
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    public UserResponse currentUser(AuthUser user) {
        AppUser appUser = appUserRepository.findById(user.getId()).orElseThrow();
        return authMapper.toUserResponse(appUser);
    }
}

