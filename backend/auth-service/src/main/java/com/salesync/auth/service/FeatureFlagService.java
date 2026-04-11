package com.salesync.auth.service;

import com.salesync.auth.domain.AuditEventType;
import com.salesync.auth.domain.Branch;
import com.salesync.auth.domain.FeatureFlag;
import com.salesync.auth.domain.FeatureFlagKey;
import com.salesync.auth.domain.FeatureFlagOverride;
import com.salesync.auth.domain.RoleName;
import com.salesync.auth.repository.BranchRepository;
import com.salesync.auth.repository.FeatureFlagOverrideRepository;
import com.salesync.auth.repository.FeatureFlagRepository;
import com.salesync.auth.security.AuthUser;
import com.salesync.common.dto.BranchOverrideResponse;
import com.salesync.common.dto.FeatureFlagResponse;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class FeatureFlagService {

    private static final Logger log = LoggerFactory.getLogger(FeatureFlagService.class);

    private final FeatureFlagRepository flagRepository;
    private final FeatureFlagOverrideRepository overrideRepository;
    private final BranchRepository branchRepository;
    private final AuditService auditService;

    public FeatureFlagService(
            FeatureFlagRepository flagRepository,
            FeatureFlagOverrideRepository overrideRepository,
            BranchRepository branchRepository,
            AuditService auditService) {
        this.flagRepository = flagRepository;
        this.overrideRepository = overrideRepository;
        this.branchRepository = branchRepository;
        this.auditService = auditService;
    }

    // -----------------------------------------------------------------------
    // Query
    // -----------------------------------------------------------------------

    /**
     * Returns all known flags resolved for {@code branchId}.
     * Branch overrides are included only in the response for SUPER_ADMIN callers.
     */
    public List<FeatureFlagResponse> getAllFlags(Long branchId, AuthUser currentUser) {
        Map<String, FeatureFlag> globalByKey = flagRepository.findAll().stream()
                .collect(Collectors.toMap(FeatureFlag::getFlagKey, Function.identity()));

        boolean isSuperAdmin = currentUser.hasRole(RoleName.SUPER_ADMIN);

        return Arrays.stream(FeatureFlagKey.values())
                .map(flagKey -> buildResponse(flagKey, branchId, globalByKey, isSuperAdmin))
                .toList();
    }

    /**
     * Resolves a single flag for the given branch — the hot path called from
     * service-level guards and API endpoints that need a quick boolean check.
     *
     * Resolution order:
     *  1. Branch override (if branchId provided)
     *  2. Global flag value
     *  3. false  (safe default — unknown flags are off)
     */
    public boolean isEnabled(String key, Long branchId) {
        if (branchId != null) {
            Optional<FeatureFlagOverride> override =
                    overrideRepository.findByFlagKeyAndBranchId(key, branchId);
            if (override.isPresent()) {
                return override.get().isEnabled();
            }
        }
        return flagRepository.findByFlagKey(key)
                .map(FeatureFlag::isEnabled)
                .orElse(false);
    }

    // -----------------------------------------------------------------------
    // Mutations
    // -----------------------------------------------------------------------

    /** Toggle the global value for a flag (SUPER_ADMIN only — enforced in controller). */
    @Transactional
    public FeatureFlagResponse updateGlobalFlag(String key, boolean enabled, AuthUser currentUser) {
        FeatureFlag flag = flagRepository.findByFlagKey(key)
                .orElseThrow(() -> new EntityNotFoundException("Feature flag not found: " + key));

        flag.setEnabled(enabled);
        flag.setUpdatedAt(Instant.now());
        flagRepository.save(flag);

        auditService.log(AuditEventType.FEATURE_FLAG_UPDATED, currentUser,
                "FEATURE_FLAG", null, key,
                AuditService.details("enabled", enabled, "scope", "GLOBAL"));

        return buildResponse(FeatureFlagKey.valueOf(key), null,
                Map.of(key, flag), true);
    }

    /** Set or update a branch-level override. */
    @Transactional
    public FeatureFlagResponse setBranchOverride(
            String key, Long branchId, boolean enabled, AuthUser currentUser) {

        ensureBranchAccess(currentUser, branchId);
        requireKnownKey(key);

        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new EntityNotFoundException("Branch not found"));

        FeatureFlagOverride override = overrideRepository
                .findByFlagKeyAndBranchId(key, branchId)
                .orElseGet(() -> {
                    FeatureFlagOverride next = new FeatureFlagOverride();
                    next.setFlagKey(key);
                    next.setBranchId(branchId);
                    next.setCreatedAt(Instant.now());
                    return next;
                });

        override.setEnabled(enabled);
        override.setUpdatedAt(Instant.now());
        overrideRepository.save(override);

        auditService.log(AuditEventType.FEATURE_FLAG_OVERRIDE_SET, currentUser,
                branchId, "FEATURE_FLAG", null, key,
                AuditService.details("enabled", enabled, "branch", branch.getName()));

        Map<String, FeatureFlag> globalByKey = flagRepository.findAll().stream()
                .collect(Collectors.toMap(FeatureFlag::getFlagKey, Function.identity()));
        return buildResponse(FeatureFlagKey.valueOf(key), branchId, globalByKey,
                currentUser.hasRole(RoleName.SUPER_ADMIN));
    }

    /** Remove a branch-level override, reverting to the global value. */
    @Transactional
    public FeatureFlagResponse removeBranchOverride(
            String key, Long branchId, AuthUser currentUser) {

        ensureBranchAccess(currentUser, branchId);
        requireKnownKey(key);

        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new EntityNotFoundException("Branch not found"));

        overrideRepository.deleteByFlagKeyAndBranchId(key, branchId);

        auditService.log(AuditEventType.FEATURE_FLAG_OVERRIDE_REMOVED, currentUser,
                branchId, "FEATURE_FLAG", null, key,
                AuditService.details("branch", branch.getName()));

        Map<String, FeatureFlag> globalByKey = flagRepository.findAll().stream()
                .collect(Collectors.toMap(FeatureFlag::getFlagKey, Function.identity()));
        return buildResponse(FeatureFlagKey.valueOf(key), branchId, globalByKey,
                currentUser.hasRole(RoleName.SUPER_ADMIN));
    }

    // -----------------------------------------------------------------------
    // Internals
    // -----------------------------------------------------------------------

    private FeatureFlagResponse buildResponse(
            FeatureFlagKey flagKey,
            Long branchId,
            Map<String, FeatureFlag> globalByKey,
            boolean includeBranchOverrides) {

        String key = flagKey.name();
        FeatureFlag global = globalByKey.get(key);
        boolean globalEnabled = global != null && global.isEnabled();

        // Resolve branch override
        Boolean branchOverride = null;
        if (branchId != null) {
            branchOverride = overrideRepository.findByFlagKeyAndBranchId(key, branchId)
                    .map(FeatureFlagOverride::isEnabled)
                    .orElse(null);
        }

        boolean resolvedEnabled = branchOverride != null ? branchOverride : globalEnabled;

        // Branch overrides list — only for SUPER_ADMIN so managers can't enumerate other branches
        List<BranchOverrideResponse> overrides = includeBranchOverrides
                ? overrideRepository.findByFlagKey(key).stream()
                        .map(o -> {
                            String branchName = branchRepository.findById(o.getBranchId())
                                    .map(Branch::getName)
                                    .orElse("Deleted branch #" + o.getBranchId());
                            return new BranchOverrideResponse(o.getBranchId(), branchName, o.isEnabled());
                        })
                        .toList()
                : List.of();

        return new FeatureFlagResponse(
                key,
                flagKey.getDescription(),
                globalEnabled,
                branchOverride,
                resolvedEnabled,
                overrides);
    }

    private void ensureBranchAccess(AuthUser currentUser, Long targetBranchId) {
        if (currentUser.hasRole(RoleName.SUPER_ADMIN)) return;
        if (!targetBranchId.equals(currentUser.getBranchId())) {
            throw new AccessDeniedException("You can only manage feature flags for your own branch");
        }
    }

    private void requireKnownKey(String key) {
        try {
            FeatureFlagKey.valueOf(key);
        } catch (IllegalArgumentException e) {
            log.error("Unknown feature flag key requested: {}", key, e);
            throw new EntityNotFoundException("Unknown feature flag key: " + key);
        }
    }
}
