package com.salesync.apigateway.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.salesync.apigateway.support.IntegrationTestBase;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class InventoryApiTest extends IntegrationTestBase {

    @Test
    @DisplayName("creating a product with initial quantity creates stock and a movement row")
    void createProductBootstrapsStock() throws Exception {
        Session admin = admin();
        long product = createProduct(admin, createCategory(admin), "100.00", "60.00", 25, 5);

        assertThat(stockQuantity(product, hqBranchId())).isEqualTo(25);
        assertThat(reorderLevel(product, hqBranchId())).isEqualTo(5);
        Integer movements = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM stock_movements WHERE product_id = ? AND quantity_before = 0 AND quantity_after = 25",
                Integer.class, product);
        assertThat(movements).isEqualTo(1);
    }

    @Test
    @DisplayName("duplicate SKU (case-insensitive) is rejected")
    void duplicateSkuRejected() throws Exception {
        Session admin = admin();
        long category = createCategory(admin);
        String sku = unique("DUP");
        Map<String, Object> body = new HashMap<>(Map.of(
                "name", "First", "sku", sku, "categoryId", category, "unit", "pcs",
                "sellingPrice", BigDecimal.TEN, "costPrice", BigDecimal.ONE));
        expect(200, postJson("/inventory/products", admin.accessToken(), body));
        body.put("sku", sku.toLowerCase());
        body.put("name", "Second");
        assertThat(postJson("/inventory/products", admin.accessToken(), body).status()).isEqualTo(400);
    }

    @Test
    @DisplayName("stock adjustment cannot push stock below zero and leaves stock untouched")
    void adjustmentCannotGoNegative() throws Exception {
        Session admin = admin();
        long product = createProduct(admin, createCategory(admin), "10.00", "5.00", 3, 0);

        Response response = postJson("/inventory/stock/adjust", admin.accessToken(),
                Map.of("productId", product, "quantityDelta", -4, "reason", "count correction"));
        assertThat(response.status()).isEqualTo(400);
        assertThat(stockQuantity(product, hqBranchId())).isEqualTo(3);

        expect(200, postJson("/inventory/stock/adjust", admin.accessToken(),
                Map.of("productId", product, "quantityDelta", -3, "reason", "count correction")));
        assertThat(stockQuantity(product, hqBranchId())).isZero();
    }

    @Test
    @DisplayName("a cashier cannot adjust stock")
    void cashierCannotAdjustStock() throws Exception {
        Session admin = admin();
        long product = createProduct(admin, createCategory(admin), "10.00", "5.00", 3, 0);
        Session cashier = createUserAndLogin(admin, hqBranchId(), "CASHIER");
        Response response = postJson("/inventory/stock/adjust", cashier.accessToken(),
                Map.of("productId", product, "quantityDelta", 100, "reason", "free stock"));
        assertThat(response.status()).isEqualTo(403);
    }

    @Test
    @DisplayName("non-admin users cannot read another branch's stock")
    void branchIsolationOnStock() throws Exception {
        Session admin = admin();
        long otherBranch = createBranch(admin);
        Session staff = createUserAndLogin(admin, hqBranchId(), "INVENTORY_STAFF");
        assertThat(getJson("/inventory/stock?branchId=" + otherBranch, staff.accessToken()).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("purchase order receipt adds stock and records the total")
    void purchaseOrderAddsStock() throws Exception {
        Session admin = admin();
        long product = createProduct(admin, createCategory(admin), "10.00", "5.00", 2, 0);
        JsonNode po = expect(200, postJson("/inventory/purchase-orders", admin.accessToken(), Map.of(
                "supplierId", createSupplier(admin),
                "items", List.of(Map.of("productId", product, "quantity", 8, "unitCost", new BigDecimal("4.25"))))));

        assertThat(po.get("totalAmount").decimalValue()).isEqualByComparingTo("34.00");
        assertThat(stockQuantity(product, hqBranchId())).isEqualTo(10);
    }

    @Test
    @DisplayName("transfer: create is pending, approval moves stock, second approval is rejected")
    void transferLifecycle() throws Exception {
        Session admin = admin();
        long hq = hqBranchId();
        long destination = createBranch(admin);
        long product = createProduct(admin, createCategory(admin), "10.00", "5.00", 10, 0);

        JsonNode transfer = expect(200, postJson("/inventory/transfers", admin.accessToken(), Map.of(
                "toBranchId", destination,
                "items", List.of(Map.of("productId", product, "quantity", 4)))));
        assertThat(transfer.get("status").asText()).isEqualTo("PENDING");
        assertThat(stockQuantity(product, hq)).as("pending transfer must not move stock").isEqualTo(10);

        long transferId = transfer.get("id").asLong();
        expect(200, putJson("/inventory/transfers/" + transferId + "/approve", admin.accessToken(), null));
        assertThat(stockQuantity(product, hq)).isEqualTo(6);
        assertThat(stockQuantity(product, destination)).isEqualTo(4);

        assertThat(putJson("/inventory/transfers/" + transferId + "/approve", admin.accessToken(), null).status())
                .isEqualTo(400);
        assertThat(stockQuantity(product, hq)).isEqualTo(6);
    }

    @Test
    @DisplayName("transfer approval fails atomically when the source no longer has enough stock")
    void transferApprovalIsAtomic() throws Exception {
        Session admin = admin();
        long hq = hqBranchId();
        long destination = createBranch(admin);
        long category = createCategory(admin);
        long a = createProduct(admin, category, "10.00", "5.00", 10, 0);
        long b = createProduct(admin, category, "10.00", "5.00", 10, 0);

        long transferId = expect(200, postJson("/inventory/transfers", admin.accessToken(), Map.of(
                "toBranchId", destination,
                "items", List.of(Map.of("productId", a, "quantity", 5), Map.of("productId", b, "quantity", 5)))))
                .get("id").asLong();
        // Stock of b is sold off before approval.
        expect(200, postJson("/inventory/stock/adjust", admin.accessToken(),
                Map.of("productId", b, "quantityDelta", -8, "reason", "damaged")));

        assertThat(putJson("/inventory/transfers/" + transferId + "/approve", admin.accessToken(), null).status())
                .isEqualTo(400);
        assertThat(stockQuantity(a, hq)).isEqualTo(10);
        assertThat(stockQuantity(a, destination)).isZero();
    }

    @Test
    @DisplayName("two simultaneous approvals move stock exactly once")
    void concurrentApprovalsMoveStockOnce() throws Exception {
        Session admin = admin();
        long destination = createBranch(admin);
        long product = createProduct(admin, createCategory(admin), "10.00", "5.00", 10, 0);
        long transferId = expect(200, postJson("/inventory/transfers", admin.accessToken(), Map.of(
                "toBranchId", destination, "items", List.of(Map.of("productId", product, "quantity", 4)))))
                .get("id").asLong();

        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.Callable<Integer> approve = () -> {
            start.await();
            return putJson("/inventory/transfers/" + transferId + "/approve", admin.accessToken(), null).status();
        };
        var first = pool.submit(approve);
        var second = pool.submit(approve);
        start.countDown();
        List<Integer> statuses = List.of(first.get(), second.get());
        pool.shutdown();

        assertThat(statuses).containsExactlyInAnyOrder(200, 400);
        assertThat(stockQuantity(product, hqBranchId())).isEqualTo(6);
        assertThat(stockQuantity(product, destination)).isEqualTo(4);
    }

    @Test
    @DisplayName("transfer to the same branch is rejected")
    void transferToSameBranchRejected() throws Exception {
        Session admin = admin();
        long product = createProduct(admin, createCategory(admin), "10.00", "5.00", 10, 0);
        assertThat(postJson("/inventory/transfers", admin.accessToken(), Map.of(
                "toBranchId", hqBranchId(),
                "items", List.of(Map.of("productId", product, "quantity", 1)))).status()).isEqualTo(400);
    }

    // ------------------------------------------------- regression tests for fixed defects (see TESTING.md)

    @Test
    @DisplayName("receiving a purchase order keeps the product's reorder level")
    void purchaseOrderKeepsReorderLevel() throws Exception {
        Session admin = admin();
        long product = createProduct(admin, createCategory(admin), "10.00", "5.00", 2, 15);
        expect(200, postJson("/inventory/purchase-orders", admin.accessToken(), Map.of(
                "supplierId", createSupplier(admin),
                "items", List.of(Map.of("productId", product, "quantity", 1, "unitCost", BigDecimal.ONE)))));

        assertThat(reorderLevel(product, hqBranchId())).isEqualTo(15);
    }

    @Test
    @DisplayName("a transfer line without quantity is a 400, not a 500")
    void transferNullQuantityIs400() throws Exception {
        Session admin = admin();
        long product = createProduct(admin, createCategory(admin), "10.00", "5.00", 10, 0);
        Map<String, Object> line = new HashMap<>();
        line.put("productId", product);
        line.put("quantity", null);
        assertThat(postJson("/inventory/transfers", admin.accessToken(), Map.of(
                "toBranchId", createBranch(admin), "items", List.of(line))).status()).isEqualTo(400);
    }

    @Test
    @DisplayName("a transfer request whose lines together exceed stock is rejected up front")
    void transferDuplicateLinesExceedingStockRejected() throws Exception {
        Session admin = admin();
        long product = createProduct(admin, createCategory(admin), "10.00", "5.00", 5, 0);
        Response response = postJson("/inventory/transfers", admin.accessToken(), Map.of(
                "toBranchId", createBranch(admin),
                "items", List.of(Map.of("productId", product, "quantity", 4), Map.of("productId", product, "quantity", 4))));
        assertThat(response.status()).isEqualTo(400);
    }
}
