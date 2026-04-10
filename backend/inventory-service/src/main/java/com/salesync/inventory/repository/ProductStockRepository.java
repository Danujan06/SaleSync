package com.salesync.inventory.repository;

import com.salesync.inventory.domain.ProductStock;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductStockRepository extends JpaRepository<ProductStock, Long> {

    Optional<ProductStock> findByProductIdAndBranchId(Long productId, Long branchId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select ps from ProductStock ps where ps.product.id = :productId and ps.branch.id = :branchId")
    Optional<ProductStock> findByProductIdAndBranchIdForUpdate(
            @Param("productId") Long productId,
            @Param("branchId") Long branchId);

    List<ProductStock> findByBranchId(Long branchId);

    List<ProductStock> findByBranchIdAndProductIdIn(Long branchId, Collection<Long> productIds);

    List<ProductStock> findByQuantityLessThanEqualAndBranchId(Integer quantity, Long branchId);
}
