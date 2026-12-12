package com.salesync.inventory.service;

import com.salesync.common.dto.CategoryResponse;
import com.salesync.common.dto.ProductResponse;
import com.salesync.common.dto.PurchaseOrderItemResponse;
import com.salesync.common.dto.PurchaseOrderResponse;
import com.salesync.common.dto.StockLevelResponse;
import com.salesync.common.dto.SupplierResponse;
import com.salesync.common.dto.TransferItemResponse;
import com.salesync.common.dto.TransferResponse;
import com.salesync.inventory.domain.Category;
import com.salesync.inventory.domain.Product;
import com.salesync.inventory.domain.ProductStock;
import com.salesync.inventory.domain.PurchaseOrder;
import com.salesync.inventory.domain.PurchaseOrderItem;
import com.salesync.inventory.domain.StockTransfer;
import com.salesync.inventory.domain.StockTransferItem;
import com.salesync.inventory.domain.Supplier;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class InventoryMapper {

    public CategoryResponse toCategoryResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getDescription());
    }

    public SupplierResponse toSupplierResponse(Supplier supplier) {
        return new SupplierResponse(
                supplier.getId(),
                supplier.getName(),
                supplier.getPhone(),
                supplier.getEmail(),
                supplier.getAddress());
    }

    public ProductResponse toProductResponse(Product product, ProductStock stock) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getSku(),
                product.getBarcode(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getUnit(),
                product.getSellingPrice(),
                product.getCostPrice(),
                product.getDescription(),
                product.getImageUrl(),
                product.isActive(),
                stock != null ? stock.getQuantity() : 0,
                stock != null ? stock.getReorderLevel() : 0);
    }

    public StockLevelResponse toStockLevelResponse(ProductStock stock) {
        return new StockLevelResponse(
                stock.getProduct().getId(),
                stock.getProduct().getName(),
                stock.getProduct().getSku(),
                stock.getBranch().getId(),
                stock.getBranch().getName(),
                stock.getQuantity(),
                stock.getReorderLevel(),
                stock.getQuantity() <= stock.getReorderLevel());
    }

    public TransferResponse toTransferResponse(StockTransfer transfer) {
        List<TransferItemResponse> items = transfer.getItems().stream()
                .map(this::toTransferItemResponse)
                .toList();

        return new TransferResponse(
                transfer.getId(),
                transfer.getFromBranch().getId(),
                transfer.getFromBranch().getName(),
                transfer.getToBranch().getId(),
                transfer.getToBranch().getName(),
                transfer.getStatus().name(),
                transfer.getCreatedAt(),
                transfer.getApprovedBy() != null ? transfer.getApprovedBy().getFullName() : null,
                items);
    }

    public PurchaseOrderResponse toPurchaseOrderResponse(PurchaseOrder purchaseOrder) {
        List<PurchaseOrderItemResponse> items = purchaseOrder.getItems().stream()
                .map(this::toPurchaseOrderItemResponse)
                .toList();

        return new PurchaseOrderResponse(
                purchaseOrder.getId(),
                purchaseOrder.getSupplier().getId(),
                purchaseOrder.getSupplier().getName(),
                purchaseOrder.getBranch().getId(),
                purchaseOrder.getBranch().getName(),
                purchaseOrder.getStatus().name(),
                purchaseOrder.getTotalAmount(),
                purchaseOrder.getCreatedAt(),
                items);
    }

    private TransferItemResponse toTransferItemResponse(StockTransferItem item) {
        return new TransferItemResponse(item.getProduct().getId(), item.getProduct().getName(), item.getQuantity());
    }

    private PurchaseOrderItemResponse toPurchaseOrderItemResponse(PurchaseOrderItem item) {
        return new PurchaseOrderItemResponse(
                item.getProduct().getId(),
                item.getProduct().getName(),
                item.getQuantity(),
                item.getUnitCost());
    }
}
