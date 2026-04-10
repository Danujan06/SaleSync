package com.salesync.inventory.service;

import com.salesync.auth.domain.Branch;
import com.salesync.auth.domain.RoleName;
import com.salesync.auth.repository.BranchRepository;
import com.salesync.auth.security.AuthUser;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class InventoryAccessService {

    private final BranchRepository branchRepository;

    public InventoryAccessService(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    public Long resolveBranchId(Long requestedBranchId, AuthUser currentUser) {
        if (currentUser.hasRole(RoleName.SUPER_ADMIN)) {
            if (requestedBranchId != null) {
                ensureBranchExists(requestedBranchId);
                return requestedBranchId;
            }
            if (currentUser.getBranchId() != null) {
                ensureBranchExists(currentUser.getBranchId());
                return currentUser.getBranchId();
            }
            throw new IllegalArgumentException("Branch is required");
        }

        Long branchId = currentUser.getBranchId();
        if (branchId == null) {
            throw new AccessDeniedException("Current user is not assigned to a branch");
        }
        if (requestedBranchId != null && !requestedBranchId.equals(branchId)) {
            throw new AccessDeniedException("You can only access your own branch");
        }
        ensureBranchExists(branchId);
        return branchId;
    }

    public Branch resolveBranchEntity(Long requestedBranchId, AuthUser currentUser) {
        Long branchId = resolveBranchId(requestedBranchId, currentUser);
        return branchRepository.findById(branchId)
                .orElseThrow(() -> new EntityNotFoundException("Branch not found"));
    }

    public Branch requireBranch(Long branchId) {
        return branchRepository.findById(branchId)
                .orElseThrow(() -> new EntityNotFoundException("Branch not found"));
    }

    private void ensureBranchExists(Long branchId) {
        if (!branchRepository.existsById(branchId)) {
            throw new EntityNotFoundException("Branch not found");
        }
    }
}

