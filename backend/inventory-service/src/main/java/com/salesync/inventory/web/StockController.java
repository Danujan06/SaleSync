package com.salesync.inventory.web;

import com.salesync.auth.security.AuthUser;
import com.salesync.common.dto.StockAdjustmentRequest;
import com.salesync.common.dto.StockLevelResponse;
import com.salesync.inventory.service.StockService;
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
@RequestMapping("/inventory/stock")
public class StockController {

    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @GetMapping
    public List<StockLevelResponse> stockLevels(
            @AuthenticationPrincipal AuthUser currentUser,
            @RequestParam(required = false) Long branchId) {
        return stockService.getStockLevels(currentUser, branchId);
    }

    @PostMapping("/adjust")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER', 'INVENTORY_STAFF')")
    public StockLevelResponse adjustStock(
            @Valid @RequestBody StockAdjustmentRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return stockService.adjustStock(request, currentUser);
    }
}

