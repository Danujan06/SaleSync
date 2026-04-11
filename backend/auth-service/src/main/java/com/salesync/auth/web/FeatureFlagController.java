package com.salesync.auth.web;

import com.salesync.auth.security.AuthUser;
import com.salesync.auth.service.FeatureFlagService;
import com.salesync.common.dto.FeatureFlagResponse;
import com.salesync.common.dto.FeatureFlagUpdateRequest;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/feature-flags")
public class FeatureFlagController {

    private final FeatureFlagService featureFlagService;

    public FeatureFlagController(FeatureFlagService featureFlagService) {
        this.featureFlagService = featureFlagService;
    }

    /**
     * Returns all flags resolved for the given branch.
     * Any authenticated user can call this — the response is scoped to their branch.
     */
    @GetMapping
    public List<FeatureFlagResponse> getAllFlags(
            @AuthenticationPrincipal AuthUser currentUser,
            @RequestParam(required = false) Long branchId) {
        Long effectiveBranchId = resolveEffectiveBranchId(branchId, currentUser);
        return featureFlagService.getAllFlags(effectiveBranchId, currentUser);
    }

    /**
     * Toggle the global value of a flag.
     * Restricted to SUPER_ADMIN — affects all branches that have no override.
     */
    @PutMapping("/{key}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public FeatureFlagResponse updateGlobalFlag(
            @PathVariable String key,
            @RequestBody FeatureFlagUpdateRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return featureFlagService.updateGlobalFlag(key, request.enabled(), currentUser);
    }

    /**
     * Set or update a branch-level override.
     * SUPER_ADMIN can target any branch; BRANCH_MANAGER can only target their own.
     */
    @PutMapping("/{key}/branches/{branchId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER')")
    public FeatureFlagResponse setBranchOverride(
            @PathVariable String key,
            @PathVariable Long branchId,
            @RequestBody FeatureFlagUpdateRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return featureFlagService.setBranchOverride(key, branchId, request.enabled(), currentUser);
    }

    /**
     * Remove a branch-level override, reverting the flag to its global value for that branch.
     */
    @DeleteMapping("/{key}/branches/{branchId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER')")
    public FeatureFlagResponse removeBranchOverride(
            @PathVariable String key,
            @PathVariable Long branchId,
            @AuthenticationPrincipal AuthUser currentUser) {
        return featureFlagService.removeBranchOverride(key, branchId, currentUser);
    }

    // -----------------------------------------------------------------------

    private Long resolveEffectiveBranchId(Long requestedBranchId, AuthUser currentUser) {
        if (currentUser.hasRole(com.salesync.auth.domain.RoleName.SUPER_ADMIN)) {
            return requestedBranchId; // SUPER_ADMIN may pass any branchId (or null for global view)
        }
        return currentUser.getBranchId(); // everyone else always sees their own branch
    }
}
