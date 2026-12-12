package com.salesync.inventory.service;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.AuditEventType;
import com.salesync.auth.domain.Branch;
import com.salesync.auth.repository.AppUserRepository;
import com.salesync.auth.security.AuthUser;
import com.salesync.auth.domain.FeatureFlagKey;
import com.salesync.auth.service.AuditService;
import com.salesync.auth.service.FeatureFlagService;
import com.salesync.inventory.domain.ProductStock;
import com.salesync.common.dto.PurchaseOrderRequest;
import com.salesync.common.dto.PurchaseOrderResponse;
import com.salesync.inventory.domain.MovementReferenceType;
import com.salesync.inventory.domain.MovementType;
import com.salesync.inventory.domain.Product;
import com.salesync.inventory.domain.PurchaseOrder;
import com.salesync.inventory.domain.PurchaseOrderItem;
import com.salesync.inventory.domain.PurchaseOrderStatus;
import com.salesync.inventory.repository.PurchaseOrderRepository;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PurchaseOrderService {

    private static final Logger log = LoggerFactory.getLogger(PurchaseOrderService.class);

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierService supplierService;
    private final ProductService productService;
    private final InventoryAccessService inventoryAccessService;
    private final InventoryMapper inventoryMapper;
    private final StockMutationService stockMutationService;
    private final AppUserRepository appUserRepository;
    private final AuditService auditService;
    private final FeatureFlagService featureFlagService;

    public PurchaseOrderService(
            PurchaseOrderRepository purchaseOrderRepository,
            SupplierService supplierService,
            ProductService productService,
            InventoryAccessService inventoryAccessService,
            InventoryMapper inventoryMapper,
            StockMutationService stockMutationService,
            AppUserRepository appUserRepository,
            AuditService auditService,
            FeatureFlagService featureFlagService) {
        this.featureFlagService = featureFlagService;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierService = supplierService;
        this.productService = productService;
        this.inventoryAccessService = inventoryAccessService;
        this.inventoryMapper = inventoryMapper;
        this.stockMutationService = stockMutationService;
        this.appUserRepository = appUserRepository;
        this.auditService = auditService;
    }

    @Transactional
    public List<PurchaseOrderResponse> listPurchaseOrders(AuthUser currentUser, Long branchId) {
        Long resolvedBranchId = inventoryAccessService.resolveBranchId(branchId, currentUser);
        return purchaseOrderRepository.findByBranchIdOrderByCreatedAtDesc(resolvedBranchId).stream()
                .map(inventoryMapper::toPurchaseOrderResponse)
                .toList();
    }

    @Transactional
    public PurchaseOrderResponse createPurchaseOrder(PurchaseOrderRequest request, AuthUser currentUser) {
        log.info("Creating purchase order for branch ID: {} from supplier ID: {}", request.branchId(), request.supplierId());
        Branch branch = inventoryAccessService.resolveBranchEntity(request.branchId(), currentUser);
        if (!featureFlagService.isEnabled(FeatureFlagKey.INVENTORY_PURCHASE_ORDERS.name(), branch.getId())) {
            throw new IllegalArgumentException("Purchase orders are disabled for this branch");
        }
        AppUser actor = appUserRepository.findById(currentUser.getId()).orElseThrow();

        PurchaseOrder purchaseOrder = new PurchaseOrder();
        purchaseOrder.setSupplier(supplierService.requireSupplier(request.supplierId()));
        purchaseOrder.setBranch(branch);
        purchaseOrder.setStatus(PurchaseOrderStatus.RECEIVED);
        purchaseOrder.setCreatedBy(actor);
        purchaseOrder.setCreatedAt(Instant.now());
        purchaseOrder.setTotalAmount(BigDecimal.ZERO);

        BigDecimal total = BigDecimal.ZERO;

        for (var requestItem : request.items()) {
            Product product = productService.requireProduct(requestItem.productId());

            PurchaseOrderItem item = new PurchaseOrderItem();
            item.setPurchaseOrder(purchaseOrder);
            item.setProduct(product);
            item.setQuantity(requestItem.quantity());
            item.setUnitCost(requestItem.unitCost());
            purchaseOrder.getItems().add(item);

            total = total.add(requestItem.unitCost().multiply(BigDecimal.valueOf(requestItem.quantity())));
        }

        purchaseOrder.setTotalAmount(total);
        PurchaseOrder savedOrder = purchaseOrderRepository.save(purchaseOrder);

        for (PurchaseOrderItem item : savedOrder.getItems()) {
            // Keep the existing reorder level; passing 0 here used to wipe it on every receipt.
            ProductStock currentStock = stockMutationService.ensureStock(item.getProduct(), branch);
            stockMutationService.upsertStock(
                    item.getProduct(),
                    branch,
                    item.getQuantity(),
                    currentStock.getReorderLevel(),
                    MovementType.PURCHASE,
                    MovementReferenceType.PURCHASE_ORDER_ITEM,
                    item.getId(),
                    null,
                    "Purchase order received",
                    actor);
        }

        PurchaseOrderResponse response = inventoryMapper.toPurchaseOrderResponse(savedOrder);
        auditService.log(AuditEventType.PURCHASE_ORDER_CREATED, currentUser,
                branch.getId(), "PURCHASE_ORDER", savedOrder.getId(), null,
                AuditService.details(
                        "supplier", savedOrder.getSupplier().getName(),
                        "items", request.items().size(),
                        "total", savedOrder.getTotalAmount()));
        return response;
    }
}
