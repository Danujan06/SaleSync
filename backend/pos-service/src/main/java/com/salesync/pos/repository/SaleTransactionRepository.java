package com.salesync.pos.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.salesync.pos.domain.SaleTransaction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SaleTransactionRepository extends JpaRepository<SaleTransaction, Long> {

    List<SaleTransaction> findByBranchIdOrderByCreatedAtDesc(Long branchId);

    /** Row lock so two concurrent voids/returns on the same sale serialize instead of double-restocking. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from SaleTransaction t where t.id = :id")
    Optional<SaleTransaction> findByIdForUpdate(@Param("id") Long id);
}

