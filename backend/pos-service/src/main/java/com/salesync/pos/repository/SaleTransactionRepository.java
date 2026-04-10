package com.salesync.pos.repository;

import com.salesync.pos.domain.SaleTransaction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SaleTransactionRepository extends JpaRepository<SaleTransaction, Long> {

    List<SaleTransaction> findByBranchIdOrderByCreatedAtDesc(Long branchId);
}

