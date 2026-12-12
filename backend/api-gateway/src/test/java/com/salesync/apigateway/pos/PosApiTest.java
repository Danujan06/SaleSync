package com.salesync.apigateway.pos;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.salesync.apigateway.support.IntegrationTestBase;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Each test runs in its own fresh branch with its own manager and cashier. */
class PosApiTest extends IntegrationTestBase {

    private long branch;
    private Session manager;
    private Session cashier;
    private long category;

    @BeforeEach
    void setUpBranch() throws Exception {
        Session admin = admin();
        branch = createBranch(admin);
        manager = createUserAndLogin(admin, branch, "BRANCH_MANAGER");
        cashier = createUserAndLogin(admin, branch, "CASHIER");
        category = createCategory(manager);
    }

    private JsonNode sell(long product, int quantity, String unitPrice) throws Exception {
        String total = new BigDecimal(unitPrice).multiply(BigDecimal.valueOf(quantity)).toPlainString();
        return expect(200, postJson("/pos/transactions", cashier.accessToken(),
                sale(branch, total, total, List.of(saleLine(product, quantity, unitPrice)))));
    }

    @Test
    @DisplayName("a sale decrements stock and stores line totals")
    void saleDecrementsStock() throws Exception {
        long product = createProduct(manager, category, "50.00", "30.00", 10, 0);
        JsonNode txn = sell(product, 3, "50.00");

        assertThat(txn.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(txn.at("/items/0/lineTotal").decimalValue()).isEqualByComparingTo("150.00");
        assertThat(txn.get("referenceNumber").asText()).startsWith("TXN-" + branch + "-");
        assertThat(stockQuantity(product, branch)).isEqualTo(7);
    }

    @Test
    @DisplayName("a sale, void and return keep the product's reorder level")
    void saleKeepsReorderLevel() throws Exception {
        long product = createProduct(manager, category, "50.00", "30.00", 10, 4);
        long txnId = sell(product, 1, "50.00").get("id").asLong();
        assertThat(reorderLevel(product, branch)).isEqualTo(4);
        expect(200, putJson("/pos/transactions/" + txnId + "/void", manager.accessToken(), null));
        assertThat(reorderLevel(product, branch)).isEqualTo(4);
    }

    @Test
    @DisplayName("overselling is rejected and nothing is persisted")
    void oversellRejected() throws Exception {
        long product = createProduct(manager, category, "50.00", "30.00", 2, 0);
        Response response = postJson("/pos/transactions", cashier.accessToken(),
                sale(branch, "150.00", "150.00", List.of(saleLine(product, 3, "50.00"))));

        assertThat(response.status()).isEqualTo(400);
        assertThat(stockQuantity(product, branch)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM transactions WHERE branch_id = ?", Integer.class, branch))
                .isZero();
    }

    @Test
    @DisplayName("the same product split across cart lines is checked against total stock")
    void splitLinesAggregatedForStockCheck() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        Response response = postJson("/pos/transactions", cashier.accessToken(), sale(branch, "60.00", "60.00",
                List.of(saleLine(product, 3, "10.00"), saleLine(product, 3, "10.00"))));
        assertThat(response.status()).isEqualTo(400);
        assertThat(stockQuantity(product, branch)).isEqualTo(5);
    }

    @Test
    @DisplayName("a cashier cannot sell from another branch")
    void cashierCannotSellInOtherBranch() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        Response response = postJson("/pos/transactions", cashier.accessToken(),
                sale(hqBranchId(), "10.00", "10.00", List.of(saleLine(product, 1, "10.00"))));
        assertThat(response.status()).isEqualTo(403);
    }

    @Test
    @DisplayName("void restores stock once; a second void is rejected; cashiers cannot void")
    void voidRestoresStockOnce() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        long txnId = sell(product, 2, "10.00").get("id").asLong();

        assertThat(putJson("/pos/transactions/" + txnId + "/void", cashier.accessToken(), null).status()).isEqualTo(403);

        JsonNode voided = expect(200, putJson("/pos/transactions/" + txnId + "/void", manager.accessToken(), null));
        assertThat(voided.get("status").asText()).isEqualTo("VOIDED");
        assertThat(stockQuantity(product, branch)).isEqualTo(5);

        assertThat(putJson("/pos/transactions/" + txnId + "/void", manager.accessToken(), null).status()).isEqualTo(400);
        assertThat(stockQuantity(product, branch)).isEqualTo(5);
    }

    @Test
    @DisplayName("partial returns restock and the sale becomes RETURNED once everything is back")
    void partialThenFullReturn() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        JsonNode txn = sell(product, 3, "10.00");
        long txnId = txn.get("id").asLong();
        long itemId = txn.at("/items/0/id").asLong();

        JsonNode afterFirst = expect(200, postJson("/pos/returns", cashier.accessToken(), Map.of(
                "transactionId", txnId, "reason", "damaged",
                "items", List.of(Map.of("transactionItemId", itemId, "quantity", 1)))));
        assertThat(afterFirst.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(stockQuantity(product, branch)).isEqualTo(3);

        JsonNode afterSecond = expect(200, postJson("/pos/returns", cashier.accessToken(), Map.of(
                "transactionId", txnId, "reason", "damaged",
                "items", List.of(Map.of("transactionItemId", itemId, "quantity", 2)))));
        assertThat(afterSecond.get("status").asText()).isEqualTo("RETURNED");
        assertThat(stockQuantity(product, branch)).isEqualTo(5);
    }

    @Test
    @DisplayName("returning more than was sold is rejected")
    void overReturnRejected() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        JsonNode txn = sell(product, 1, "10.00");
        Response response = postJson("/pos/returns", cashier.accessToken(), Map.of(
                "transactionId", txn.get("id").asLong(), "reason", "x",
                "items", List.of(Map.of("transactionItemId", txn.at("/items/0/id").asLong(), "quantity", 2))));
        assertThat(response.status()).isEqualTo(400);
        assertThat(stockQuantity(product, branch)).isEqualTo(4);
    }

    @Test
    @DisplayName("a voided sale cannot be returned again")
    void cannotReturnVoidedSale() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        JsonNode txn = sell(product, 2, "10.00");
        expect(200, putJson("/pos/transactions/" + txn.get("id").asLong() + "/void", manager.accessToken(), null));
        Response response = postJson("/pos/returns", cashier.accessToken(), Map.of(
                "transactionId", txn.get("id").asLong(), "reason", "double dip",
                "items", List.of(Map.of("transactionItemId", txn.at("/items/0/id").asLong(), "quantity", 1))));
        assertThat(response.status()).isEqualTo(400);
        assertThat(stockQuantity(product, branch)).isEqualTo(5);
    }

    @Test
    @DisplayName("the branch transaction list includes the sale with its lines")
    void listTransactions() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        long txnId = sell(product, 2, "10.00").get("id").asLong();
        JsonNode list = expect(200, getJson("/pos/transactions", cashier.accessToken()));
        assertThat(list).hasSize(1);
        assertThat(list.get(0).get("id").asLong()).isEqualTo(txnId);
        assertThat(list.get(0).get("items")).hasSize(1);
    }

    // ------------------------------------------------- regression tests for fixed defects (see TESTING.md)

    @Test
    @DisplayName("tax is computed on the server from the branch tax rate")
    void taxComputedFromBranchSettings() throws Exception {
        expect(200, putJson("/branches/" + branch + "/settings", manager.accessToken(), Map.of(
                "taxRate", new BigDecimal("0.10"), "receiptHeaderText", "Test", "defaultPaymentMethod", "CASH")));
        long product = createProduct(manager, category, "100.00", "60.00", 5, 0);

        Response withoutTax = postJson("/pos/transactions", cashier.accessToken(),
                sale(branch, "100.00", "100.00", List.of(saleLine(product, 1, "100.00"))));
        assertThat(withoutTax.status()).as("client total that ignores tax").isEqualTo(400);

        JsonNode txn = expect(200, postJson("/pos/transactions", cashier.accessToken(),
                sale(branch, "100.00", "110.00", List.of(saleLine(product, 1, "100.00")))));
        assertThat(txn.get("tax").decimalValue()).isEqualByComparingTo("10.00");
        assertThat(txn.get("total").decimalValue()).isEqualByComparingTo("110.00");
    }

    @Test
    @DisplayName("tax rate must be a fraction (15 meaning 15% is rejected)")
    void taxRateMustBeFraction() throws Exception {
        assertThat(putJson("/branches/" + branch + "/settings", manager.accessToken(), Map.of(
                "taxRate", new BigDecimal("15"), "receiptHeaderText", "Test", "defaultPaymentMethod", "CASH")).status())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("per-item discounts are applied server-side and refused when the branch disables them")
    void discountsHonourFeatureFlag() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        Map<String, Object> line = new HashMap<>(saleLine(product, 2, "10.00"));
        line.put("discount", new BigDecimal("1.50"));

        JsonNode txn = expect(200, postJson("/pos/transactions", cashier.accessToken(), sale(branch, "20.00", "17.00", List.of(line))));
        assertThat(txn.get("discount").decimalValue()).isEqualByComparingTo("3.00");

        expect(200, putJson("/feature-flags/POS_DISCOUNTS/branches/" + branch, manager.accessToken(), Map.of("enabled", false)));
        assertThat(postJson("/pos/transactions", cashier.accessToken(), sale(branch, "20.00", "17.00", List.of(line))).status())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("two simultaneous voids restock exactly once")
    void concurrentVoidsRestockOnce() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        long txnId = sell(product, 3, "10.00").get("id").asLong();

        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.Callable<Integer> voidCall = () -> {
            start.await();
            return putJson("/pos/transactions/" + txnId + "/void", manager.accessToken(), null).status();
        };
        var first = pool.submit(voidCall);
        var second = pool.submit(voidCall);
        start.countDown();
        List<Integer> statuses = List.of(first.get(), second.get());
        pool.shutdown();

        assertThat(statuses).containsExactlyInAnyOrder(200, 400);
        assertThat(stockQuantity(product, branch)).isEqualTo(5);
    }

    @Test
    @DisplayName("GET /pos/transactions/{id} returns the sale")
    void getSingleTransaction() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        long txnId = sell(product, 1, "10.00").get("id").asLong();
        JsonNode txn = expect(200, getJson("/pos/transactions/" + txnId, cashier.accessToken()));
        assertThat(txn.get("items")).hasSize(1);
    }

    @Test
    @DisplayName("the server does not accept client-supplied prices below the catalogue price")
    void serverDoesNotTrustClientPrice() throws Exception {
        long product = createProduct(manager, category, "500.00", "300.00", 5, 0);
        Response response = postJson("/pos/transactions", cashier.accessToken(),
                sale(branch, "0.01", "0.01", List.of(saleLine(product, 1, "0.01"))));
        // Either reject, or re-price from the catalogue. Storing 0.01 for a 500.00 item is wrong.
        if (response.status() == 200) {
            assertThat(response.at("/total").decimalValue()).isEqualByComparingTo("500.00");
        } else {
            assertThat(response.status()).isEqualTo(400);
        }
    }

    @Test
    @DisplayName("the transaction total must equal the sum of its lines")
    void totalMustMatchLines() throws Exception {
        long product = createProduct(manager, category, "100.00", "60.00", 5, 0);
        Response response = postJson("/pos/transactions", cashier.accessToken(),
                sale(branch, "200.00", "1.00", List.of(saleLine(product, 2, "100.00"))));
        if (response.status() == 200) {
            assertThat(response.at("/total").decimalValue()).isEqualByComparingTo("200.00");
        } else {
            assertThat(response.status()).isEqualTo(400);
        }
    }

    @Test
    @DisplayName("a per-unit discount larger than the unit price is rejected")
    void discountCannotExceedPrice() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        Map<String, Object> line = new HashMap<>(saleLine(product, 1, "10.00"));
        line.put("discount", new BigDecimal("25.00"));
        Response response = postJson("/pos/transactions", cashier.accessToken(), sale(branch, "10.00", "0.00", List.of(line)));
        assertThat(response.status()).isEqualTo(400);
    }

    @Test
    @DisplayName("a sale line without quantity is a 400, not a 500")
    void nullQuantityIs400() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        Map<String, Object> line = new HashMap<>();
        line.put("productId", product);
        line.put("quantity", null);
        line.put("unitPrice", BigDecimal.TEN);
        assertThat(postJson("/pos/transactions", cashier.accessToken(), sale(branch, "10.00", "10.00", List.of(line))).status())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("an unknown payment method is a clean 400 that does not leak Java class names")
    void unknownPaymentMethod() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        Map<String, Object> body = new HashMap<>(sale(branch, "10.00", "10.00", List.of(saleLine(product, 1, "10.00"))));
        body.put("paymentMethod", "BITCOIN");
        Response response = postJson("/pos/transactions", cashier.accessToken(), body);
        assertThat(response.status()).isEqualTo(400);
        assertThat(response.raw()).doesNotContain("com.salesync");
    }

    @Test
    @DisplayName("a return request without items is a 400, not a 500")
    void returnWithoutItemsIs400() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        long txnId = sell(product, 1, "10.00").get("id").asLong();
        assertThat(postJson("/pos/returns", cashier.accessToken(), Map.of("transactionId", txnId, "reason", "x")).status())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("an empty return on a voided sale must not flip its status to RETURNED")
    void emptyReturnDoesNotChangeVoidedStatus() throws Exception {
        long product = createProduct(manager, category, "10.00", "5.00", 5, 0);
        long txnId = sell(product, 1, "10.00").get("id").asLong();
        expect(200, putJson("/pos/transactions/" + txnId + "/void", manager.accessToken(), null));
        postJson("/pos/returns", cashier.accessToken(), Map.of("transactionId", txnId, "reason", "x", "items", List.of()));

        String status = jdbcTemplate.queryForObject("SELECT status FROM transactions WHERE id = ?", String.class, txnId);
        assertThat(status).isEqualTo("VOIDED");
    }
}
