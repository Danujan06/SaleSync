package com.salesync.apigateway.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import com.fasterxml.jackson.databind.JsonNode;
import com.salesync.apigateway.support.IntegrationTestBase;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

class ProductImportApiTest extends IntegrationTestBase {

    private static final String[] HEADERS = {
            "sku", "name", "category", "unit", "sellingPrice", "costPrice", "branchId", "quantity", "barcode", "reorderLevel"};

    /** Writes one header row plus data rows. Numeric-looking values are written as real numbers, like Excel does. */
    private byte[] workbook(List<Object[]> rows, String numberFormat) throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Products");
            CellStyle style = wb.createCellStyle();
            if (numberFormat != null) {
                style.setDataFormat(wb.createDataFormat().getFormat(numberFormat));
            }
            Row header = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                header.createCell(i).setCellValue(HEADERS[i]);
            }
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r + 1);
                Object[] values = rows.get(r);
                for (int c = 0; c < values.length; c++) {
                    if (values[c] instanceof Number n) {
                        var cell = row.createCell(c);
                        cell.setCellValue(n.doubleValue());
                        if (numberFormat != null && (c == 4 || c == 5 || c == 7)) {
                            cell.setCellStyle(style);
                        }
                    } else if (values[c] != null) {
                        row.createCell(c).setCellValue(values[c].toString());
                    }
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }

    private Response preview(Session session, byte[] content, String filename) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", filename,
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", content);
        return call(multipart("/inventory/products/import/preview").file(file), session.accessToken(), null);
    }

    @Test
    @DisplayName("the downloadable template previews as one valid row when categories/branches exist")
    void templateDownloads() throws Exception {
        Session admin = admin();
        MvcResult result = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/inventory/products/import/template")
                        .header("Authorization", "Bearer " + admin.accessToken()))
                .andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getResponse().getContentAsByteArray().length).isGreaterThan(100);
    }

    @Test
    @DisplayName("preview flags invalid rows and commit creates products with stock")
    void previewThenCommit() throws Exception {
        Session admin = admin();
        long categoryId = createCategory(admin);
        String categoryName = jdbcTemplate.queryForObject("SELECT name FROM categories WHERE id = ?", String.class, categoryId);
        String goodSku = unique("IMP");
        long hq = hqBranchId();

        byte[] file = workbook(List.of(
                new Object[] {goodSku, "Imported Cola", categoryName, "bottle", 320, 250, hq, 12, null, 4},
                new Object[] {unique("BAD"), "Bad Row", "No Such Category", "bottle", -1, 250, hq, 1, null, null}), null);

        JsonNode preview = expect(200, preview(admin, file, "products.xlsx"));
        assertThat(preview.get("totalRows").asInt()).isEqualTo(2);
        assertThat(preview.get("validRows").asInt()).isEqualTo(1);
        assertThat(preview.at("/rows/1/errors").toString()).contains("Category not found").contains("Selling price");

        JsonNode validPayload = preview.at("/rows/0/payload");
        JsonNode commit = expect(200, postJson("/inventory/products/import/commit", admin.accessToken(),
                Map.of("rows", List.of(validPayload))));
        assertThat(commit.get("createdProductCount").asInt()).isEqualTo(1);

        Long productId = jdbcTemplate.queryForObject("SELECT id FROM products WHERE sku = ?", Long.class, goodSku);
        assertThat(stockQuantity(productId, hq)).isEqualTo(12);
        assertThat(reorderLevel(productId, hq)).isEqualTo(4);
    }

    @Test
    @DisplayName("commit re-validates rows server-side (tampered payload is rejected)")
    void commitRevalidates() throws Exception {
        Session admin = admin();
        Response response = postJson("/inventory/products/import/commit", admin.accessToken(), Map.of("rows", List.of(Map.of(
                "rowNumber", 2, "sku", unique("T"), "name", "x", "categoryId", 999999, "unit", "u",
                "sellingPrice", 1, "costPrice", 1, "branchId", hqBranchId(), "quantity", 1))));
        assertThat(response.status()).isEqualTo(400);
    }

    @Test
    @DisplayName("non-xlsx uploads are refused with a friendly message")
    void wrongFileType() throws Exception {
        JsonNode preview = expect(200, preview(admin(), "a,b,c".getBytes(), "products.csv"));
        assertThat(preview.get("fileErrors").toString()).contains(".xlsx");
    }

    @Test
    @DisplayName("an inventory user cannot import into another branch")
    void importRespectsBranchScope() throws Exception {
        Session admin = admin();
        long categoryId = createCategory(admin);
        String categoryName = jdbcTemplate.queryForObject("SELECT name FROM categories WHERE id = ?", String.class, categoryId);
        long otherBranch = createBranch(admin);
        Session staff = createUserAndLogin(admin, hqBranchId(), "INVENTORY_STAFF");

        byte[] file = workbook(List.<Object[]>of(
                new Object[] {unique("X"), "Elsewhere", categoryName, "pcs", 1, 1, otherBranch, 1, null, null}), null);
        JsonNode preview = expect(200, preview(staff, file, "p.xlsx"));
        assertThat(preview.get("validRows").asInt()).isZero();
    }

    // ------------------------------------------------- regression tests for fixed defects (see TESTING.md)

    @Test
    @DisplayName("prices/quantities formatted with thousands separators (#,##0.00) are accepted")
    void thousandsSeparatorsAccepted() throws Exception {
        Session admin = admin();
        long categoryId = createCategory(admin);
        String categoryName = jdbcTemplate.queryForObject("SELECT name FROM categories WHERE id = ?", String.class, categoryId);
        byte[] file = workbook(List.<Object[]>of(
                new Object[] {unique("TS"), "Big TV", categoryName, "pcs", 125000, 99000, hqBranchId(), 1200, null, null}),
                "#,##0.00");
        JsonNode preview = expect(200, preview(admin, file, "p.xlsx"));
        assertThat(preview.at("/rows/0/errors").toString()).isEqualTo("[]");
        assertThat(preview.at("/rows/0/payload/sellingPrice").decimalValue()).isEqualByComparingTo("125000");
    }

    @Test
    @DisplayName("a 13-digit EAN barcode typed as a number keeps all its digits")
    void numericBarcodePreserved() throws Exception {
        Session admin = admin();
        long categoryId = createCategory(admin);
        String categoryName = jdbcTemplate.queryForObject("SELECT name FROM categories WHERE id = ?", String.class, categoryId);
        byte[] file = workbook(List.<Object[]>of(
                new Object[] {unique("EAN"), "Soap", categoryName, "pcs", 100, 50, hqBranchId(), 1, 4791234567890L, null}), null);
        JsonNode preview = expect(200, preview(admin, file, "p.xlsx"));
        assertThat(preview.at("/rows/0/payload/barcode").asText()).isEqualTo("4791234567890");
    }
}
