package com.salesync.inventory.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.salesync.inventory.domain.StockTransfer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockTransferRepository extends JpaRepository<StockTransfer, Long> {

    List<StockTransfer> findByFromBranchIdOrToBranchIdOrderByCreatedAtDesc(Long fromBranchId, Long toBranchId);

    List<StockTransfer> findAllByOrderByCreatedAtDesc();

    /** Row lock so two concurrent approvals cannot both move stock. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from StockTransfer t where t.id = :id")
    Optional<StockTransfer> findByIdForUpdate(@Param("id") Long id);
}

