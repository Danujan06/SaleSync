package com.salesync.inventory.web;

import com.salesync.auth.security.AuthUser;
import com.salesync.common.dto.ProductRequest;
import com.salesync.common.dto.ProductResponse;
import com.salesync.inventory.service.ProductService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/inventory/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public List<ProductResponse> listProducts(
            @AuthenticationPrincipal AuthUser currentUser,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String search) {
        return productService.listProducts(currentUser, branchId, categoryId, search);
    }

    @GetMapping("/barcode/{code}")
    public ProductResponse getByBarcode(
            @PathVariable("code") String code,
            @AuthenticationPrincipal AuthUser currentUser,
            @RequestParam(required = false) Long branchId) {
        return productService.getByBarcode(code, currentUser, branchId);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER', 'INVENTORY_STAFF')")
    public ProductResponse createProduct(
            @Valid @RequestBody ProductRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return productService.createProduct(request, currentUser);
    }

    @PutMapping("/{productId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER', 'INVENTORY_STAFF')")
    public ProductResponse updateProduct(
            @PathVariable Long productId,
            @Valid @RequestBody ProductRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return productService.updateProduct(productId, request, currentUser);
    }

    @DeleteMapping("/{productId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER')")
    public void deleteProduct(@PathVariable Long productId, @AuthenticationPrincipal AuthUser currentUser) {
        productService.softDeleteProduct(productId, currentUser);
    }
}

