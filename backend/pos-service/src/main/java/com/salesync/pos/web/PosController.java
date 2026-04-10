package com.salesync.pos.web;

import com.salesync.auth.security.AuthUser;
import com.salesync.common.dto.ReturnRequest;
import com.salesync.common.dto.TransactionRequest;
import com.salesync.common.dto.TransactionResponse;
import com.salesync.pos.service.PosService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/pos")
public class PosController {

    private final PosService posService;

    public PosController(PosService posService) {
        this.posService = posService;
    }

    @GetMapping("/transactions")
    public List<TransactionResponse> listTransactions(
            @AuthenticationPrincipal AuthUser currentUser,
            @RequestParam(required = false) Long branchId) {
        return posService.listTransactions(currentUser, branchId);
    }

    @PostMapping("/transactions")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER', 'CASHIER')")
    public TransactionResponse createTransaction(
            @Valid @RequestBody TransactionRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return posService.createTransaction(request, currentUser);
    }

    @GetMapping("/transactions/{transactionId}")
    public TransactionResponse getTransaction(
            @PathVariable Long transactionId,
            @AuthenticationPrincipal AuthUser currentUser) {
        return posService.getTransaction(transactionId, currentUser);
    }

    @PutMapping("/transactions/{transactionId}/void")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER')")
    public TransactionResponse voidTransaction(
            @PathVariable Long transactionId,
            @AuthenticationPrincipal AuthUser currentUser) {
        return posService.voidTransaction(transactionId, currentUser);
    }

    @PostMapping("/returns")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER', 'CASHIER')")
    public TransactionResponse processReturn(
            @Valid @RequestBody ReturnRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return posService.processReturn(request, currentUser);
    }
}
