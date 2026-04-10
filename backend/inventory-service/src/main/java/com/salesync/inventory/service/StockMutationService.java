package com.salesync.inventory.service;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.Branch;
import com.salesync.inventory.domain.MovementType;
import com.salesync.inventory.domain.Product;
import com.salesync.inventory.domain.ProductStock;
import com.salesync.inventory.domain.StockMovement;
import com.salesync.inventory.repository.ProductStockRepository;
import com.salesync.inventory.repository.StockMovementRepository;
import jakarta.transaction.Transactional;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class StockMutationService {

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
            Long referenceId,
            String reason,
            AppUser actor) {
        ProductStock stock = productStockRepository.findByProductIdAndBranchId(product.getId(), branch.getId())
                .orElseGet(() -> createStock(product, branch));

        int nextQuantity = stock.getQuantity() + quantityDelta;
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
        movement.setReason(reason);
        movement.setCreatedBy(actor);
        movement.setCreatedAt(Instant.now());
        stockMovementRepository.save(movement);

        return savedStock;
    }

    @Transactional
    public ProductStock ensureStock(Product product, Branch branch, int reorderLevel) {
        return productStockRepository.findByProductIdAndBranchId(product.getId(), branch.getId())
                .orElseGet(() -> {
                    ProductStock stock = createStock(product, branch);
                    stock.setReorderLevel(Math.max(reorderLevel, 0));
                    return productStockRepository.save(stock);
                });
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
}
