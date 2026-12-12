package com.salesync.inventory.service;

import com.salesync.auth.domain.AppUser;
import com.salesync.auth.domain.AuditEventType;
import com.salesync.auth.domain.Branch;
import com.salesync.auth.repository.AppUserRepository;
import com.salesync.auth.repository.BranchRepository;
import com.salesync.auth.security.AuthUser;
import com.salesync.auth.service.AuditService;
import com.salesync.common.dto.ProductImportCommitRequest;
import com.salesync.common.dto.ProductImportCommitResponse;
import com.salesync.common.dto.ProductImportPreviewResponse;
import com.salesync.common.dto.ProductImportRowPayload;
import com.salesync.common.dto.ProductImportRowResult;
import com.salesync.inventory.domain.Category;
import com.salesync.inventory.domain.MovementReferenceType;
import com.salesync.inventory.domain.MovementType;
import com.salesync.inventory.domain.Product;
import com.salesync.inventory.domain.ProductStock;
import com.salesync.inventory.repository.CategoryRepository;
import com.salesync.inventory.repository.ProductRepository;
import com.salesync.inventory.repository.ProductStockRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductImportService {

    private static final Logger log = LoggerFactory.getLogger(ProductImportService.class);

    private static final Set<String> REQUIRED_HEADERS = Set.of(
            "sku", "name", "category", "unit", "sellingprice", "costprice", "quantity");

    private final ProductRepository productRepository;
    private final ProductStockRepository productStockRepository;
    private final CategoryRepository categoryRepository;
    private final BranchRepository branchRepository;
    private final InventoryAccessService inventoryAccessService;
    private final StockMutationService stockMutationService;
    private final AppUserRepository appUserRepository;
    private final AuditService auditService;

    public ProductImportService(
            ProductRepository productRepository,
            ProductStockRepository productStockRepository,
            CategoryRepository categoryRepository,
            BranchRepository branchRepository,
            InventoryAccessService inventoryAccessService,
            StockMutationService stockMutationService,
            AppUserRepository appUserRepository,
            AuditService auditService) {
        this.productRepository = productRepository;
        this.productStockRepository = productStockRepository;
        this.categoryRepository = categoryRepository;
        this.branchRepository = branchRepository;
        this.inventoryAccessService = inventoryAccessService;
        this.stockMutationService = stockMutationService;
        this.appUserRepository = appUserRepository;
        this.auditService = auditService;
    }

    public ProductImportPreviewResponse previewImport(MultipartFile file, AuthUser currentUser) {
        List<String> fileErrors = validateFile(file);
        if (!fileErrors.isEmpty()) {
            return new ProductImportPreviewResponse(0, 0, 0, fileErrors, List.of());
        }

        ParsedWorkbook parsedWorkbook;
        try {
            parsedWorkbook = parseWorkbook(file);
        } catch (Exception exception) {
            log.warn("Failed to parse product import workbook: {}", exception.getMessage(), exception);
            return new ProductImportPreviewResponse(
                    0,
                    0,
                    0,
                    List.of("Unable to read the uploaded Excel file. Please upload a valid .xlsx workbook."),
                    List.of());
        }

        if (!parsedWorkbook.fileErrors().isEmpty()) {
            return new ProductImportPreviewResponse(0, 0, 0, parsedWorkbook.fileErrors(), List.of());
        }

        ValidationContext context = buildValidationContext();
        List<ProductImportRowResult> rows = validateParsedRows(parsedWorkbook.rows(), currentUser, context);
        int validRows = (int) rows.stream().filter(row -> "VALID".equals(row.status())).count();
        return new ProductImportPreviewResponse(
                rows.size(),
                validRows,
                rows.size() - validRows,
                List.of(),
                rows);
    }

    public byte[] generateTemplate() {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Product Import");

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);

            String[] headers = {
                    "sku", "name", "category", "unit", "sellingPrice", "costPrice",
                    "branchId", "branchName", "quantity", "barcode", "description", "imageUrl", "reorderLevel"
            };
            String[] sampleValues = {
                    "SKU-BEV-001", "Sample Cola 1L", "Beverages", "bottle", "320.00", "250.00",
                    "1", "Head Office", "120", "1234567890123", "Sample bulk import row", "https://example.com/product.png", "25"
            };

            Row headerRow = sheet.createRow(0);
            for (int index = 0; index < headers.length; index++) {
                Cell cell = headerRow.createCell(index);
                cell.setCellValue(headers[index]);
                cell.setCellStyle(headerStyle);
            }

            Row sampleRow = sheet.createRow(1);
            for (int index = 0; index < sampleValues.length; index++) {
                sampleRow.createCell(index).setCellValue(sampleValues[index]);
            }

            for (int index = 0; index < headers.length; index++) {
                sheet.autoSizeColumn(index);
            }

            workbook.write(outputStream);
            return outputStream.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to generate the product import template", exception);
        }
    }

    @Transactional
    public ProductImportCommitResponse commitImport(ProductImportCommitRequest request, AuthUser currentUser) {
        if (request.rows() == null || request.rows().isEmpty()) {
            throw new IllegalArgumentException("At least one import row is required");
        }

        ValidationContext context = buildValidationContext();
        List<ResolvedCommitRow> rows = validateCommitRows(request.rows(), currentUser, context);
        AppUser actor = appUserRepository.findById(currentUser.getId())
                .orElseThrow(() -> new EntityNotFoundException("Authenticated user not found"));

        Map<String, Product> productsBySku = new HashMap<>(context.productsBySku());
        Set<String> createdSkus = new HashSet<>();
        Set<String> updatedSkus = new HashSet<>();
        int branchStockUpdatedCount = 0;

        for (ResolvedCommitRow row : rows) {
            String skuKey = normalizeKey(row.payload().sku());
            Product product = productsBySku.get(skuKey);
            boolean existingBeforeRow = product != null;
            if (product == null) {
                product = new Product();
                product.setActive(true);
                createdSkus.add(skuKey);
            } else if (row.existingProduct()) {
                updatedSkus.add(skuKey);
            }

            applyProductFields(product, row.payload(), row.category());
            product = productRepository.save(product);
            productsBySku.put(skuKey, product);

            ProductStock existingStock = productStockRepository
                    .findByProductIdAndBranchId(product.getId(), row.branch().getId())
                    .orElse(null);
            int previousQuantity = existingStock != null ? existingStock.getQuantity() : 0;
            int previousReorderLevel = existingStock != null ? existingStock.getReorderLevel() : 0;
            int nextReorderLevel = row.payload().reorderLevel() != null
                    ? row.payload().reorderLevel()
                    : previousReorderLevel;

            ProductStock stock = stockMutationService.ensureStockWithReorderLevel(product, row.branch(), nextReorderLevel);
            int quantityDelta = row.payload().quantity();
            boolean stockChanged = existingStock == null
                    || quantityDelta != 0
                    || previousReorderLevel != stock.getReorderLevel();

            if (quantityDelta != 0) {
                stock = stockMutationService.upsertStock(
                        product,
                        row.branch(),
                        quantityDelta,
                        nextReorderLevel,
                        MovementType.ADJUSTMENT,
                        MovementReferenceType.MANUAL_ADJUSTMENT,
                        null,
                        null,
                        "Bulk product import stock increment",
                        actor);
                stockChanged = true;
            }

            if (stockChanged) {
                branchStockUpdatedCount++;
            }

            auditService.log(
                    existingBeforeRow ? AuditEventType.PRODUCT_UPDATED : AuditEventType.PRODUCT_CREATED,
                    currentUser,
                    row.branch().getId(),
                    "PRODUCT",
                    product.getId(),
                    product.getName(),
                    AuditService.details(
                            "sku", product.getSku(),
                            "branchId", row.branch().getId(),
                            "branchName", row.branch().getName(),
                            "importRow", row.payload().rowNumber()));

            if (stockChanged) {
                auditService.log(
                        AuditEventType.STOCK_ADJUSTED,
                        currentUser,
                        row.branch().getId(),
                        "PRODUCT",
                        product.getId(),
                        product.getName(),
                        AuditService.details(
                                "sku", product.getSku(),
                                "branchId", row.branch().getId(),
                                "branchName", row.branch().getName(),
                                "previousQuantity", previousQuantity,
                                "newQuantity", stock.getQuantity(),
                                "reorderLevel", stock.getReorderLevel(),
                                "reason", "Bulk product import"));
            }
        }

        return new ProductImportCommitResponse(
                rows.size(),
                createdSkus.size(),
                updatedSkus.size(),
                branchStockUpdatedCount,
                0);
    }

    private ParsedWorkbook parseWorkbook(MultipartFile file) throws IOException {
        try (InputStream inputStream = file.getInputStream();
                Workbook workbook = WorkbookFactory.create(inputStream)) {
            if (workbook.getNumberOfSheets() == 0) {
                return new ParsedWorkbook(List.of(), List.of("The Excel file does not contain any worksheets."));
            }

            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getPhysicalNumberOfRows() > 0 ? sheet.getRow(sheet.getFirstRowNum()) : null;
            if (headerRow == null || isRowBlank(headerRow)) {
                return new ParsedWorkbook(List.of(), List.of("The worksheet must start with a header row."));
            }

            Map<String, Integer> headerIndexes = extractHeaders(headerRow);
            List<String> headerErrors = validateHeaders(headerIndexes.keySet());
            if (!headerErrors.isEmpty()) {
                return new ParsedWorkbook(List.of(), headerErrors);
            }

            DataFormatter formatter = new DataFormatter();
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            List<ParsedRow> rows = new ArrayList<>();
            int firstDataRowIndex = sheet.getFirstRowNum() + 1;
            for (int rowIndex = firstDataRowIndex; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null || isRowBlank(row)) {
                    continue;
                }

                Map<String, String> values = new LinkedHashMap<>();
                for (Map.Entry<String, Integer> header : headerIndexes.entrySet()) {
                    Cell cell = row.getCell(header.getValue());
                    String value = cell != null ? readCellValue(cell, formatter, evaluator) : "";
                    values.put(header.getKey(), value);
                }
                rows.add(new ParsedRow(rowIndex + 1, values));
            }

            if (rows.isEmpty()) {
                return new ParsedWorkbook(List.of(), List.of("The worksheet does not contain any product rows."));
            }

            return new ParsedWorkbook(rows, List.of());
        }
    }

    /**
     * Numeric cells are read by their raw value. The displayed text depends on the cell's
     * number format: "#,##0.00" gives "1,200.00" (not parseable) and the General format turns a
     * 13-digit barcode into "4.79123E+12", which would corrupt it.
     */
    private String readCellValue(Cell cell, DataFormatter formatter, FormulaEvaluator evaluator) {
        CellType type = cell.getCellType() == CellType.FORMULA
                ? evaluator.evaluateFormulaCell(cell)
                : cell.getCellType();
        if (type == CellType.NUMERIC && !DateUtil.isCellDateFormatted(cell)) {
            return BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
        }
        return formatter.formatCellValue(cell, evaluator).trim();
    }

    private List<ProductImportRowResult> validateParsedRows(
            List<ParsedRow> parsedRows,
            AuthUser currentUser,
            ValidationContext context) {
        List<ProductImportRowResult> results = new ArrayList<>();
        Map<String, Integer> seenSkuBranchRows = new HashMap<>();
        Map<String, String> seenSharedDefinitions = new HashMap<>();
        Map<String, String> seenBarcodeOwners = new HashMap<>();

        for (ParsedRow parsedRow : parsedRows) {
            List<String> errors = new ArrayList<>();
            ProductImportRowPayload payload = normalizeParsedRow(
                    parsedRow,
                    currentUser,
                    context,
                    seenSkuBranchRows,
                    seenSharedDefinitions,
                    seenBarcodeOwners,
                    errors);
            String operation = payload.sku() != null && context.productsBySku().containsKey(normalizeKey(payload.sku()))
                    ? "UPDATE"
                    : "CREATE";
            results.add(new ProductImportRowResult(
                    parsedRow.rowNumber(),
                    errors.isEmpty() ? "VALID" : "INVALID",
                    operation,
                    List.copyOf(errors),
                    payload));
        }
        return results;
    }

    private List<ResolvedCommitRow> validateCommitRows(
            List<ProductImportRowPayload> rows,
            AuthUser currentUser,
            ValidationContext context) {
        List<ResolvedCommitRow> resolvedRows = new ArrayList<>();
        List<String> allErrors = new ArrayList<>();
        Map<String, Integer> seenSkuBranchRows = new HashMap<>();
        Map<String, String> seenSharedDefinitions = new HashMap<>();
        Map<String, String> seenBarcodeOwners = new HashMap<>();

        for (ProductImportRowPayload payload : rows) {
            List<String> errors = new ArrayList<>();
            if (payload == null) {
                allErrors.add("Import request contains an empty row payload.");
                continue;
            }

            String sku = trimToNull(payload.sku());
            String name = trimToNull(payload.name());
            String unit = trimToNull(payload.unit());
            String barcode = trimToNull(payload.barcode());
            String description = trimToNull(payload.description());
            String imageUrl = trimToNull(payload.imageUrl());

            if (!StringUtils.hasText(sku)) {
                errors.add("SKU is required.");
            }
            if (!StringUtils.hasText(name)) {
                errors.add("Product name is required.");
            }
            if (!StringUtils.hasText(unit)) {
                errors.add("Unit is required.");
            }
            if (payload.categoryId() == null) {
                errors.add("Category is required.");
            }
            if (payload.branchId() == null) {
                errors.add("Branch is required.");
            }
            if (payload.sellingPrice() == null || payload.sellingPrice().compareTo(BigDecimal.ZERO) < 0) {
                errors.add("Selling price must be zero or greater.");
            }
            if (payload.costPrice() == null || payload.costPrice().compareTo(BigDecimal.ZERO) < 0) {
                errors.add("Cost price must be zero or greater.");
            }
            if (payload.quantity() == null || payload.quantity() < 0) {
                errors.add("Quantity must be zero or greater.");
            }
            if (payload.reorderLevel() != null && payload.reorderLevel() < 0) {
                errors.add("Reorder level must be zero or greater.");
            }

            Category category = null;
            if (payload.categoryId() != null) {
                category = context.categoriesById().get(payload.categoryId());
                if (category == null) {
                    errors.add("Category not found.");
                }
            }

            Branch branch = null;
            if (payload.branchId() != null) {
                try {
                    Long resolvedBranchId = inventoryAccessService.resolveBranchId(payload.branchId(), currentUser);
                    branch = context.branchesById().get(resolvedBranchId);
                    if (branch == null) {
                        errors.add("Branch not found.");
                    }
                } catch (EntityNotFoundException | AccessDeniedException exception) {
                    errors.add(exception.getMessage());
                }
            }

            Product existingProduct = StringUtils.hasText(sku)
                    ? context.productsBySku().get(normalizeKey(sku))
                    : null;

            validateSharedState(
                    payload.rowNumber(),
                    sku,
                    name,
                    unit,
                    barcode,
                    description,
                    imageUrl,
                    payload.sellingPrice(),
                    payload.costPrice(),
                    category != null ? category.getId() : null,
                    branch != null ? branch.getId() : null,
                    seenSharedDefinitions,
                    seenSkuBranchRows,
                    errors);
            validateBarcodeOwnership(sku, barcode, existingProduct, context, seenBarcodeOwners, errors);

            if (!errors.isEmpty()) {
                allErrors.add(formatRowErrors(payload.rowNumber(), errors));
                continue;
            }

            ProductImportRowPayload normalizedPayload = new ProductImportRowPayload(
                    payload.rowNumber(),
                    sku,
                    name,
                    barcode,
                    category.getId(),
                    category.getName(),
                    unit,
                    payload.sellingPrice(),
                    payload.costPrice(),
                    description,
                    imageUrl,
                    branch.getId(),
                    branch.getName(),
                    payload.quantity(),
                    payload.reorderLevel());
            resolvedRows.add(new ResolvedCommitRow(normalizedPayload, category, branch, existingProduct != null));
        }

        if (!allErrors.isEmpty()) {
            throw new IllegalArgumentException(String.join(" ", allErrors));
        }

        return resolvedRows;
    }

    private ProductImportRowPayload normalizeParsedRow(
            ParsedRow parsedRow,
            AuthUser currentUser,
            ValidationContext context,
            Map<String, Integer> seenSkuBranchRows,
            Map<String, String> seenSharedDefinitions,
            Map<String, String> seenBarcodeOwners,
            List<String> errors) {
        String sku = trimToNull(parsedRow.values().get("sku"));
        String name = trimToNull(parsedRow.values().get("name"));
        String barcode = trimToNull(parsedRow.values().get("barcode"));
        String categoryValue = trimToNull(parsedRow.values().get("category"));
        String unit = trimToNull(parsedRow.values().get("unit"));
        BigDecimal sellingPrice = parseDecimal(parsedRow.values().get("sellingprice"), "Selling price", errors);
        BigDecimal costPrice = parseDecimal(parsedRow.values().get("costprice"), "Cost price", errors);
        String description = trimToNull(parsedRow.values().get("description"));
        String imageUrl = trimToNull(parsedRow.values().get("imageurl"));
        Integer quantity = parseInteger(parsedRow.values().get("quantity"), "Quantity", errors);
        Integer reorderLevel = parseOptionalInteger(parsedRow.values().get("reorderlevel"), "Reorder level", errors);

        if (!StringUtils.hasText(sku)) {
            errors.add("SKU is required.");
        }
        if (!StringUtils.hasText(name)) {
            errors.add("Product name is required.");
        }
        if (!StringUtils.hasText(unit)) {
            errors.add("Unit is required.");
        }
        if (!StringUtils.hasText(categoryValue)) {
            errors.add("Category is required.");
        }

        Category category = resolveCategory(categoryValue, context);
        if (StringUtils.hasText(categoryValue) && category == null) {
            errors.add("Category not found for value '" + categoryValue.trim() + "'.");
        }

        Branch branch = resolveBranch(parsedRow.values().get("branchid"), parsedRow.values().get("branchname"), currentUser, context, errors);
        Product existingProduct = StringUtils.hasText(sku)
                ? context.productsBySku().get(normalizeKey(sku))
                : null;

        validateSharedState(
                parsedRow.rowNumber(),
                sku,
                name,
                unit,
                barcode,
                description,
                imageUrl,
                sellingPrice,
                costPrice,
                category != null ? category.getId() : null,
                branch != null ? branch.getId() : null,
                seenSharedDefinitions,
                seenSkuBranchRows,
                errors);
        validateBarcodeOwnership(sku, barcode, existingProduct, context, seenBarcodeOwners, errors);

        return new ProductImportRowPayload(
                parsedRow.rowNumber(),
                sku,
                name,
                barcode,
                category != null ? category.getId() : null,
                category != null ? category.getName() : null,
                unit,
                sellingPrice,
                costPrice,
                description,
                imageUrl,
                branch != null ? branch.getId() : null,
                branch != null ? branch.getName() : null,
                quantity,
                reorderLevel);
    }

    private void validateSharedState(
            Integer rowNumber,
            String sku,
            String name,
            String unit,
            String barcode,
            String description,
            String imageUrl,
            BigDecimal sellingPrice,
            BigDecimal costPrice,
            Long categoryId,
            Long branchId,
            Map<String, String> seenSharedDefinitions,
            Map<String, Integer> seenSkuBranchRows,
            List<String> errors) {
        if (StringUtils.hasText(sku)) {
            String normalizedSku = normalizeKey(sku);
            String signature = buildSharedDefinitionSignature(
                    name,
                    unit,
                    barcode,
                    description,
                    imageUrl,
                    sellingPrice,
                    costPrice,
                    categoryId);
            String previousSignature = seenSharedDefinitions.putIfAbsent(normalizedSku, signature);
            if (previousSignature != null && !previousSignature.equals(signature)) {
                errors.add("Rows for the same SKU must use the same shared product details.");
            }

            if (branchId != null) {
                String rowKey = normalizedSku + "|" + branchId;
                Integer previousRow = seenSkuBranchRows.putIfAbsent(rowKey, rowNumber);
                if (previousRow != null) {
                    errors.add("Duplicate SKU and branch combination already appears on row " + previousRow + ".");
                }
            }
        }
    }

    private void validateBarcodeOwnership(
            String sku,
            String barcode,
            Product existingProduct,
            ValidationContext context,
            Map<String, String> seenBarcodeOwners,
            List<String> errors) {
        if (!StringUtils.hasText(barcode)) {
            return;
        }

        String barcodeKey = normalizeKey(barcode);
        Product productWithBarcode = context.productsByBarcode().get(barcodeKey);
        if (productWithBarcode != null && (existingProduct == null || !productWithBarcode.getId().equals(existingProduct.getId()))) {
            errors.add("Barcode already belongs to another product.");
        }

        String normalizedSku = normalizeKey(sku);
        String barcodeOwner = seenBarcodeOwners.putIfAbsent(barcodeKey, normalizedSku);
        if (barcodeOwner != null && !barcodeOwner.equals(normalizedSku)) {
            errors.add("Barcode is reused by another SKU in this file.");
        }
    }

    private Branch resolveBranch(
            String branchIdValue,
            String branchNameValue,
            AuthUser currentUser,
            ValidationContext context,
            List<String> errors) {
        Long requestedBranchId = null;
        if (StringUtils.hasText(branchIdValue)) {
            try {
                requestedBranchId = Long.parseLong(branchIdValue.trim());
            } catch (NumberFormatException exception) {
                errors.add("Branch ID must be a whole number.");
                return null;
            }
        } else if (StringUtils.hasText(branchNameValue)) {
            Branch branch = context.branchesByName().get(normalizeKey(branchNameValue));
            if (branch == null) {
                errors.add("Branch not found for name '" + branchNameValue.trim() + "'.");
                return null;
            }
            requestedBranchId = branch.getId();
        } else {
            errors.add("Either branchId or branchName is required.");
            return null;
        }

        try {
            Long resolvedBranchId = inventoryAccessService.resolveBranchId(requestedBranchId, currentUser);
            Branch branch = context.branchesById().get(resolvedBranchId);
            if (branch == null) {
                errors.add("Branch not found.");
            }
            return branch;
        } catch (EntityNotFoundException | AccessDeniedException exception) {
            errors.add(exception.getMessage());
            return null;
        }
    }

    private Category resolveCategory(String categoryValue, ValidationContext context) {
        if (!StringUtils.hasText(categoryValue)) {
            return null;
        }

        String normalizedCategory = categoryValue.trim();
        if (normalizedCategory.length() <= 18 && normalizedCategory.chars().allMatch(Character::isDigit)) {
            Category categoryById = context.categoriesById().get(Long.parseLong(normalizedCategory));
            if (categoryById != null) {
                return categoryById;
            }
        }
        return context.categoriesByName().get(normalizeKey(normalizedCategory));
    }

    private ValidationContext buildValidationContext() {
        List<Category> categories = categoryRepository.findAll();
        List<Branch> branches = branchRepository.findAll();
        List<Product> products = productRepository.findAll();

        Map<Long, Category> categoriesById = new HashMap<>();
        Map<String, Category> categoriesByName = new HashMap<>();
        for (Category category : categories) {
            categoriesById.put(category.getId(), category);
            categoriesByName.put(normalizeKey(category.getName()), category);
        }

        Map<Long, Branch> branchesById = new HashMap<>();
        Map<String, Branch> branchesByName = new HashMap<>();
        for (Branch branch : branches) {
            branchesById.put(branch.getId(), branch);
            branchesByName.put(normalizeKey(branch.getName()), branch);
        }

        Map<String, Product> productsBySku = new HashMap<>();
        Map<String, Product> productsByBarcode = new HashMap<>();
        for (Product product : products) {
            productsBySku.put(normalizeKey(product.getSku()), product);
            if (StringUtils.hasText(product.getBarcode())) {
                productsByBarcode.put(normalizeKey(product.getBarcode()), product);
            }
        }

        return new ValidationContext(categoriesById, categoriesByName, branchesById, branchesByName, productsBySku, productsByBarcode);
    }

    private Map<String, Integer> extractHeaders(Row headerRow) {
        Map<String, Integer> headers = new LinkedHashMap<>();
        for (Cell cell : headerRow) {
            String header = normalizeHeader(cell.toString());
            if (StringUtils.hasText(header) && !headers.containsKey(header)) {
                headers.put(header, cell.getColumnIndex());
            }
        }
        return headers;
    }

    private List<String> validateHeaders(Collection<String> headers) {
        List<String> errors = new ArrayList<>();
        for (String requiredHeader : REQUIRED_HEADERS) {
            if (!headers.contains(requiredHeader)) {
                errors.add("Missing required column '" + requiredHeader + "'.");
            }
        }
        if (!headers.contains("branchid") && !headers.contains("branchname")) {
            errors.add("The worksheet must include either 'branchId' or 'branchName'.");
        }
        return errors;
    }

    private List<String> validateFile(MultipartFile file) {
        List<String> errors = new ArrayList<>();
        if (file == null || file.isEmpty()) {
            errors.add("Please upload a non-empty .xlsx file.");
            return errors;
        }

        String filename = file.getOriginalFilename();
        if (!StringUtils.hasText(filename) || !filename.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            errors.add("Only .xlsx files are supported.");
        }
        return errors;
    }

    private boolean isRowBlank(Row row) {
        for (int cellIndex = row.getFirstCellNum(); cellIndex < row.getLastCellNum(); cellIndex++) {
            Cell cell = row.getCell(cellIndex);
            if (cell != null && StringUtils.hasText(cell.toString())) {
                return false;
            }
        }
        return true;
    }

    private void applyProductFields(Product product, ProductImportRowPayload payload, Category category) {
        product.setName(payload.name().trim());
        product.setSku(payload.sku().trim());
        product.setBarcode(trimToNull(payload.barcode()));
        product.setCategory(category);
        product.setUnit(payload.unit().trim());
        product.setSellingPrice(payload.sellingPrice());
        product.setCostPrice(payload.costPrice());
        product.setDescription(trimToNull(payload.description()));
        product.setImageUrl(trimToNull(payload.imageUrl()));
        product.setActive(true);
    }

    private BigDecimal parseDecimal(String value, String label, List<String> errors) {
        if (!StringUtils.hasText(value)) {
            errors.add(label + " is required.");
            return null;
        }
        try {
            BigDecimal parsedValue = new BigDecimal(value.trim());
            if (parsedValue.compareTo(BigDecimal.ZERO) < 0) {
                errors.add(label + " must be zero or greater.");
            }
            return parsedValue;
        } catch (NumberFormatException exception) {
            errors.add(label + " must be numeric.");
            return null;
        }
    }

    private Integer parseInteger(String value, String label, List<String> errors) {
        if (!StringUtils.hasText(value)) {
            errors.add(label + " is required.");
            return null;
        }
        return parseOptionalInteger(value, label, errors);
    }

    private Integer parseOptionalInteger(String value, String label, List<String> errors) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            BigDecimal decimalValue = new BigDecimal(value.trim());
            if (decimalValue.scale() > 0 && decimalValue.stripTrailingZeros().scale() > 0) {
                throw new NumberFormatException("Fractional value");
            }
            int parsedValue = decimalValue.intValueExact();
            if (parsedValue < 0) {
                errors.add(label + " must be zero or greater.");
            }
            return parsedValue;
        } catch (ArithmeticException | NumberFormatException exception) {
            errors.add(label + " must be a whole number.");
            return null;
        }
    }

    private String buildSharedDefinitionSignature(
            String name,
            String unit,
            String barcode,
            String description,
            String imageUrl,
            BigDecimal sellingPrice,
            BigDecimal costPrice,
            Long categoryId) {
        return String.join("|",
                normalizeKey(name),
                normalizeKey(unit),
                normalizeKey(barcode),
                normalizeKey(description),
                normalizeKey(imageUrl),
                sellingPrice != null ? sellingPrice.stripTrailingZeros().toPlainString() : "",
                costPrice != null ? costPrice.stripTrailingZeros().toPlainString() : "",
                categoryId != null ? categoryId.toString() : "");
    }

    private String formatRowErrors(Integer rowNumber, List<String> errors) {
        return "Row " + rowNumber + ": " + String.join(" ", errors);
    }

    private String normalizeHeader(String header) {
        return header == null ? "" : header.trim().replace(" ", "").toLowerCase(Locale.ROOT);
    }

    private String normalizeKey(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private record ParsedWorkbook(List<ParsedRow> rows, List<String> fileErrors) {
    }

    private record ParsedRow(Integer rowNumber, Map<String, String> values) {
    }

    private record ValidationContext(
            Map<Long, Category> categoriesById,
            Map<String, Category> categoriesByName,
            Map<Long, Branch> branchesById,
            Map<String, Branch> branchesByName,
            Map<String, Product> productsBySku,
            Map<String, Product> productsByBarcode) {
    }

    private record ResolvedCommitRow(
            ProductImportRowPayload payload,
            Category category,
            Branch branch,
            boolean existingProduct) {
    }
}
