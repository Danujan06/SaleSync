package com.salesync.apigateway.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Base for end-to-end API tests: boots the whole application (all modules) against the
 * migrated MySQL test schema and drives it over HTTP through MockMvc, including the real
 * JWT security filter chain. Every fixture gets a unique suffix so test classes can share
 * one database without interfering.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestDatabaseConfig.class)
public abstract class IntegrationTestBase {

    protected static final String ADMIN_USERNAME = "admin";
    protected static final String ADMIN_PASSWORD = "Admin@123";
    protected static final String DEFAULT_PASSWORD = "Passw0rd!";

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    // ------------------------------------------------------------------ HTTP helpers

    protected record Response(int status, JsonNode body, String raw) {
        public JsonNode at(String pointer) {
            return body.at(pointer);
        }
    }

    protected Response call(MockHttpServletRequestBuilder builder, String token, Object body) throws Exception {
        if (token != null) {
            builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON)
                    .content(body instanceof String s ? s : objectMapper.writeValueAsString(body));
        }
        MvcResult result = mockMvc.perform(builder).andReturn();
        String raw = result.getResponse().getContentAsString();
        JsonNode json = raw.isBlank() ? objectMapper.nullNode() : safeParse(raw);
        return new Response(result.getResponse().getStatus(), json, raw);
    }

    private JsonNode safeParse(String raw) {
        try {
            return objectMapper.readTree(raw);
        } catch (Exception exception) {
            return objectMapper.getNodeFactory().textNode(raw);
        }
    }

    protected Response getJson(String url, String token) throws Exception {
        return call(get(url), token, null);
    }

    protected Response postJson(String url, String token, Object body) throws Exception {
        return call(post(url), token, body);
    }

    protected Response putJson(String url, String token, Object body) throws Exception {
        return call(put(url), token, body);
    }

    protected Response deleteJson(String url, String token) throws Exception {
        return call(delete(url), token, null);
    }

    /** Fails loudly (with the response body) when the status is not the expected one. */
    protected JsonNode expect(int status, Response response) {
        if (response.status() != status) {
            throw new AssertionError("Expected HTTP " + status + " but got " + response.status() + ": " + response.raw());
        }
        return response.body();
    }

    // ------------------------------------------------------------------ auth helpers

    protected record Session(String accessToken, String refreshToken, long userId, Long branchId) {
    }

    protected Session login(String username, String password) throws Exception {
        JsonNode body = expect(200, postJson("/auth/login", null, Map.of("username", username, "password", password)));
        return new Session(
                body.get("accessToken").asText(),
                body.get("refreshToken").asText(),
                body.at("/user/id").asLong(),
                body.at("/user/branchId").isNull() ? null : body.at("/user/branchId").asLong());
    }

    protected Session admin() throws Exception {
        return login(ADMIN_USERNAME, ADMIN_PASSWORD);
    }

    protected long hqBranchId() {
        return jdbcTemplate.queryForObject("SELECT id FROM branches WHERE code = 'HQ'", Long.class);
    }

    // ------------------------------------------------------------------ fixtures

    protected static String unique(String prefix) {
        return prefix + "-" + System.nanoTime() % 1_000_000 + "-" + SEQUENCE.incrementAndGet();
    }

    protected long createBranch(Session admin) throws Exception {
        String code = "T" + SEQUENCE.incrementAndGet() + (System.nanoTime() % 100_000);
        JsonNode body = expect(200, postJson("/branches", admin.accessToken(), Map.of(
                "code", code,
                "name", "Branch " + code)));
        return body.get("id").asLong();
    }

    /** Creates a user with one role in the given branch and logs them in. */
    protected Session createUserAndLogin(Session admin, long branchId, String role) throws Exception {
        String username = unique(role.toLowerCase());
        expect(200, postJson("/admin/users", admin.accessToken(), Map.of(
                "branchId", branchId,
                "username", username,
                "fullName", "Test " + role,
                "password", DEFAULT_PASSWORD,
                "active", true,
                "roles", Set.of(role))));
        return login(username, DEFAULT_PASSWORD);
    }

    protected long createCategory(Session session) throws Exception {
        JsonNode body = expect(200, postJson("/inventory/categories", session.accessToken(),
                Map.of("name", unique("Category"))));
        return body.get("id").asLong();
    }

    protected long createSupplier(Session session) throws Exception {
        JsonNode body = expect(200, postJson("/inventory/suppliers", session.accessToken(),
                Map.of("name", unique("Supplier"))));
        return body.get("id").asLong();
    }

    /** Creates a product in the caller's own branch with the given stock and reorder level. */
    protected long createProduct(Session session, long categoryId, String sellingPrice, String costPrice,
            int initialQuantity, int reorderLevel) throws Exception {
        JsonNode body = expect(200, postJson("/inventory/products", session.accessToken(), Map.of(
                "name", unique("Product"),
                "sku", unique("SKU"),
                "categoryId", categoryId,
                "unit", "pcs",
                "sellingPrice", new BigDecimal(sellingPrice),
                "costPrice", new BigDecimal(costPrice),
                "initialQuantity", initialQuantity,
                "reorderLevel", reorderLevel)));
        return body.get("id").asLong();
    }

    protected int stockQuantity(long productId, long branchId) {
        List<Integer> rows = jdbcTemplate.queryForList(
                "SELECT quantity FROM product_stock WHERE product_id = ? AND branch_id = ?",
                Integer.class, productId, branchId);
        return rows.isEmpty() ? 0 : rows.get(0);
    }

    protected int reorderLevel(long productId, long branchId) {
        return jdbcTemplate.queryForObject(
                "SELECT reorder_level FROM product_stock WHERE product_id = ? AND branch_id = ?",
                Integer.class, productId, branchId);
    }

    protected static Map<String, Object> saleLine(long productId, int quantity, String unitPrice) {
        return Map.of("productId", productId, "quantity", quantity, "unitPrice", new BigDecimal(unitPrice));
    }

    protected static Map<String, Object> sale(long branchId, String subtotal, String total, List<?> items) {
        return Map.of(
                "branchId", branchId,
                "subtotal", new BigDecimal(subtotal),
                "total", new BigDecimal(total),
                "paymentMethod", "CASH",
                "items", items);
    }
}
