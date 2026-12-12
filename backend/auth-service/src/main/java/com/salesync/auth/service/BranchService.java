package com.salesync.auth.service;

import com.salesync.auth.domain.AuditEventType;
import com.salesync.auth.domain.Branch;
import com.salesync.auth.domain.BranchSetting;
import com.salesync.auth.domain.RoleName;
import com.salesync.auth.repository.BranchRepository;
import com.salesync.auth.repository.BranchSettingRepository;
import com.salesync.auth.security.AuthUser;
import com.salesync.common.dto.BranchResponse;
import com.salesync.common.dto.BranchSettingsRequest;
import com.salesync.common.dto.BranchSettingsResponse;
import com.salesync.common.dto.BranchUpsertRequest;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class BranchService {

    private static final String TAX_RATE_KEY = "tax_rate";
    private static final String RECEIPT_HEADER_KEY = "receipt_header_text";
    private static final String DEFAULT_PAYMENT_METHOD_KEY = "default_payment_method";

    private final BranchRepository branchRepository;
    private final BranchSettingRepository branchSettingRepository;
    private final AuditService auditService;

    public BranchService(
            BranchRepository branchRepository,
            BranchSettingRepository branchSettingRepository,
            AuditService auditService) {
        this.branchRepository = branchRepository;
        this.branchSettingRepository = branchSettingRepository;
        this.auditService = auditService;
    }

    public List<BranchResponse> listBranches() {
        return branchRepository.findAll().stream()
                .map(this::toBranchResponse)
                .toList();
    }

    public BranchSettingsResponse getBranchSettings(Long branchId, AuthUser currentUser) {
        Branch branch = requireAccessibleBranch(branchId, currentUser);
        return buildSettingsResponse(branch);
    }

    @Transactional
    public BranchResponse createBranch(BranchUpsertRequest request, AuthUser currentUser) {
        ensureSuperAdmin(currentUser);
        validateCodeUniqueness(request.code(), null);

        Branch branch = new Branch();
        applyBranchFields(branch, request);
        Branch savedBranch = branchRepository.save(branch);

        seedDefaultSettings(savedBranch);

        auditService.log(AuditEventType.BRANCH_CREATED, currentUser,
                savedBranch.getId(), "BRANCH", savedBranch.getId(), savedBranch.getName(),
                AuditService.details("code", savedBranch.getCode()));
        return toBranchResponse(savedBranch);
    }

    @Transactional
    public BranchResponse updateBranch(Long branchId, BranchUpsertRequest request, AuthUser currentUser) {
        ensureSuperAdmin(currentUser);
        Branch branch = requireBranch(branchId);
        validateCodeUniqueness(request.code(), branchId);

        applyBranchFields(branch, request);
        Branch saved = branchRepository.save(branch);

        auditService.log(AuditEventType.BRANCH_UPDATED, currentUser,
                saved.getId(), "BRANCH", saved.getId(), saved.getName(),
                AuditService.details("code", saved.getCode(), "managerName", saved.getManagerName()));
        return toBranchResponse(saved);
    }

    @Transactional
    public BranchSettingsResponse updateBranchSettings(
            Long branchId,
            BranchSettingsRequest request,
            AuthUser currentUser) {
        Branch branch = requireAccessibleBranch(branchId, currentUser);

        upsertSetting(branch, TAX_RATE_KEY, request.taxRate().stripTrailingZeros().toPlainString());
        upsertSetting(branch, RECEIPT_HEADER_KEY, request.receiptHeaderText().trim());
        upsertSetting(branch, DEFAULT_PAYMENT_METHOD_KEY, request.defaultPaymentMethod().trim().toUpperCase(Locale.ROOT));

        auditService.log(AuditEventType.BRANCH_SETTINGS_UPDATED, currentUser,
                branch.getId(), "BRANCH", branch.getId(), branch.getName(),
                AuditService.details(
                        "taxRate", request.taxRate(),
                        "defaultPaymentMethod", request.defaultPaymentMethod()));
        return buildSettingsResponse(branch);
    }

    /** Tax rate for a branch as a fraction (0.15 = 15%); 0 when not configured. */
    public BigDecimal getTaxRate(Long branchId) {
        return branchSettingRepository.findByBranchIdAndSettingKey(branchId, TAX_RATE_KEY)
                .map(setting -> readDecimal(setting, BigDecimal.ZERO))
                .orElse(BigDecimal.ZERO);
    }

    private BranchSettingsResponse buildSettingsResponse(Branch branch) {
        Map<String, BranchSetting> settingsByKey = branchSettingRepository.findByBranchId(branch.getId()).stream()
                .collect(Collectors.toMap(BranchSetting::getSettingKey, Function.identity()));

        BigDecimal taxRate = readDecimal(settingsByKey.get(TAX_RATE_KEY), BigDecimal.ZERO);
        String receiptHeader = readString(settingsByKey.get(RECEIPT_HEADER_KEY), branch.getName());
        String defaultPaymentMethod = readString(settingsByKey.get(DEFAULT_PAYMENT_METHOD_KEY), "CASH");

        return new BranchSettingsResponse(
                branch.getId(),
                branch.getName(),
                taxRate,
                receiptHeader,
                defaultPaymentMethod);
    }

    private BigDecimal readDecimal(BranchSetting setting, BigDecimal fallback) {
        if (setting == null || !StringUtils.hasText(setting.getSettingValue())) {
            return fallback;
        }
        return new BigDecimal(setting.getSettingValue());
    }

    private String readString(BranchSetting setting, String fallback) {
        if (setting == null || !StringUtils.hasText(setting.getSettingValue())) {
            return fallback;
        }
        return setting.getSettingValue();
    }

    private void seedDefaultSettings(Branch branch) {
        upsertSetting(branch, TAX_RATE_KEY, "0.00");
        upsertSetting(branch, RECEIPT_HEADER_KEY, branch.getName());
        upsertSetting(branch, DEFAULT_PAYMENT_METHOD_KEY, "CASH");
    }

    private void upsertSetting(Branch branch, String key, String value) {
        BranchSetting setting = branchSettingRepository.findByBranchIdAndSettingKey(branch.getId(), key)
                .orElseGet(() -> {
                    BranchSetting next = new BranchSetting();
                    next.setBranch(branch);
                    next.setSettingKey(key);
                    return next;
                });
        setting.setSettingValue(value);
        branchSettingRepository.save(setting);
    }

    private void applyBranchFields(Branch branch, BranchUpsertRequest request) {
        branch.setCode(request.code().trim().toUpperCase(Locale.ROOT));
        branch.setName(request.name().trim());
        branch.setAddress(StringUtils.hasText(request.address()) ? request.address().trim() : null);
        branch.setPhone(StringUtils.hasText(request.phone()) ? request.phone().trim() : null);
        branch.setManagerName(StringUtils.hasText(request.managerName()) ? request.managerName().trim() : null);
    }

    private void validateCodeUniqueness(String code, Long branchId) {
        String normalizedCode = code.trim();
        boolean exists = branchId == null
                ? branchRepository.existsByCodeIgnoreCase(normalizedCode)
                : branchRepository.existsByCodeIgnoreCaseAndIdNot(normalizedCode, branchId);
        if (exists) {
            throw new IllegalArgumentException("Branch code already exists");
        }
    }

    private Branch requireAccessibleBranch(Long branchId, AuthUser currentUser) {
        Branch branch = requireBranch(branchId);
        if (!currentUser.hasRole(RoleName.SUPER_ADMIN)
                && (currentUser.getBranchId() == null || !currentUser.getBranchId().equals(branchId))) {
            throw new AccessDeniedException("You can only manage settings for your own branch");
        }
        return branch;
    }

    private Branch requireBranch(Long branchId) {
        return branchRepository.findById(branchId)
                .orElseThrow(() -> new EntityNotFoundException("Branch not found"));
    }

    private void ensureSuperAdmin(AuthUser currentUser) {
        if (!currentUser.hasRole(RoleName.SUPER_ADMIN)) {
            throw new AccessDeniedException("Only super admins can manage branches");
        }
    }

    private BranchResponse toBranchResponse(Branch branch) {
        return new BranchResponse(
                branch.getId(),
                branch.getCode(),
                branch.getName(),
                branch.getAddress(),
                branch.getPhone(),
                branch.getManagerName());
    }
}
