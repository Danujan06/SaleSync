package com.salesync.inventory.service;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.AuditEventType;
import com.salesync.auth.domain.Branch;
import com.salesync.auth.domain.RoleName;
import com.salesync.auth.repository.AppUserRepository;
import com.salesync.auth.security.AuthUser;
import com.salesync.auth.domain.FeatureFlagKey;
import com.salesync.auth.service.AuditService;
import com.salesync.auth.service.FeatureFlagService;
import java.util.LinkedHashMap;
import java.util.Map;
import com.salesync.common.dto.TransferRequest;
import com.salesync.common.dto.TransferResponse;
import com.salesync.inventory.domain.MovementReferenceType;
import com.salesync.inventory.domain.MovementType;
import com.salesync.inventory.domain.Product;
import com.salesync.inventory.domain.ProductStock;
import com.salesync.inventory.domain.StockTransfer;
import com.salesync.inventory.domain.StockTransferItem;
import com.salesync.inventory.domain.TransferStatus;
import com.salesync.inventory.repository.StockTransferRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class TransferService {

    private static final Logger log = LoggerFactory.getLogger(TransferService.class);

    private final StockTransferRepository stockTransferRepository;
    private final InventoryAccessService inventoryAccessService;
    private final ProductService productService;
    private final StockMutationService stockMutationService;
    private final InventoryMapper inventoryMapper;
    private final AppUserRepository appUserRepository;
    private final AuditService auditService;
    private final FeatureFlagService featureFlagService;

    public TransferService(
            StockTransferRepository stockTransferRepository,
            InventoryAccessService inventoryAccessService,
            ProductService productService,
            StockMutationService stockMutationService,
            InventoryMapper inventoryMapper,
            AppUserRepository appUserRepository,
            AuditService auditService,
            FeatureFlagService featureFlagService) {
        this.featureFlagService = featureFlagService;
        this.stockTransferRepository = stockTransferRepository;
        this.inventoryAccessService = inventoryAccessService;
        this.productService = productService;
        this.stockMutationService = stockMutationService;
        this.inventoryMapper = inventoryMapper;
        this.appUserRepository = appUserRepository;
        this.auditService = auditService;
    }

    @Transactional
    public List<TransferResponse> listTransfers(AuthUser currentUser) {
        List<StockTransfer> transfers = currentUser.hasRole(RoleName.SUPER_ADMIN)
                ? stockTransferRepository.findAllByOrderByCreatedAtDesc()
                : stockTransferRepository.findByFromBranchIdOrToBranchIdOrderByCreatedAtDesc(
                        currentUser.getBranchId(),
                        currentUser.getBranchId());

        return transfers.stream().map(inventoryMapper::toTransferResponse).toList();
    }

    @Transactional
    public TransferResponse createTransfer(TransferRequest request, AuthUser currentUser) {
        log.info("Creating stock transfer from branch ID: {} to branch ID: {}", request.fromBranchId(), request.toBranchId());
        Branch fromBranch = inventoryAccessService.resolveBranchEntity(request.fromBranchId(), currentUser);
        Branch toBranch = inventoryAccessService.requireBranch(request.toBranchId());
        if (!featureFlagService.isEnabled(FeatureFlagKey.INVENTORY_TRANSFERS.name(), fromBranch.getId())) {
            throw new IllegalArgumentException("Stock transfers are disabled for this branch");
        }
        if (fromBranch.getId().equals(toBranch.getId())) {
            throw new IllegalArgumentException("Transfer destination branch must be different");
        }

        AppUser actor = appUserRepository.findById(currentUser.getId()).orElseThrow();

        StockTransfer transfer = new StockTransfer();
        transfer.setFromBranch(fromBranch);
        transfer.setToBranch(toBranch);
        transfer.setStatus(TransferStatus.PENDING);
        transfer.setCreatedBy(actor);
        transfer.setCreatedAt(Instant.now());

        // Check the combined quantity per product: repeated lines must not slip past the stock check.
        Map<Long, Integer> requiredByProductId = new LinkedHashMap<>();
        for (var requestItem : request.items()) {
            requiredByProductId.merge(requestItem.productId(), requestItem.quantity(), Integer::sum);
        }
        for (Map.Entry<Long, Integer> entry : requiredByProductId.entrySet()) {
            Product product = productService.requireProduct(entry.getKey());
            ProductStock stock = stockMutationService.ensureStock(product, fromBranch);
            if (stock.getQuantity() < entry.getValue()) {
                throw new IllegalArgumentException("Insufficient stock for product " + product.getName()
                        + ". Available: " + stock.getQuantity() + ", requested: " + entry.getValue());
            }
        }

        for (var requestItem : request.items()) {
            Product product = productService.requireProduct(requestItem.productId());

            StockTransferItem item = new StockTransferItem();
            item.setTransfer(transfer);
            item.setProduct(product);
            item.setQuantity(requestItem.quantity());
            transfer.getItems().add(item);
        }

        TransferResponse response = inventoryMapper.toTransferResponse(stockTransferRepository.save(transfer));
        auditService.log(AuditEventType.TRANSFER_CREATED, currentUser,
                fromBranch.getId(), "TRANSFER", response.id(), null,
                AuditService.details(
                        "from", fromBranch.getName(),
                        "to", toBranch.getName(),
                        "items", request.items().size()));
        return response;
    }

    @Transactional
    public TransferResponse approveTransfer(Long transferId, AuthUser currentUser) {
        log.info("Approving stock transfer ID: {}", transferId);
        if (!currentUser.hasRole(RoleName.SUPER_ADMIN) && !currentUser.hasRole(RoleName.BRANCH_MANAGER)) {
            throw new AccessDeniedException("Only managers can approve transfers");
        }

        StockTransfer transfer = stockTransferRepository.findByIdForUpdate(transferId)
                .orElseThrow(() -> new EntityNotFoundException("Transfer not found"));
        if (transfer.getStatus() == TransferStatus.APPROVED) {
            throw new IllegalArgumentException("Transfer is already approved");
        }

        if (!currentUser.hasRole(RoleName.SUPER_ADMIN)
                && !transfer.getToBranch().getId().equals(currentUser.getBranchId())) {
            throw new AccessDeniedException("You can only approve transfers for your own branch");
        }

        AppUser actor = appUserRepository.findById(currentUser.getId()).orElseThrow();

        // Pre-validate all items (combined per product) before mutating any stock.
        Map<Long, Integer> requiredByProductId = new LinkedHashMap<>();
        for (StockTransferItem item : transfer.getItems()) {
            requiredByProductId.merge(item.getProduct().getId(), item.getQuantity(), Integer::sum);
        }
        for (StockTransferItem item : transfer.getItems()) {
            Product product = item.getProduct();
            ProductStock sourceStock = stockMutationService.ensureStock(product, transfer.getFromBranch());
            int required = requiredByProductId.get(product.getId());
            if (sourceStock.getQuantity() < required) {
                throw new IllegalArgumentException(
                        "Insufficient stock for product \"" + product.getName()
                        + "\" in source branch. Available: " + sourceStock.getQuantity()
                        + ", required: " + required);
            }
        }

        for (StockTransferItem item : transfer.getItems()) {
            Product product = item.getProduct();
            ProductStock sourceStock = stockMutationService.ensureStock(product, transfer.getFromBranch());
            ProductStock destinationStock = stockMutationService.ensureStock(product, transfer.getToBranch());
            // A branch receiving a product for the first time inherits the source's reorder level;
            // otherwise its own level is kept.
            int destinationReorderLevel = destinationStock.getReorderLevel() > 0
                    ? destinationStock.getReorderLevel()
                    : sourceStock.getReorderLevel();

            stockMutationService.upsertStock(
                    product,
                    transfer.getFromBranch(),
                    -item.getQuantity(),
                    sourceStock.getReorderLevel(),
                    MovementType.TRANSFER,
                    MovementReferenceType.STOCK_TRANSFER_ITEM,
                    item.getId(),
                    null,
                    "Approved transfer out",
                    actor);

            stockMutationService.upsertStock(
                    product,
                    transfer.getToBranch(),
                    item.getQuantity(),
                    destinationReorderLevel,
                    MovementType.TRANSFER,
                    MovementReferenceType.STOCK_TRANSFER_ITEM,
                    item.getId(),
                    null,
                    "Approved transfer in",
                    actor);
        }

        transfer.setStatus(TransferStatus.APPROVED);
        transfer.setApprovedBy(actor);
        transfer.setApprovedAt(Instant.now());
        TransferResponse response = inventoryMapper.toTransferResponse(stockTransferRepository.save(transfer));

        auditService.log(AuditEventType.TRANSFER_APPROVED, currentUser,
                transfer.getFromBranch().getId(), "TRANSFER", transfer.getId(), null,
                AuditService.details(
                        "from", transfer.getFromBranch().getName(),
                        "to", transfer.getToBranch().getName(),
                        "items", transfer.getItems().size()));
        return response;
    }
}
