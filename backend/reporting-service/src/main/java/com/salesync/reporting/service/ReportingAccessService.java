package com.salesync.reporting.service;

import com.salesync.auth.domain.Branch;
import com.salesync.auth.domain.RoleName;
import com.salesync.auth.repository.BranchRepository;
import com.salesync.auth.security.AuthUser;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class ReportingAccessService {

    private final BranchRepository branchRepository;

    public ReportingAccessService(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    public Long resolveBranchScope(Long requestedBranchId, AuthUser currentUser) {
        if (currentUser.hasRole(RoleName.SUPER_ADMIN)) {
            if (requestedBranchId != null) {
                requireBranch(requestedBranchId);
            }
            return requestedBranchId;
        }

        Long branchId = currentUser.getBranchId();
        if (branchId == null) {
            throw new AccessDeniedException("Current user is not assigned to a branch");
        }
        if (requestedBranchId != null && !requestedBranchId.equals(branchId)) {
            throw new AccessDeniedException("You can only access reports for your own branch");
        }
        requireBranch(branchId);
        return branchId;
    }

    public Branch requireBranch(Long branchId) {
        return branchRepository.findById(branchId)
                .orElseThrow(() -> new EntityNotFoundException("Branch not found"));
    }
}
