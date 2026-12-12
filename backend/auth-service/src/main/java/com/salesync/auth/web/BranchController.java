package com.salesync.auth.web;

import com.salesync.auth.security.AuthUser;
import com.salesync.auth.service.BranchService;
import com.salesync.common.dto.BranchResponse;
import com.salesync.common.dto.BranchSettingsRequest;
import com.salesync.common.dto.BranchSettingsResponse;
import com.salesync.common.dto.BranchUpsertRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/branches")
public class BranchController {

    private final BranchService branchService;

    public BranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    @GetMapping
    public List<BranchResponse> listBranches() {
        return branchService.listBranches();
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public BranchResponse createBranch(
            @Valid @RequestBody BranchUpsertRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return branchService.createBranch(request, currentUser);
    }

    @PutMapping("/{branchId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public BranchResponse updateBranch(
            @PathVariable Long branchId,
            @Valid @RequestBody BranchUpsertRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return branchService.updateBranch(branchId, request, currentUser);
    }

    @GetMapping("/{branchId}/settings")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER')")
    public BranchSettingsResponse getBranchSettings(
            @PathVariable Long branchId,
            @AuthenticationPrincipal AuthUser currentUser) {
        return branchService.getBranchSettings(branchId, currentUser);
    }

    @PutMapping("/{branchId}/settings")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER')")
    public BranchSettingsResponse updateBranchSettings(
            @PathVariable Long branchId,
            @Valid @RequestBody BranchSettingsRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return branchService.updateBranchSettings(branchId, request, currentUser);
    }
}
