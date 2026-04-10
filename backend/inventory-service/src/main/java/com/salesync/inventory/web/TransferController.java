package com.salesync.inventory.web;

import com.salesync.auth.security.AuthUser;
import com.salesync.common.dto.TransferRequest;
import com.salesync.common.dto.TransferResponse;
import com.salesync.inventory.service.TransferService;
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
@RequestMapping("/inventory/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @GetMapping
    public List<TransferResponse> listTransfers(@AuthenticationPrincipal AuthUser currentUser) {
        return transferService.listTransfers(currentUser);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER', 'INVENTORY_STAFF')")
    public TransferResponse createTransfer(
            @Valid @RequestBody TransferRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return transferService.createTransfer(request, currentUser);
    }

    @PutMapping("/{transferId}/approve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER')")
    public TransferResponse approveTransfer(
            @PathVariable Long transferId,
            @AuthenticationPrincipal AuthUser currentUser) {
        return transferService.approveTransfer(transferId, currentUser);
    }
}

