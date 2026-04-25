package com.salesync.inventory.service;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.AuditEventType;
import com.salesync.auth.domain.Branch;
import com.salesync.auth.domain.RoleName;
import com.salesync.auth.repository.AppUserRepository;
import com.salesync.auth.security.AuthUser;
import com.salesync.auth.service.AuditService;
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

    public TransferService(
            StockTransferRepository stockTransferRepository,
            InventoryAccessService inventoryAccessService,
            ProductService productService,
            StockMutationService stockMutationService,
            InventoryMapper inventoryMapper,
            AppUserRepository appUserRepository,
            AuditService auditService) {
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

        for (var requestItem : request.items()) {
            Product product = productService.requireProduct(requestItem.productId());
            ProductStock stock = stockMutationService.ensureStock(product, fromBranch, 0);
            if (stock.getQuantity() < requestItem.quantity()) {
                throw new IllegalArgumentException("Insufficient stock for product " + product.getName());
            }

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

        StockTransfer transfer = stockTransferRepository.findById(transferId)
                .orElseThrow(() -> new EntityNotFoundException("Transfer not found"));
        if (transfer.getStatus() == TransferStatus.APPROVED) {
            throw new IllegalArgumentException("Transfer is already approved");
        }

        if (!currentUser.hasRole(RoleName.SUPER_ADMIN)
                && !transfer.getToBranch().getId().equals(currentUser.getBranchId())) {
            throw new AccessDeniedException("You can only approve transfers for your own branch");
        }

        AppUser actor = appUserRepository.findById(currentUser.getId()).orElseThrow();

        // Pre-validate all items before mutating any stock. Without this, a failure on
        // item N would roll back items 1..N-1 correctly via @Transactional, but the
        // error message would only mention item N even when earlier items are also short.
        for (StockTransferItem item : transfer.getItems()) {
            Product product = item.getProduct();
            ProductStock sourceStock = stockMutationService.ensureStock(product, transfer.getFromBranch(), 0);
            if (sourceStock.getQuantity() < item.getQuantity()) {
                throw new IllegalArgumentException(
                        "Insufficient stock for product \"" + product.getName()
                        + "\" in source branch. Available: " + sourceStock.getQuantity()
                        + ", required: " + item.getQuantity());
            }
        }

        for (StockTransferItem item : transfer.getItems()) {
            Product product = item.getProduct();
            ProductStock sourceStock = stockMutationService.ensureStock(product, transfer.getFromBranch(), 0);
            ProductStock destinationStock = stockMutationService.ensureStock(product, transfer.getToBranch(), sourceStock.getReorderLevel());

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
                    destinationStock.getReorderLevel(),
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
