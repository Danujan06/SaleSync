package com.salesync.inventory.web;

import com.salesync.auth.security.AuthUser;
import com.salesync.common.dto.ProductImportCommitRequest;
import com.salesync.common.dto.ProductImportCommitResponse;
import com.salesync.common.dto.ProductImportPreviewResponse;
import com.salesync.common.dto.ProductRequest;
import com.salesync.common.dto.ProductResponse;
import com.salesync.inventory.service.ProductImportService;
import com.salesync.inventory.service.ProductService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/inventory/products")
public class ProductController {

    private final ProductService productService;
    private final ProductImportService productImportService;

    public ProductController(ProductService productService, ProductImportService productImportService) {
        this.productService = productService;
        this.productImportService = productImportService;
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

    @PostMapping(path = "/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER', 'INVENTORY_STAFF')")
    public ProductImportPreviewResponse previewImport(
            @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal AuthUser currentUser) {
        return productImportService.previewImport(file, currentUser);
    }

    @GetMapping("/import/template")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER', 'INVENTORY_STAFF')")
    public ResponseEntity<ByteArrayResource> downloadImportTemplate() {
        byte[] fileContent = productImportService.generateTemplate();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=product-import-template.xlsx")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .contentLength(fileContent.length)
                .body(new ByteArrayResource(fileContent));
    }

    @PostMapping("/import/commit")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER', 'INVENTORY_STAFF')")
    public ProductImportCommitResponse commitImport(
            @Valid @RequestBody ProductImportCommitRequest request,
            @AuthenticationPrincipal AuthUser currentUser) {
        return productImportService.commitImport(request, currentUser);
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

