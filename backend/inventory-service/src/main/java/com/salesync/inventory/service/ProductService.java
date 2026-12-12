package com.salesync.inventory.service;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.AuditEventType;
import com.salesync.auth.domain.Branch;
import com.salesync.auth.repository.AppUserRepository;
import com.salesync.auth.security.AuthUser;
import com.salesync.auth.service.AuditService;
import com.salesync.common.dto.ProductRequest;
import com.salesync.common.dto.ProductResponse;
import com.salesync.inventory.domain.MovementReferenceType;
import com.salesync.inventory.domain.MovementType;
import com.salesync.inventory.domain.Product;
import com.salesync.inventory.domain.ProductStock;
import com.salesync.inventory.repository.ProductRepository;
import com.salesync.inventory.repository.ProductStockRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;
    private final ProductStockRepository productStockRepository;
    private final CategoryService categoryService;
    private final InventoryAccessService inventoryAccessService;
    private final InventoryMapper inventoryMapper;
    private final StockMutationService stockMutationService;
    private final AppUserRepository appUserRepository;
    private final AuditService auditService;

    public ProductService(
            ProductRepository productRepository,
            ProductStockRepository productStockRepository,
            CategoryService categoryService,
            InventoryAccessService inventoryAccessService,
            InventoryMapper inventoryMapper,
            StockMutationService stockMutationService,
            AppUserRepository appUserRepository,
            AuditService auditService) {
        this.productRepository = productRepository;
        this.productStockRepository = productStockRepository;
        this.categoryService = categoryService;
        this.inventoryAccessService = inventoryAccessService;
        this.inventoryMapper = inventoryMapper;
        this.stockMutationService = stockMutationService;
        this.appUserRepository = appUserRepository;
        this.auditService = auditService;
    }

    public List<ProductResponse> listProducts(AuthUser currentUser, Long branchId, Long categoryId, String search) {
        Long resolvedBranchId = inventoryAccessService.resolveBranchId(branchId, currentUser);
        List<Product> products = productRepository.findByActiveTrueOrderByNameAsc();
        if (products.isEmpty()) {
            return List.of();
        }
        Map<Long, ProductStock> stockByProductId = productStockRepository.findByBranchIdAndProductIdIn(
                        resolvedBranchId,
                        products.stream().map(Product::getId).toList())
                .stream()
                .collect(Collectors.toMap(stock -> stock.getProduct().getId(), Function.identity()));

        String normalizedSearch = StringUtils.hasText(search) ? search.trim().toLowerCase() : null;
        return products.stream()
                .filter(product -> categoryId == null || product.getCategory().getId().equals(categoryId))
                .filter(product -> matchesSearch(product, normalizedSearch))
                .map(product -> inventoryMapper.toProductResponse(product, stockByProductId.get(product.getId())))
                .sorted(Comparator.comparing(ProductResponse::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public ProductResponse getByBarcode(String barcode, AuthUser currentUser, Long branchId) {
        Long resolvedBranchId = inventoryAccessService.resolveBranchId(branchId, currentUser);
        Product product = productRepository.findByBarcode(barcode)
                .filter(Product::isActive)
                .orElseThrow(() -> new EntityNotFoundException("Product not found for barcode"));
        ProductStock stock = productStockRepository.findByProductIdAndBranchId(product.getId(), resolvedBranchId)
                .orElse(null);
        return inventoryMapper.toProductResponse(product, stock);
    }

    @Transactional
    public ProductResponse createProduct(ProductRequest request, AuthUser currentUser) {
        log.info("Creating new product with SKU: '{}', name: '{}'", request.sku(), request.name());
        validateUniqueness(request, null);

        Branch branch = inventoryAccessService.resolveBranchEntity(null, currentUser);
        AppUser actor = appUserRepository.findById(currentUser.getId()).orElseThrow();

        Product product = new Product();
        applyProductFields(product, request);
        product.setActive(true);
        Product savedProduct = productRepository.save(product);

        ProductStock stock = stockMutationService.ensureStockWithReorderLevel(savedProduct, branch, safeInt(request.reorderLevel()));
        if (safeInt(request.initialQuantity()) > 0) {
            stock = stockMutationService.upsertStock(
                    savedProduct,
                    branch,
                    safeInt(request.initialQuantity()),
                    safeInt(request.reorderLevel()),
                    MovementType.PURCHASE,
                    MovementReferenceType.PRODUCT_BOOTSTRAP,
                    null,
                    null,
                    "Initial stock on product creation",
                    actor);
        }

        auditService.log(AuditEventType.PRODUCT_CREATED, currentUser,
                branch.getId(), "PRODUCT", savedProduct.getId(), savedProduct.getName(),
                AuditService.details(
                        "sku", savedProduct.getSku(),
                        "sellingPrice", savedProduct.getSellingPrice(),
                        "costPrice", savedProduct.getCostPrice()));
        return inventoryMapper.toProductResponse(savedProduct, stock);
    }

    @Transactional
    public ProductResponse updateProduct(Long productId, ProductRequest request, AuthUser currentUser) {
        log.info("Updating product ID: {}, new SKU: '{}', new name: '{}'", productId, request.sku(), request.name());
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new EntityNotFoundException("Product not found"));
        validateUniqueness(request, productId);

        Branch branch = inventoryAccessService.resolveBranchEntity(null, currentUser);
        applyProductFields(product, request);
        Product savedProduct = productRepository.save(product);
        ProductStock stock = request.reorderLevel() != null
                ? stockMutationService.ensureStockWithReorderLevel(savedProduct, branch, request.reorderLevel())
                : stockMutationService.ensureStock(savedProduct, branch);

        auditService.log(AuditEventType.PRODUCT_UPDATED, currentUser,
                branch.getId(), "PRODUCT", savedProduct.getId(), savedProduct.getName(),
                AuditService.details(
                        "sku", savedProduct.getSku(),
                        "sellingPrice", savedProduct.getSellingPrice(),
                        "costPrice", savedProduct.getCostPrice()));
        return inventoryMapper.toProductResponse(savedProduct, stock);
    }

    @Transactional
    public void softDeleteProduct(Long productId, AuthUser currentUser) {
        log.info("Soft deleting product ID: {}", productId);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new EntityNotFoundException("Product not found"));
        product.setActive(false);
        productRepository.save(product);

        auditService.log(AuditEventType.PRODUCT_DEACTIVATED, currentUser,
                "PRODUCT", product.getId(), product.getName(),
                AuditService.details("sku", product.getSku()));
    }

    public Product requireProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new EntityNotFoundException("Product not found"));
    }

    private void applyProductFields(Product product, ProductRequest request) {
        product.setName(request.name().trim());
        product.setSku(request.sku().trim());
        product.setBarcode(StringUtils.hasText(request.barcode()) ? request.barcode().trim() : null);
        product.setCategory(categoryService.requireCategory(request.categoryId()));
        product.setUnit(request.unit().trim());
        product.setSellingPrice(request.sellingPrice());
        product.setCostPrice(request.costPrice());
        product.setDescription(request.description());
        product.setImageUrl(request.imageUrl());
    }

    private void validateUniqueness(ProductRequest request, Long currentId) {
        if (currentId == null) {
            if (productRepository.existsBySkuIgnoreCase(request.sku().trim())) {
                throw new IllegalArgumentException("SKU already exists");
            }
        } else if (productRepository.existsBySkuIgnoreCaseAndIdNot(request.sku().trim(), currentId)) {
            throw new IllegalArgumentException("SKU already exists");
        }

        if (StringUtils.hasText(request.barcode())) {
            String barcode = request.barcode().trim();
            if (currentId == null) {
                productRepository.findByBarcode(barcode).ifPresent(product -> {
                    throw new IllegalArgumentException("Barcode already exists");
                });
            } else if (productRepository.existsByBarcodeAndIdNot(barcode, currentId)) {
                throw new IllegalArgumentException("Barcode already exists");
            }
        }
    }

    private boolean matchesSearch(Product product, String search) {
        if (!StringUtils.hasText(search)) {
            return true;
        }
        return product.getName().toLowerCase().contains(search)
                || product.getSku().toLowerCase().contains(search)
                || (product.getBarcode() != null && product.getBarcode().toLowerCase().contains(search));
    }

    private int safeInt(Integer value) {
        return value != null ? value : 0;
    }
}
