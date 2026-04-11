package com.salesync.common.dto;

import java.util.List;

public record FeatureFlagResponse(
        String key,
        String description,
        boolean globalEnabled,
        Boolean branchOverride,      // null = no branch override set
        boolean resolvedEnabled,     // the effective value (what the client should act on)
        List<BranchOverrideResponse> branchOverrides  // populated only for SUPER_ADMIN
) {
}
