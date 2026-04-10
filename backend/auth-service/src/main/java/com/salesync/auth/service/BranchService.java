package com.salesync.auth.service;

import com.salesync.auth.repository.BranchRepository;
import com.salesync.common.dto.BranchResponse;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class BranchService {

    private final BranchRepository branchRepository;

    public BranchService(BranchRepository branchRepository) {
        this.branchRepository = branchRepository;
    }

    public List<BranchResponse> listBranches() {
        return branchRepository.findAll().stream()
                .map(branch -> new BranchResponse(
                        branch.getId(),
                        branch.getCode(),
                        branch.getName(),
                        branch.getAddress(),
                        branch.getPhone()))
                .toList();
    }
}

