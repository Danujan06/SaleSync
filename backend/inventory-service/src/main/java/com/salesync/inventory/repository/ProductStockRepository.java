package com.salesync.inventory.repository;

import com.salesync.inventory.domain.ProductStock;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductStockRepository extends JpaRepository<ProductStock, Long> {

    Optional<ProductStock> findByProductIdAndBranchId(Long productId, Long branchId);

    List<ProductStock> findByBranchId(Long branchId);

    List<ProductStock> findByBranchIdAndProductIdIn(Long branchId, Collection<Long> productIds);

    List<ProductStock> findByQuantityLessThanEqualAndBranchId(Integer quantity, Long branchId);
}
