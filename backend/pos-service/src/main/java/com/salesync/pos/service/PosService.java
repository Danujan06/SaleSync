package com.salesync.pos.service;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.AuditEventType;
import com.salesync.auth.domain.Branch;
import com.salesync.auth.domain.RoleName;
import com.salesync.auth.repository.AppUserRepository;
import com.salesync.auth.security.AuthUser;
import com.salesync.auth.domain.FeatureFlagKey;
import com.salesync.auth.service.AuditService;
import com.salesync.auth.service.BranchService;
import com.salesync.auth.service.FeatureFlagService;
import java.math.RoundingMode;
import com.salesync.common.dto.ReturnRequest;
import com.salesync.common.dto.TransactionRequest;
import com.salesync.common.dto.TransactionResponse;
import com.salesync.inventory.domain.MovementReferenceType;
import com.salesync.inventory.domain.MovementType;
import com.salesync.inventory.domain.Product;
import com.salesync.inventory.domain.ProductStock;
import com.salesync.inventory.service.InventoryAccessService;
import com.salesync.inventory.service.ProductService;
import com.salesync.inventory.service.StockMutationService;
import com.salesync.pos.domain.PaymentMethod;
import com.salesync.pos.domain.SaleTransaction;
import com.salesync.pos.domain.TransactionItem;
import com.salesync.pos.domain.TransactionStatus;
import com.salesync.pos.repository.SaleTransactionRepository;
import com.salesync.pos.repository.TransactionItemRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class PosService {

    private static final Logger log = LoggerFactory.getLogger(PosService.class);

    private final SaleTransactionRepository saleTransactionRepository;
    private final TransactionItemRepository transactionItemRepository;
    private final CustomerService customerService;
    private final InventoryAccessService inventoryAccessService;
    private final ProductService productService;
    private final StockMutationService stockMutationService;
    private final AppUserRepository appUserRepository;
    private final PosMapper posMapper;
    private final AuditService auditService;
    private final SmsService smsService;
    private final BranchService branchService;
    private final FeatureFlagService featureFlagService;

    private static final BigDecimal MONEY_TOLERANCE = new BigDecimal("0.01");

    public PosService(
            SaleTransactionRepository saleTransactionRepository,
            TransactionItemRepository transactionItemRepository,
            CustomerService customerService,
            InventoryAccessService inventoryAccessService,
            ProductService productService,
            StockMutationService stockMutationService,
            AppUserRepository appUserRepository,
            PosMapper posMapper,
            AuditService auditService,
            SmsService smsService,
            BranchService branchService,
            FeatureFlagService featureFlagService) {
        this.branchService = branchService;
        this.featureFlagService = featureFlagService;
        this.saleTransactionRepository = saleTransactionRepository;
        this.transactionItemRepository = transactionItemRepository;
        this.customerService = customerService;
        this.inventoryAccessService = inventoryAccessService;
        this.productService = productService;
        this.stockMutationService = stockMutationService;
        this.appUserRepository = appUserRepository;
        this.posMapper = posMapper;
        this.auditService = auditService;
        this.smsService = smsService;
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public List<TransactionResponse> listTransactions(AuthUser currentUser, Long branchId) {
        Long resolvedBranchId = inventoryAccessService.resolveBranchId(branchId, currentUser);
        return saleTransactionRepository.findByBranchIdOrderByCreatedAtDesc(resolvedBranchId).stream()
                .map(posMapper::toTransactionResponse)
                .toList();
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public TransactionResponse getTransaction(Long transactionId, AuthUser currentUser) {
        SaleTransaction transaction = requireTransaction(transactionId);
        ensureCanAccessTransaction(currentUser, transaction);
        return posMapper.toTransactionResponse(transaction);
    }

    @Transactional
    public TransactionResponse createTransaction(TransactionRequest request, AuthUser currentUser) {
        log.info("Creating new transaction for branch ID: {}", request.branchId());
        Branch branch = inventoryAccessService.resolveBranchEntity(request.branchId(), currentUser);
        AppUser actor = appUserRepository.findById(currentUser.getId()).orElseThrow();
        PaymentMethod paymentMethod = parsePaymentMethod(request.paymentMethod());
        enforceFeatureFlags(request, paymentMethod, branch.getId());

        // Aggregate required quantities per product first. A single product may appear
        // across multiple cart lines; checking each line independently would allow the
        // combined total to exceed available stock while each individual check passes.
        Map<Long, Integer> requiredByProductId = new LinkedHashMap<>();
        for (var requestItem : request.items()) {
            requiredByProductId.merge(requestItem.productId(), requestItem.quantity(), Integer::sum);
        }
        Map<Long, Product> productsById = new LinkedHashMap<>();
        for (Map.Entry<Long, Integer> entry : requiredByProductId.entrySet()) {
            Product product = productService.requireProduct(entry.getKey());
            if (!product.isActive()) {
                throw new IllegalArgumentException("Product \"" + product.getName() + "\" is no longer sold");
            }
            productsById.put(product.getId(), product);
            ProductStock stock = stockMutationService.ensureStock(product, branch);
            if (stock.getQuantity() < entry.getValue()) {
                throw new IllegalArgumentException(
                        "Insufficient stock for product \"" + product.getName()
                        + "\". Available: " + stock.getQuantity() + ", required: " + entry.getValue());
            }
        }

        SaleTransaction transaction = new SaleTransaction();
        transaction.setBranch(branch);
        transaction.setCashier(actor);
        transaction.setCustomer(request.customerId() != null ? customerService.requireCustomer(request.customerId()) : null);
        transaction.setReferenceNumber(generateReferenceNumber(branch.getId()));
        transaction.setPaymentMethod(paymentMethod);
        transaction.setStatus(TransactionStatus.COMPLETED);
        transaction.setCreatedAt(Instant.now());

        // Money is always computed here from the catalogue; the client's figures are only
        // cross-checked so the customer is never charged something other than what was shown.
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal discountTotal = BigDecimal.ZERO;
        for (var requestItem : request.items()) {
            Product product = productsById.get(requestItem.productId());
            BigDecimal unitPrice = product.getSellingPrice();
            if (requestItem.unitPrice().compareTo(unitPrice) != 0) {
                throw new IllegalArgumentException("The price of \"" + product.getName() + "\" has changed to "
                        + unitPrice.toPlainString() + ". Refresh the product list and try again.");
            }
            BigDecimal unitDiscount = requestItem.discount() != null ? requestItem.discount() : BigDecimal.ZERO;
            if (unitDiscount.compareTo(unitPrice) > 0) {
                throw new IllegalArgumentException("Discount on \"" + product.getName() + "\" cannot exceed its unit price");
            }
            BigDecimal quantity = BigDecimal.valueOf(requestItem.quantity());

            TransactionItem item = new TransactionItem();
            item.setTransaction(transaction);
            item.setProduct(product);
            item.setQuantity(requestItem.quantity());
            item.setUnitPrice(unitPrice);
            item.setDiscount(unitDiscount);
            item.setLineTotal(unitPrice.subtract(unitDiscount).multiply(quantity).setScale(2, RoundingMode.HALF_UP));
            item.setReturnedQuantity(0);
            transaction.getItems().add(item);

            subtotal = subtotal.add(unitPrice.multiply(quantity));
            discountTotal = discountTotal.add(unitDiscount.multiply(quantity));
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        discountTotal = discountTotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = subtotal.subtract(discountTotal)
                .multiply(branchService.getTaxRate(branch.getId()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.subtract(discountTotal).add(tax);

        if (request.total().subtract(total).abs().compareTo(MONEY_TOLERANCE) > 0) {
            throw new IllegalArgumentException("Sale total does not match the server-calculated total of "
                    + total.toPlainString() + ". Refresh and try again.");
        }

        transaction.setSubtotal(subtotal);
        transaction.setDiscount(discountTotal);
        transaction.setTax(tax);
        transaction.setTotal(total);

        SaleTransaction savedTransaction = saleTransactionRepository.save(transaction);

        for (TransactionItem item : savedTransaction.getItems()) {
            ProductStock stock = stockMutationService.ensureStock(item.getProduct(), branch);
            stockMutationService.upsertStock(
                    item.getProduct(),
                    branch,
                    -item.getQuantity(),
                    stock.getReorderLevel(),
                    MovementType.SALE,
                    MovementReferenceType.TRANSACTION_ITEM,
                    item.getId(),
                    savedTransaction.getId(),
                    "Sale completed",
                    actor);
        }

        TransactionResponse response = posMapper.toTransactionResponse(savedTransaction);
        auditService.log(AuditEventType.TRANSACTION_COMPLETED, currentUser,
                branch.getId(), "TRANSACTION", savedTransaction.getId(), savedTransaction.getReferenceNumber(),
                AuditService.details(
                        "total", savedTransaction.getTotal(),
                        "paymentMethod", savedTransaction.getPaymentMethod().name(),
                        "items", savedTransaction.getItems().size()));

        // Send SMS receipt to customer's phone (fire-and-forget, never throws)
        smsService.sendReceiptAsync(savedTransaction, branch.getId());

        return response;
    }

    @Transactional
    public TransactionResponse voidTransaction(Long transactionId, AuthUser currentUser) {
        log.info("Voiding transaction ID: {}", transactionId);
        if (!currentUser.hasRole(RoleName.SUPER_ADMIN) && !currentUser.hasRole(RoleName.BRANCH_MANAGER)) {
            throw new AccessDeniedException("Only managers can void transactions");
        }

        SaleTransaction transaction = saleTransactionRepository.findByIdForUpdate(transactionId)
                .orElseThrow(() -> new EntityNotFoundException("Transaction not found"));
        ensureCanAccessTransaction(currentUser, transaction);
        if (transaction.getStatus() == TransactionStatus.VOIDED) {
            throw new IllegalArgumentException("Transaction is already voided");
        }

        AppUser actor = appUserRepository.findById(currentUser.getId()).orElseThrow();

        for (TransactionItem item : transaction.getItems()) {
            int outstandingQuantity = item.getQuantity() - item.getReturnedQuantity();
            if (outstandingQuantity <= 0) {
                continue;
            }

            ProductStock stock = stockMutationService.ensureStock(item.getProduct(), transaction.getBranch());
            stockMutationService.upsertStock(
                    item.getProduct(),
                    transaction.getBranch(),
                    outstandingQuantity,
                    stock.getReorderLevel(),
                    MovementType.RETURN,
                    MovementReferenceType.TRANSACTION_ITEM,
                    item.getId(),
                    transaction.getId(),
                    "Transaction voided",
                    actor);
            item.setReturnedQuantity(item.getQuantity());
        }

        transaction.setStatus(TransactionStatus.VOIDED);
        TransactionResponse response = posMapper.toTransactionResponse(saleTransactionRepository.save(transaction));
        auditService.log(AuditEventType.TRANSACTION_VOIDED, currentUser,
                transaction.getBranch().getId(), "TRANSACTION", transaction.getId(), transaction.getReferenceNumber(),
                AuditService.details("total", transaction.getTotal()));
        return response;
    }

    @Transactional
    public TransactionResponse processReturn(ReturnRequest request, AuthUser currentUser) {
        log.info("Processing return for transaction ID: {}", request.transactionId());
        SaleTransaction transaction = saleTransactionRepository.findByIdForUpdate(request.transactionId())
                .orElseThrow(() -> new EntityNotFoundException("Transaction not found"));
        ensureCanAccessTransaction(currentUser, transaction);
        if (transaction.getStatus() == TransactionStatus.VOIDED) {
            throw new IllegalArgumentException("Voided transactions cannot be returned");
        }
        AppUser actor = appUserRepository.findById(currentUser.getId()).orElseThrow();

        for (var returnItem : request.items()) {
            TransactionItem item = transactionItemRepository.findById(returnItem.transactionItemId())
                    .orElseThrow(() -> new EntityNotFoundException("Transaction item not found"));
            if (!item.getTransaction().getId().equals(transaction.getId())) {
                throw new IllegalArgumentException("Transaction item does not belong to the transaction");
            }
            int remainingReturnableQuantity = item.getQuantity() - item.getReturnedQuantity();
            if (returnItem.quantity() > remainingReturnableQuantity) {
                throw new IllegalArgumentException("Return quantity exceeds remaining sold quantity");
            }

            ProductStock stock = stockMutationService.ensureStock(item.getProduct(), transaction.getBranch());
            stockMutationService.upsertStock(
                    item.getProduct(),
                    transaction.getBranch(),
                    returnItem.quantity(),
                    stock.getReorderLevel(),
                    MovementType.RETURN,
                    MovementReferenceType.TRANSACTION_ITEM,
                    item.getId(),
                    transaction.getId(),
                    request.reason(),
                    actor);
            item.setReturnedQuantity(item.getReturnedQuantity() + returnItem.quantity());
        }

        boolean fullyReturned = transaction.getItems().stream()
                .allMatch(item -> item.getReturnedQuantity().equals(item.getQuantity()));
        transaction.setStatus(fullyReturned ? TransactionStatus.RETURNED : TransactionStatus.COMPLETED);
        TransactionResponse response = posMapper.toTransactionResponse(saleTransactionRepository.save(transaction));
        auditService.log(AuditEventType.RETURN_PROCESSED, currentUser,
                transaction.getBranch().getId(), "TRANSACTION", transaction.getId(), transaction.getReferenceNumber(),
                AuditService.details(
                        "items", request.items().size(),
                        "reason", request.reason()));
        return response;
    }

    private PaymentMethod parsePaymentMethod(String value) {
        try {
            return PaymentMethod.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unsupported payment method. Allowed: "
                    + java.util.Arrays.toString(PaymentMethod.values()));
        }
    }

    /** Feature flags were only enforced in the UI; the API must honour them too. */
    private void enforceFeatureFlags(TransactionRequest request, PaymentMethod paymentMethod, Long branchId) {
        boolean anyDiscount = request.items().stream()
                .anyMatch(item -> item.discount() != null && item.discount().signum() > 0);
        if (anyDiscount && !featureFlagService.isEnabled(FeatureFlagKey.POS_DISCOUNTS.name(), branchId)) {
            throw new IllegalArgumentException("Discounts are disabled for this branch");
        }
        if (paymentMethod == PaymentMethod.CREDIT
                && !featureFlagService.isEnabled(FeatureFlagKey.POS_CREDIT_PAYMENT.name(), branchId)) {
            throw new IllegalArgumentException("Credit payment is disabled for this branch");
        }
        if (request.customerId() != null
                && !featureFlagService.isEnabled(FeatureFlagKey.POS_CUSTOMER_SELECTION.name(), branchId)) {
            throw new IllegalArgumentException("Customer selection is disabled for this branch");
        }
    }

    private SaleTransaction requireTransaction(Long transactionId) {
        return saleTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new EntityNotFoundException("Transaction not found"));
    }

    private void ensureCanAccessTransaction(AuthUser currentUser, SaleTransaction transaction) {
        if (!currentUser.hasRole(RoleName.SUPER_ADMIN)
                && !transaction.getBranch().getId().equals(currentUser.getBranchId())) {
            throw new AccessDeniedException("You can only access transactions in your own branch");
        }
    }

    private String generateReferenceNumber(Long branchId) {
        return "TXN-" + branchId + "-" + DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS")
                .withZone(java.time.ZoneId.of("Asia/Colombo"))
                .format(Instant.now()) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
    }
}
