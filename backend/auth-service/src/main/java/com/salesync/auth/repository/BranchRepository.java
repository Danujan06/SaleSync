package com.salesync.auth.repository;

import com.salesync.auth.domain.Branch;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchRepository extends JpaRepository<Branch, Long> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    Optional<Branch> findByCodeIgnoreCase(String code);

    Optional<Branch> findByNameIgnoreCase(String name);
}

