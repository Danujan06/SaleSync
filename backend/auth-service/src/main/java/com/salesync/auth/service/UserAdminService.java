package com.salesync.auth.service;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.AuditEventType;
import com.salesync.auth.domain.Branch;
import com.salesync.auth.domain.Role;
import com.salesync.auth.domain.RoleName;
import com.salesync.auth.repository.AppUserRepository;
import com.salesync.auth.repository.BranchRepository;
import com.salesync.auth.repository.RoleRepository;
import com.salesync.auth.security.AuthUser;
import com.salesync.common.dto.UserResponse;
import com.salesync.common.dto.UserUpsertRequest;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class UserAdminService {

    private final AppUserRepository appUserRepository;
    private final BranchRepository branchRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthMapper authMapper;
    private final AuditService auditService;
    private final RefreshTokenService refreshTokenService;

    public UserAdminService(
            AppUserRepository appUserRepository,
            BranchRepository branchRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            AuthMapper authMapper,
            AuditService auditService,
            RefreshTokenService refreshTokenService) {
        this.refreshTokenService = refreshTokenService;
        this.appUserRepository = appUserRepository;
        this.branchRepository = branchRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.authMapper = authMapper;
        this.auditService = auditService;
    }

    public List<UserResponse> listUsers(AuthUser currentUser) {
        List<AppUser> users = currentUser.hasRole(RoleName.SUPER_ADMIN)
                ? appUserRepository.findAll()
                : appUserRepository.findAllByBranchIdOrderByFullNameAsc(currentUser.getBranchId());

        return users.stream()
                .sorted(Comparator.comparing(AppUser::getFullName, String.CASE_INSENSITIVE_ORDER))
                .map(authMapper::toUserResponse)
                .toList();
    }

    @Transactional
    public UserResponse createUser(UserUpsertRequest request, AuthUser currentUser) {
        validateCreateRequest(request, currentUser);

        AppUser user = new AppUser();
        applyFields(user, request, true, currentUser);
        AppUser saved = appUserRepository.save(user);

        auditService.log(AuditEventType.USER_CREATED, currentUser,
                request.branchId(), "USER", saved.getId(), saved.getUsername(),
                AuditService.details(
                        "username", saved.getUsername(),
                        "roles", request.roles().toString(),
                        "branchId", request.branchId()));
        return authMapper.toUserResponse(saved);
    }

    @Transactional
    public UserResponse updateUser(Long userId, UserUpsertRequest request, AuthUser currentUser) {
        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
        ensureCanManageUser(currentUser, user);
        validateUpdateRequest(userId, request, currentUser);

        applyFields(user, request, false, currentUser);
        AppUser saved = appUserRepository.save(user);
        if (!saved.isActive()) {
            refreshTokenService.revokeAllActiveTokens(saved.getId());
        }

        auditService.log(AuditEventType.USER_UPDATED, currentUser,
                request.branchId(), "USER", saved.getId(), saved.getUsername(),
                AuditService.details(
                        "username", saved.getUsername(),
                        "roles", request.roles().toString(),
                        "active", request.active()));
        return authMapper.toUserResponse(saved);
    }

    @Transactional
    public void deactivateUser(Long userId, AuthUser currentUser) {
        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
        ensureCanManageUser(currentUser, user);

        if (currentUser.getId().equals(user.getId())) {
            throw new AccessDeniedException("You cannot deactivate your own account");
        }

        user.setActive(false);
        appUserRepository.save(user);
        refreshTokenService.revokeAllActiveTokens(user.getId());

        auditService.log(AuditEventType.USER_DEACTIVATED, currentUser,
                user.getBranch() != null ? user.getBranch().getId() : null,
                "USER", user.getId(), user.getUsername(), null);
    }

    private void applyFields(AppUser user, UserUpsertRequest request, boolean creating, AuthUser currentUser) {
        Branch branch = branchRepository.findById(request.branchId())
                .orElseThrow(() -> new EntityNotFoundException("Branch not found"));
        ensureBranchAccess(currentUser, branch.getId());

        Set<RoleName> roleNames = parseRoles(request.roles());
        ensureRoleAssignmentAllowed(currentUser, roleNames);

        user.setBranch(branch);
        user.setUsername(request.username().trim());
        user.setFullName(request.fullName().trim());
        user.setEmail(StringUtils.hasText(request.email()) ? request.email().trim().toLowerCase() : null);
        user.setActive(request.active());

        if (creating || StringUtils.hasText(request.password())) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }

        List<Role> roles = roleRepository.findAllByNameIn(roleNames);
        if (roles.size() != roleNames.size()) {
            throw new IllegalArgumentException("One or more roles are invalid");
        }
        user.getRoles().clear();
        user.getRoles().addAll(roles);
    }

    private void validateCreateRequest(UserUpsertRequest request, AuthUser currentUser) {
        ensureBranchAccess(currentUser, request.branchId());
        if (!StringUtils.hasText(request.password())) {
            throw new IllegalArgumentException("Password is required for new users");
        }
        if (appUserRepository.existsByUsernameIgnoreCase(request.username().trim())) {
            throw new IllegalArgumentException("Username already exists");
        }
        if (StringUtils.hasText(request.email())
                && appUserRepository.existsByEmailIgnoreCase(request.email().trim())) {
            throw new IllegalArgumentException("Email already exists");
        }
    }

    private void validateUpdateRequest(Long userId, UserUpsertRequest request, AuthUser currentUser) {
        ensureBranchAccess(currentUser, request.branchId());
        if (appUserRepository.existsByUsernameIgnoreCaseAndIdNot(request.username().trim(), userId)) {
            throw new IllegalArgumentException("Username already exists");
        }
        if (StringUtils.hasText(request.email())
                && appUserRepository.existsByEmailIgnoreCaseAndIdNot(request.email().trim(), userId)) {
            throw new IllegalArgumentException("Email already exists");
        }
    }

    private Set<RoleName> parseRoles(Set<String> roles) {
        return roles.stream()
                .map(String::trim)
                .map(String::toUpperCase)
                .map(RoleName::valueOf)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }

    private void ensureCanManageUser(AuthUser currentUser, AppUser user) {
        ensureBranchAccess(currentUser, user.getBranch() != null ? user.getBranch().getId() : null);
        if (!currentUser.hasRole(RoleName.SUPER_ADMIN)
                && user.getRoles().stream().anyMatch(role -> role.getName() == RoleName.SUPER_ADMIN)) {
            throw new AccessDeniedException("Only super admins can manage super admin accounts");
        }
    }

    private void ensureBranchAccess(AuthUser currentUser, Long branchId) {
        if (!currentUser.hasRole(RoleName.SUPER_ADMIN) && (branchId == null || !branchId.equals(currentUser.getBranchId()))) {
            throw new AccessDeniedException("You can only manage users in your own branch");
        }
    }

    private void ensureRoleAssignmentAllowed(AuthUser currentUser, Set<RoleName> roleNames) {
        if (!currentUser.hasRole(RoleName.SUPER_ADMIN) && roleNames.contains(RoleName.SUPER_ADMIN)) {
            throw new AccessDeniedException("Only super admins can assign the SUPER_ADMIN role");
        }
    }
}
