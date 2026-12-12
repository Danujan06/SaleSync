package com.salesync.inventory.service;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.Branch;
import com.salesync.inventory.domain.MovementReferenceType;
import com.salesync.inventory.domain.MovementType;
import com.salesync.inventory.domain.Product;
import com.salesync.inventory.domain.ProductStock;
import com.salesync.inventory.domain.StockMovement;
import com.salesync.inventory.repository.ProductStockRepository;
import com.salesync.inventory.repository.StockMovementRepository;
import jakarta.transaction.Transactional;
import java.time.Instant;
import org.springframework.dao.DataIntegrityViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class StockMutationService {

    private static final Logger log = LoggerFactory.getLogger(StockMutationService.class);

    private final ProductStockRepository productStockRepository;
    private final StockMovementRepository stockMovementRepository;

    public StockMutationService(
            ProductStockRepository productStockRepository,
            StockMovementRepository stockMovementRepository) {
        this.productStockRepository = productStockRepository;
        this.stockMovementRepository = stockMovementRepository;
    }

    @Transactional
    public ProductStock upsertStock(
            Product product,
            Branch branch,
            int quantityDelta,
            int reorderLevel,
            MovementType movementType,
            MovementReferenceType movementReferenceType,
            Long referenceId,
            Long transactionId,
            String reason,
            AppUser actor) {
        log.info("Upserting stock for product ID: {}, branch ID: {}, delta: {}, reason: '{}'", product.getId(), branch.getId(), quantityDelta, reason);
        ProductStock stock = findOrCreateStockForUpdate(product, branch);

        int previousQuantity = stock.getQuantity();
        int nextQuantity = previousQuantity + quantityDelta;
        if (nextQuantity < 0) {
            throw new IllegalArgumentException("Insufficient stock for product " + product.getName());
        }

        stock.setQuantity(nextQuantity);
        stock.setReorderLevel(Math.max(reorderLevel, 0));
        stock.setLastUpdated(Instant.now());
        ProductStock savedStock = productStockRepository.save(stock);

        StockMovement movement = new StockMovement();
        movement.setProduct(product);
        movement.setBranch(branch);
        movement.setMovementType(movementType);
        movement.setQuantity(quantityDelta);
        movement.setReferenceId(referenceId);
        movement.setReferenceType(movementReferenceType != null ? movementReferenceType.name() : null);
        movement.setTransactionId(transactionId);
        movement.setReason(reason);
        movement.setQuantityBefore(previousQuantity);
        movement.setQuantityAfter(nextQuantity);
        movement.setCreatedBy(actor);
        movement.setCreatedAt(Instant.now());
        stockMovementRepository.save(movement);

        return savedStock;
    }

    /** Finds (and locks) the stock row for product/branch, creating it if missing. Never changes the reorder level. */
    @Transactional
    public ProductStock ensureStock(Product product, Branch branch) {
        return findOrCreateStockForUpdate(product, branch);
    }

    /** Like {@link #ensureStock(Product, Branch)} but also SETS the reorder level. Only for explicit edits. */
    @Transactional
    public ProductStock ensureStockWithReorderLevel(Product product, Branch branch, int reorderLevel) {
        ProductStock stock = findOrCreateStockForUpdate(product, branch);
        if (!stock.getReorderLevel().equals(Math.max(reorderLevel, 0))) {
            stock.setReorderLevel(Math.max(reorderLevel, 0));
            stock.setLastUpdated(Instant.now());
            stock = productStockRepository.save(stock);
        }
        return stock;
    }

    private ProductStock createStock(Product product, Branch branch) {
        ProductStock stock = new ProductStock();
        stock.setProduct(product);
        stock.setBranch(branch);
        stock.setQuantity(0);
        stock.setReorderLevel(0);
        stock.setLastUpdated(Instant.now());
        return stock;
    }

    private ProductStock findOrCreateStockForUpdate(Product product, Branch branch) {
        return productStockRepository.findByProductIdAndBranchIdForUpdate(product.getId(), branch.getId())
                .orElseGet(() -> createAndLockStock(product, branch));
    }

    private ProductStock createAndLockStock(Product product, Branch branch) {
        try {
            return productStockRepository.saveAndFlush(createStock(product, branch));
        } catch (DataIntegrityViolationException ex) {
            log.error("Data integrity violation while creating stock for product {}, branch {}: {}", product.getId(), branch.getId(), ex.getMessage(), ex);
            return productStockRepository.findByProductIdAndBranchIdForUpdate(product.getId(), branch.getId())
                    .orElseThrow(() -> ex);
        }
    }
}
