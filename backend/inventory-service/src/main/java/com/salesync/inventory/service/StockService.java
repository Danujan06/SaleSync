package com.salesync.inventory.service;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.AuditEventType;
import com.salesync.auth.domain.Branch;
import com.salesync.auth.repository.AppUserRepository;
import com.salesync.auth.security.AuthUser;
import com.salesync.auth.service.AuditService;
import com.salesync.common.dto.StockAdjustmentRequest;
import com.salesync.common.dto.StockLevelResponse;
import com.salesync.inventory.domain.MovementReferenceType;
import com.salesync.inventory.domain.MovementType;
import com.salesync.inventory.domain.Product;
import com.salesync.inventory.domain.ProductStock;
import com.salesync.inventory.repository.ProductStockRepository;
import jakarta.transaction.Transactional;
import java.util.Comparator;
import java.util.List;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class StockService {

    private final ProductStockRepository productStockRepository;
    private final InventoryAccessService inventoryAccessService;
    private final ProductService productService;
    private final StockMutationService stockMutationService;
    private final InventoryMapper inventoryMapper;
    private final AppUserRepository appUserRepository;
    private final AuditService auditService;

    public StockService(
            ProductStockRepository productStockRepository,
            InventoryAccessService inventoryAccessService,
            ProductService productService,
            StockMutationService stockMutationService,
            InventoryMapper inventoryMapper,
            AppUserRepository appUserRepository,
            AuditService auditService) {
        this.productStockRepository = productStockRepository;
        this.inventoryAccessService = inventoryAccessService;
        this.productService = productService;
        this.stockMutationService = stockMutationService;
        this.inventoryMapper = inventoryMapper;
        this.appUserRepository = appUserRepository;
        this.auditService = auditService;
    }

    public List<StockLevelResponse> getStockLevels(AuthUser currentUser, Long branchId) {
        Long resolvedBranchId = inventoryAccessService.resolveBranchId(branchId, currentUser);
        return productStockRepository.findByBranchId(resolvedBranchId).stream()
                .sorted(Comparator.comparing(stock -> stock.getProduct().getName(), String.CASE_INSENSITIVE_ORDER))
                .map(inventoryMapper::toStockLevelResponse)
                .toList();
    }

    @Transactional
    public StockLevelResponse adjustStock(StockAdjustmentRequest request, AuthUser currentUser) {
        Branch branch = inventoryAccessService.resolveBranchEntity(request.branchId(), currentUser);
        Product product = productService.requireProduct(request.productId());
        ProductStock currentStock = stockMutationService.ensureStock(product, branch, 0);
        AppUser actor = appUserRepository.findById(currentUser.getId()).orElseThrow();

        ProductStock updatedStock = stockMutationService.upsertStock(
                product,
                branch,
                request.quantityDelta(),
                currentStock.getReorderLevel(),
                MovementType.ADJUSTMENT,
                MovementReferenceType.MANUAL_ADJUSTMENT,
                null,
                null,
                request.reason(),
                actor);

        auditService.log(AuditEventType.STOCK_ADJUSTED, currentUser,
                branch.getId(), "PRODUCT", product.getId(), product.getName(),
                AuditService.details(
                        "quantityDelta", request.quantityDelta(),
                        "reason", request.reason(),
                        "newQuantity", updatedStock.getQuantity()));
        return inventoryMapper.toStockLevelResponse(updatedStock);
    }

    @Scheduled(cron = "0 0 * * * *")
    public void logLowStockSummary() {
        long lowStockCount = productStockRepository.findAll().stream()
                .filter(stock -> stock.getQuantity() <= stock.getReorderLevel())
                .count();
        if (lowStockCount > 0) {
            System.out.println("SaleSync low stock alert: " + lowStockCount + " product stocks are at or below reorder level.");
        }
    }
}
