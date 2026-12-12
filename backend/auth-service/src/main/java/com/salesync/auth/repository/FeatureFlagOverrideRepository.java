package com.salesync.auth.repository;

import com.salesync.auth.domain.FeatureFlagOverride;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FeatureFlagOverrideRepository extends JpaRepository<FeatureFlagOverride, Long> {

    Optional<FeatureFlagOverride> findByFlagKeyAndBranchId(String flagKey, Long branchId);

    List<FeatureFlagOverride> findByFlagKey(String flagKey);

    void deleteByFlagKeyAndBranchId(String flagKey, Long branchId);
}
