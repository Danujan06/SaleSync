package com.salesync.auth.repository;

import com.salesync.auth.domain.BranchSetting;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchSettingRepository extends JpaRepository<BranchSetting, Long> {

    List<BranchSetting> findByBranchId(Long branchId);

    Optional<BranchSetting> findByBranchIdAndSettingKey(Long branchId, String settingKey);
}
