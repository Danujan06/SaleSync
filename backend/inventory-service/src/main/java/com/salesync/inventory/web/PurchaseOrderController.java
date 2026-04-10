package com.salesync.inventory.web;

import com.salesync.auth.security.AuthUser;
import com.salesync.common.dto.PurchaseOrderRequest;
import com.salesync.common.dto.PurchaseOrderResponse;
import com.salesync.inventory.service.PurchaseOrderService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/inventory/purchase-orders")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    public PurchaseOrderController(PurchaseOrderService purchaseOrderService) {
        this.purchaseOrderService = purchaseOrderService;
    }

    @GetMapping
    public List<PurchaseOrderResponse> listPurchaseOrders(
            @AuthenticationPrincipal AuthUser currentUser,
            @RequestParam(required = false) Long branchId) {
        return purchaseOrderService.listPurchaseOrders(currentUser, branchId);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER', 'INVENTORY_STAFF')")
    public PurchaseOrderResponse createPurchaseOrder(
            @Valid @RequestBody PurchaseOrderRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return purchaseOrderService.createPurchaseOrder(request, currentUser);
    }
}
