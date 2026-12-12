package com.salesync.apigateway.reporting;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.salesync.apigateway.support.IntegrationTestBase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Each test uses a brand-new branch so report figures only contain this test's sales. */
class ReportingApiTest extends IntegrationTestBase {

    private long branch;
    private Session manager;
    private Session cashier;
    private long productA;
    private long productB;

    @BeforeEach
    void setUp() throws Exception {
        Session admin = admin();
        branch = createBranch(admin);
        manager = createUserAndLogin(admin, branch, "BRANCH_MANAGER");
        cashier = createUserAndLogin(admin, branch, "CASHIER");
        long category = createCategory(manager);
        productA = createProduct(manager, category, "100.00", "60.00", 50, 0);
        productB = createProduct(manager, category, "40.00", "10.00", 50, 0);
    }

    /** One sale with two lines: 2 x A @100 + 1 x B @40 = 240. Cost = 2*60 + 1*10 = 130. */
    private JsonNode sellTwoLineBasketDetail() throws Exception {
        return expect(200, postJson("/pos/transactions", cashier.accessToken(), sale(branch, "240.00", "240.00",
                List.of(saleLine(productA, 2, "100.00"), saleLine(productB, 1, "40.00")))));
    }

    private long sellTwoLineBasket() throws Exception {
        return sellTwoLineBasketDetail().get("id").asLong();
    }

    @Test
    @DisplayName("dashboard KPIs count revenue, transactions and units for the branch")
    void dashboardKpis() throws Exception {
        sellTwoLineBasket();
        JsonNode summary = expect(200, getJson("/reports/dashboard", manager.accessToken())).get("summary");
        assertThat(summary.toString()).contains("240");
        JsonNode top = expect(200, getJson("/reports/sales/top-products", manager.accessToken()));
        assertThat(top).hasSize(2);
        assertThat(top.get(0).get("productId").asLong()).isEqualTo(productA);
    }

    @Test
    @DisplayName("voided sales are excluded from revenue")
    void voidedExcluded() throws Exception {
        long txn = sellTwoLineBasket();
        expect(200, putJson("/pos/transactions/" + txn + "/void", manager.accessToken(), null));
        JsonNode cashiers = expect(200, getJson("/reports/sales/by-cashier", manager.accessToken()));
        assertThat(cashiers).isEmpty();
    }

    @Test
    @DisplayName("cashiers cannot read reports; managers cannot read other branches")
    void reportAccessControl() throws Exception {
        assertThat(getJson("/reports/dashboard", cashier.accessToken()).status()).isEqualTo(403);
        assertThat(getJson("/reports/dashboard?branchId=" + hqBranchId(), manager.accessToken()).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("from after to is a 400")
    void invalidRange() throws Exception {
        assertThat(getJson("/reports/financial/summary?from=2026-02-01&to=2026-01-01", manager.accessToken()).status())
                .isEqualTo(400);
    }

    // ------------------------------------------------- regression tests for fixed defects (see TESTING.md)

    @Test
    @DisplayName("financial summary revenue is not multiplied by the number of lines per sale")
    void financialRevenueNotInflated() throws Exception {
        sellTwoLineBasket();
        JsonNode financial = expect(200, getJson("/reports/financial/summary", manager.accessToken()));
        assertThat(financial.get("revenue").decimalValue()).isEqualByComparingTo("240.00");
        assertThat(financial.get("estimatedCost").decimalValue()).isEqualByComparingTo("130.00");
        assertThat(financial.get("grossProfit").decimalValue()).isEqualByComparingTo("110.00");
        assertThat(financial.get("averageTransactionValue").decimalValue()).isEqualByComparingTo("240.00");
    }

    @Test
    @DisplayName("returned items are taken out of revenue")
    void returnsReduceRevenue() throws Exception {
        JsonNode detail = sellTwoLineBasketDetail();
        long txn = detail.get("id").asLong();
        long lineB = 0;
        for (JsonNode item : detail.get("items")) {
            if (item.get("productId").asLong() == productB) {
                lineB = item.get("id").asLong();
            }
        }
        expect(200, postJson("/pos/returns", cashier.accessToken(), Map.of(
                "transactionId", txn, "reason", "unwanted",
                "items", List.of(Map.of("transactionItemId", lineB, "quantity", 1)))));

        JsonNode cashiers = expect(200, getJson("/reports/sales/by-cashier", manager.accessToken()));
        assertThat(cashiers.get(0).get("revenue").decimalValue()).isEqualByComparingTo("200.00");
    }
}
