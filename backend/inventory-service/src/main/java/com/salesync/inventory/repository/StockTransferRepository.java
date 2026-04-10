package com.salesync.inventory.repository;

import com.salesync.inventory.domain.StockTransfer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockTransferRepository extends JpaRepository<StockTransfer, Long> {

    List<StockTransfer> findByFromBranchIdOrToBranchIdOrderByCreatedAtDesc(Long fromBranchId, Long toBranchId);

    List<StockTransfer> findAllByOrderByCreatedAtDesc();
}

