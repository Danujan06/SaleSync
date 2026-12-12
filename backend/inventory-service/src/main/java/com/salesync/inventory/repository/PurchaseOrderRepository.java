package com.salesync.inventory.repository;

import com.salesync.inventory.domain.PurchaseOrder;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    List<PurchaseOrder> findByBranchIdOrderByCreatedAtDesc(Long branchId);
}
