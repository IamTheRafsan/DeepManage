package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Dto.ProductBulkImportResultDto;
import com.digitalrangersbd.DeepManage.Entity.Brand;
import com.digitalrangersbd.DeepManage.Entity.Category;
import com.digitalrangersbd.DeepManage.Entity.Outlet;
import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Entity.ProductStock;
import com.digitalrangersbd.DeepManage.Entity.Tenant;
import com.digitalrangersbd.DeepManage.Entity.Warehouse;
import com.digitalrangersbd.DeepManage.Enum.ProductStatus;
import com.digitalrangersbd.DeepManage.Enum.UnitOfMeasure;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.BrandRepository;
import com.digitalrangersbd.DeepManage.Repository.CategoryRepository;
import com.digitalrangersbd.DeepManage.Repository.OutletRepository;
import com.digitalrangersbd.DeepManage.Repository.ProductRepository;
import com.digitalrangersbd.DeepManage.Repository.ProductStockRepository;
import com.digitalrangersbd.DeepManage.Repository.TenantRepository;
import com.digitalrangersbd.DeepManage.Repository.WarehouseRepository;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

@Service
public class ProductBulkImportService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final OutletRepository outletRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductStockRepository productStockRepository;
    private final TenantRepository tenantRepository;

    public ProductBulkImportService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository,
            OutletRepository outletRepository,
            WarehouseRepository warehouseRepository,
            ProductStockRepository productStockRepository,
            TenantRepository tenantRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.outletRepository = outletRepository;
        this.warehouseRepository = warehouseRepository;
        this.productStockRepository = productStockRepository;
        this.tenantRepository = tenantRepository;
    }

    private static final String[] HEADERS = {
            "পণ্যের নাম (Product Name) *",
            "পণ্যের কোড (Product Code) *",
            "বারকোড (Barcode)",
            "ক্যাটাগরি (Category) *",
            "ব্র্যান্ড (Brand)",
            "ক্রয় মূল্য (Cost Price)",
            "বিক্রয় মূল্য (Selling Price) *",
            "প্রাথমিক স্টক (Opening Stock)",
            "ন্যূনতম স্টক সতর্কতা (Min Stock Alert)",
            "পরিমাপের একক (Unit)"
    };

    private static final Object[][] SAMPLE_GROCERY_ITEMS = {
            {"তীর সয়াবিন তেল ১ লিটার", "SOIL-1L", "8941100101", "ভোজ্য তেল", "তীর", 175.00, 190.00, 50, 10, "LITER"},
            {"ফ্রেশ সয়াবিন তেল ৫ লিটার", "SOIL-5L", "8941100102", "ভোজ্য তেল", "ফ্রেশ", 840.00, 890.00, 20, 5, "LITER"},
            {"মিনিকেট চাল ২৫ কেজি", "RICE-MIN-25", "8941100103", "চাল ও ডাল", "মোজাম্মেল", 1650.00, 1750.00, 30, 5, "KG"},
            {"নাজিরশাইল চাল ২৫ কেজি", "RICE-NAZ-25", "8941100104", "চাল ও ডাল", "রশিদ", 1850.00, 1980.00, 25, 5, "KG"},
            {"দেশি মসুর ডাল ১ কেজি", "DAL-DESHI-1KG", "8941100105", "চাল ও ডাল", "দেশি", 130.00, 145.00, 100, 15, "KG"},
            {"তীর চিনি ১ কেজি", "SUGAR-1KG", "8941100106", "নিত্যপ্রয়োজনীয়", "তীর", 125.00, 135.00, 80, 20, "KG"},
            {"রাধুনী গুঁড়া হলুদ ২০০ গ্রাম", "SPICE-TUR-200", "8941100107", "মসলা", "রাধুনী", 75.00, 85.00, 40, 10, "PACK"},
            {"রাধুনী মরিচ গুঁড়া ২০০ গ্রাম", "SPICE-CHILI-200", "8941100108", "মসলা", "রাধুনী", 95.00, 110.00, 40, 10, "PACK"},
            {"ম্যাগি ২ মিনিট নুডলস ৮ প্যাক", "NOODLE-MAG-8", "8941100109", "স্ন্যাকস ও বেকারি", "ম্যাগি", 145.00, 160.00, 60, 12, "PACK"},
            {"লাক্স বিউটি সাবান ১০০ গ্রাম", "SOAP-LUX-100", "8941100110", "টয়লেট্রিজ", "লাক্স", 48.00, 55.00, 120, 20, "PIECE"}
    };

    /**
     * Generates a beautifully formatted Excel (.xlsx) file with Bangla headings and sample products.
     */
    public byte[] generateSampleExcel() {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("পণ্য তালিকা (Product List)");
            sheet.setDisplayGridlines(true);

            // Header Style
            XSSFCellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 15, (byte) 118, (byte) 110}, null)); // Teal #0F766E
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            XSSFFont headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerFont.setFontHeightInPoints((short) 11);
            headerStyle.setFont(headerFont);
            headerStyle.setBorderBottom(BorderStyle.MEDIUM);
            headerStyle.setBottomBorderColor(IndexedColors.GREY_50_PERCENT.getIndex());

            // Data Row Styles
            CellStyle regularStyle = workbook.createCellStyle();
            regularStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            regularStyle.setBorderBottom(BorderStyle.THIN);
            regularStyle.setBottomBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());

            CellStyle numberStyle = workbook.createCellStyle();
            numberStyle.cloneStyleFrom(regularStyle);
            numberStyle.setAlignment(HorizontalAlignment.RIGHT);

            // Create Header Row
            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(28);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            // Populate Sample Data
            for (int r = 0; r < SAMPLE_GROCERY_ITEMS.length; r++) {
                Row row = sheet.createRow(r + 1);
                row.setHeightInPoints(20);
                Object[] item = SAMPLE_GROCERY_ITEMS[r];

                for (int c = 0; c < item.length; c++) {
                    Cell cell = row.createCell(c);
                    Object val = item[c];
                    if (val instanceof Number) {
                        cell.setCellValue(((Number) val).doubleValue());
                        cell.setCellStyle(numberStyle);
                    } else {
                        cell.setCellValue(val != null ? val.toString() : "");
                        cell.setCellStyle(regularStyle);
                    }
                }
            }

            // Auto-size columns with padding
            for (int i = 0; i < HEADERS.length; i++) {
                sheet.autoSizeColumn(i);
                sheet.setColumnWidth(i, Math.max(sheet.getColumnWidth(i) + 1200, 4000));
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate sample Excel template: " + e.getMessage(), e);
        }
    }

    /**
     * Generates a sample CSV template with UTF-8 BOM so Bangla displays correctly in Excel.
     */
    public byte[] generateSampleCsv() {
        StringBuilder sb = new StringBuilder();
        // UTF-8 BOM for Excel compatibility
        sb.append('\uFEFF');

        // Headers
        for (int i = 0; i < HEADERS.length; i++) {
            sb.append("\"").append(HEADERS[i]).append("\"");
            if (i < HEADERS.length - 1) sb.append(",");
        }
        sb.append("\n");

        // Sample Data
        for (Object[] item : SAMPLE_GROCERY_ITEMS) {
            for (int i = 0; i < item.length; i++) {
                sb.append("\"").append(item[i] != null ? item[i].toString() : "").append("\"");
                if (i < item.length - 1) sb.append(",");
            }
            sb.append("\n");
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Imports products into the target tenant's database from an uploaded Excel or CSV file.
     */
    @Transactional
    public ProductBulkImportResultDto importProducts(String tenantId, MultipartFile file) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant not found with ID: " + tenantId));

        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
        if (!originalFilename.endsWith(".xlsx") && !originalFilename.endsWith(".xls") && !originalFilename.endsWith(".csv")) {
            throw new IllegalArgumentException("Unsupported file type. Please upload an Excel (.xlsx, .xls) or CSV file.");
        }

        // Run entire import operation scoped to the target tenant
        return TenantContext.runAs(tenantId, () -> {
            String priorUser = UserContext.getUserId();
            try {
                UserContext.setUserId("ADMIN_BULK_IMPORT");
                if (originalFilename.endsWith(".csv")) {
                    return parseAndImportCsv(tenant, file.getInputStream());
                } else {
                    return parseAndImportExcel(tenant, file.getInputStream());
                }
            } catch (Exception e) {
                throw new RuntimeException("Failed to import products: " + e.getMessage(), e);
            } finally {
                if (priorUser != null) {
                    UserContext.setUserId(priorUser);
                } else {
                    UserContext.clear();
                }
            }
        });
    }

    private ProductBulkImportResultDto parseAndImportExcel(Tenant tenant, InputStream in) throws Exception {
        ProductBulkImportResultDto result = new ProductBulkImportResultDto();
        result.setTenantId(tenant.getTenantId());
        result.setTenantName(tenant.getName());

        try (Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet.getPhysicalNumberOfRows() < 2) {
                result.getErrors().add("The Excel sheet is empty or contains only a header row.");
                return result;
            }

            Row headerRow = sheet.getRow(0);
            Map<String, Integer> colMap = buildColumnMappingFromRow(headerRow);

            int totalRows = 0;
            int successCount = 0;
            int skippedCount = 0;

            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null || isRowEmpty(row)) continue;

                totalRows++;
                int rowNum = r + 1; // 1-based index for human display

                try {
                    String name = getCellValueAsString(row.getCell(colMap.getOrDefault("name", 0)));
                    String code = getCellValueAsString(row.getCell(colMap.getOrDefault("code", 1)));
                    String barcode = getCellValueAsString(row.getCell(colMap.getOrDefault("barcode", 2)));
                    String categoryName = getCellValueAsString(row.getCell(colMap.getOrDefault("category", 3)));
                    String brandName = getCellValueAsString(row.getCell(colMap.getOrDefault("brand", 4)));
                    String costPriceStr = getCellValueAsString(row.getCell(colMap.getOrDefault("costPrice", 5)));
                    String priceStr = getCellValueAsString(row.getCell(colMap.getOrDefault("price", 6)));
                    String openingStockStr = getCellValueAsString(row.getCell(colMap.getOrDefault("openingStock", 7)));
                    String minStockStr = getCellValueAsString(row.getCell(colMap.getOrDefault("minStock", 8)));
                    String unitStr = getCellValueAsString(row.getCell(colMap.getOrDefault("unit", 9)));

                    processProductRow(rowNum, name, code, barcode, categoryName, brandName,
                            costPriceStr, priceStr, openingStockStr, minStockStr, unitStr, result);
                    successCount++;
                } catch (Exception ex) {
                    skippedCount++;
                    result.getErrors().add("Row " + rowNum + ": " + ex.getMessage());
                }
            }

            result.setTotalRows(totalRows);
            result.setSuccessCount(successCount);
            result.setSkippedCount(skippedCount);
            return result;
        }
    }

    private ProductBulkImportResultDto parseAndImportCsv(Tenant tenant, InputStream in) throws Exception {
        ProductBulkImportResultDto result = new ProductBulkImportResultDto();
        result.setTenantId(tenant.getTenantId());
        result.setTenantName(tenant.getName());

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                result.getErrors().add("The CSV file is completely empty.");
                return result;
            }

            // Remove UTF-8 BOM if present
            if (headerLine.startsWith("\uFEFF")) {
                headerLine = headerLine.substring(1);
            }

            List<String> headers = parseCsvLine(headerLine);
            Map<String, Integer> colMap = buildColumnMappingFromList(headers);

            int totalRows = 0;
            int successCount = 0;
            int skippedCount = 0;
            int rowNum = 1;

            String line;
            while ((line = reader.readLine()) != null) {
                rowNum++;
                if (line.trim().isEmpty()) continue;

                List<String> cols = parseCsvLine(line);
                if (cols.isEmpty() || cols.stream().allMatch(String::isBlank)) continue;

                totalRows++;
                try {
                    String name = getColVal(cols, colMap.getOrDefault("name", 0));
                    String code = getColVal(cols, colMap.getOrDefault("code", 1));
                    String barcode = getColVal(cols, colMap.getOrDefault("barcode", 2));
                    String categoryName = getColVal(cols, colMap.getOrDefault("category", 3));
                    String brandName = getColVal(cols, colMap.getOrDefault("brand", 4));
                    String costPriceStr = getColVal(cols, colMap.getOrDefault("costPrice", 5));
                    String priceStr = getColVal(cols, colMap.getOrDefault("price", 6));
                    String openingStockStr = getColVal(cols, colMap.getOrDefault("openingStock", 7));
                    String minStockStr = getColVal(cols, colMap.getOrDefault("minStock", 8));
                    String unitStr = getColVal(cols, colMap.getOrDefault("unit", 9));

                    processProductRow(rowNum, name, code, barcode, categoryName, brandName,
                            costPriceStr, priceStr, openingStockStr, minStockStr, unitStr, result);
                    successCount++;
                } catch (Exception ex) {
                    skippedCount++;
                    result.getErrors().add("Row " + rowNum + ": " + ex.getMessage());
                }
            }

            result.setTotalRows(totalRows);
            result.setSuccessCount(successCount);
            result.setSkippedCount(skippedCount);
            return result;
        }
    }

    private void processProductRow(
            int rowNum, String name, String code, String barcode,
            String categoryName, String brandName, String costPriceStr,
            String priceStr, String openingStockStr, String minStockStr,
            String unitStr, ProductBulkImportResultDto result) {

        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Product name is required.");
        }
        name = name.trim();

        // Resolve or generate product code
        if (code == null || code.trim().isEmpty()) {
            code = "PRD-" + System.currentTimeMillis() % 1000000 + "-" + rowNum;
        } else {
            code = code.trim();
        }

        if (productRepository.existsByCode(code)) {
            throw new IllegalArgumentException("Product code '" + code + "' already exists.");
        }

        if (barcode != null && !barcode.trim().isEmpty()) {
            barcode = barcode.trim();
            if (productRepository.existsByBarcodeAndDeletedFalse(barcode)) {
                throw new IllegalArgumentException("Barcode '" + barcode + "' is already assigned to another product.");
            }
        } else {
            barcode = null;
        }

        // Category resolution
        if (categoryName == null || categoryName.trim().isEmpty()) {
            categoryName = "সাধারণ (General)";
        }
        categoryName = categoryName.trim();
        Category category = resolveOrCreateCategory(categoryName);

        // Brand resolution
        Brand brand = null;
        if (brandName != null && !brandName.trim().isEmpty()) {
            brand = resolveOrCreateBrand(brandName.trim());
        }

        // Prices & Stock resolution (with Bengali digits normalization)
        BigDecimal price = parseBigDecimal(priceStr, BigDecimal.ZERO);
        BigDecimal costPrice = parseBigDecimal(costPriceStr, price);
        BigDecimal openingStock = parseBigDecimal(openingStockStr, BigDecimal.ZERO);
        BigDecimal minStock = parseBigDecimal(minStockStr, new BigDecimal("10"));

        // Unit of measure
        UnitOfMeasure uom = parseUnitOfMeasure(unitStr);

        // Create Product entity
        Product product = new Product();
        product.setName(name);
        product.setCode(code);
        product.setBarcode(barcode);
        product.setCategory(category);
        product.setBrand(brand);
        product.setPrice(price);
        product.setCostPrice(costPrice);
        product.setOpeningStock(openingStock);
        product.setStock(openingStock.floatValue());
        product.setMinimumStockLevel(minStock);
        product.setUnitOfMeasure(uom);
        product.setStatus(openingStock.compareTo(BigDecimal.ZERO) > 0 ? ProductStatus.AVAILABLE : ProductStatus.OUT_OF_STOCK);
        product.setReorderAlertEnabled(true);
        product.setCreated_date(LocalDate.now());
        product.setCreated_time(LocalTime.now());
        product.setCreated_by_id("ADMIN_BULK_IMPORT");
        product.setCreated_by_name("Platform Admin");

        Product savedProduct = productRepository.save(product);

        // If openingStock > 0, initialize stock location (outlet or warehouse)
        if (openingStock.compareTo(BigDecimal.ZERO) > 0) {
            initializeStockRecord(savedProduct, openingStock);
        }

        result.getImportedProductNames().add(savedProduct.getName() + " (" + savedProduct.getCode() + ")");
    }

    private void initializeStockRecord(Product product, BigDecimal openingStock) {
        try {
            List<Outlet> outlets = outletRepository.findByDeletedFalseOrderByIdDesc();
            if (!outlets.isEmpty()) {
                Outlet primaryOutlet = outlets.get(0);
                ProductStock ps = new ProductStock();
                ps.setProduct(product);
                ps.setOutlet(primaryOutlet);
                ps.setCurrentStock(openingStock);
                ps.setLastUpdatedDate(LocalDate.now());
                ps.setLastUpdatedTime(LocalTime.now());
                ps.setLastUpdatedBy("ADMIN_BULK_IMPORT");
                productStockRepository.save(ps);
                return;
            }

            List<Warehouse> warehouses = warehouseRepository.findByDeletedFalseOrderByIdDesc();
            if (!warehouses.isEmpty()) {
                Warehouse primaryWarehouse = warehouses.get(0);
                ProductStock ps = new ProductStock();
                ps.setProduct(product);
                ps.setWarehouse(primaryWarehouse);
                ps.setCurrentStock(openingStock);
                ps.setLastUpdatedDate(LocalDate.now());
                ps.setLastUpdatedTime(LocalTime.now());
                ps.setLastUpdatedBy("ADMIN_BULK_IMPORT");
                productStockRepository.save(ps);
            }
        } catch (Exception ignored) {
            // Product is still saved with openingStock on product entity
        }
    }

    private Category resolveOrCreateCategory(String categoryName) {
        return categoryRepository.findFirstByNameIgnoreCaseAndDeletedFalse(categoryName)
                .orElseGet(() -> {
                    Category cat = new Category();
                    cat.setName(categoryName);
                    cat.setCode("CAT-" + System.currentTimeMillis() % 100000);
                    cat.setCreated_date(LocalDate.now());
                    cat.setCreated_time(LocalTime.now());
                    cat.setCreated_by_id("ADMIN_BULK_IMPORT");
                    return categoryRepository.save(cat);
                });
    }

    private Brand resolveOrCreateBrand(String brandName) {
        return brandRepository.findFirstByNameIgnoreCaseAndDeletedFalse(brandName)
                .orElseGet(() -> {
                    Brand b = new Brand();
                    b.setName(brandName);
                    b.setCode("BRD-" + System.currentTimeMillis() % 100000);
                    b.setCreated_date(LocalDate.now());
                    b.setCreated_time(LocalTime.now());
                    b.setCreated_by_id("ADMIN_BULK_IMPORT");
                    return brandRepository.save(b);
                });
    }

    private UnitOfMeasure parseUnitOfMeasure(String unitStr) {
        if (unitStr == null || unitStr.trim().isEmpty()) return UnitOfMeasure.PIECE;
        String u = unitStr.trim().toUpperCase();

        for (UnitOfMeasure value : UnitOfMeasure.values()) {
            if (value.name().equals(u)) return value;
        }

        if (u.contains("কেজি") || u.contains("KG") || u.contains("KILO")) return UnitOfMeasure.KG;
        if (u.contains("গ্রাম") || u.contains("GRAM") || u.contains("GM")) return UnitOfMeasure.GRAM;
        if (u.contains("লিটার") || u.contains("LITER") || u.contains("LITRE") || u.equals("L")) return UnitOfMeasure.LITER;
        if (u.contains("মিলি") || u.contains("ML")) return UnitOfMeasure.ML;
        if (u.contains("বক্স") || u.contains("বাক্স") || u.contains("BOX")) return UnitOfMeasure.BOX;
        if (u.contains("প্যাক") || u.contains("প্যাকেট") || u.contains("PACK")) return UnitOfMeasure.PACK;
        if (u.contains("ডজন") || u.contains("DOZEN")) return UnitOfMeasure.DOZEN;
        if (u.contains("মিটার") || u.contains("METER") || u.equals("M")) return UnitOfMeasure.METER;
        if (u.contains("বস্তা") || u.contains("ব্যাগ") || u.contains("BAG") || u.contains("SACK")) return UnitOfMeasure.BAG;
        if (u.contains("কার্টন") || u.contains("CARTON") || u.equals("CTN")) return UnitOfMeasure.CARTON;
        if (u.contains("সিলিন্ডার") || u.contains("CYLINDER")) return UnitOfMeasure.CYLINDER;
        if (u.contains("জার") || u.contains("JAR")) return UnitOfMeasure.JAR;
        if (u.contains("বোতল") || u.contains("BOTTLE")) return UnitOfMeasure.BOTTLE;
        if (u.contains("রোল") || u.contains("ROLL")) return UnitOfMeasure.ROLL;
        if (u.contains("জোড়া") || u.contains("জোড়া") || u.contains("PAIR")) return UnitOfMeasure.PAIR;
        if (u.contains("সেট") || u.equals("SETS")) return UnitOfMeasure.SET;
        if (u.contains("ফুট") || u.contains("FEET") || u.contains("FOOT") || u.equals("FT")) return UnitOfMeasure.FEET;

        return UnitOfMeasure.PIECE;
    }

    private BigDecimal parseBigDecimal(String str, BigDecimal defaultValue) {
        if (str == null || str.trim().isEmpty()) return defaultValue;
        try {
            String normalized = normalizeBengaliDigits(str.trim());
            return new BigDecimal(normalized);
        } catch (Exception e) {
            return defaultValue;
        }
    }

    /**
     * Converts Bengali digits (০-৯) to standard ASCII digits (0-9).
     */
    private String normalizeBengaliDigits(String input) {
        if (input == null) return null;
        char[] bengaliDigits = {'০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯'};
        StringBuilder sb = new StringBuilder();
        for (char c : input.toCharArray()) {
            boolean matched = false;
            for (int i = 0; i < 10; i++) {
                if (c == bengaliDigits[i]) {
                    sb.append(i);
                    matched = true;
                    break;
                }
            }
            if (!matched && (Character.isDigit(c) || c == '.' || c == '-')) {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private Map<String, Integer> buildColumnMappingFromRow(Row headerRow) {
        Map<String, Integer> map = new HashMap<>();
        if (headerRow == null) return map;

        for (int i = 0; i < headerRow.getLastCellNum(); i++) {
            Cell cell = headerRow.getCell(i);
            if (cell == null) continue;
            String text = getCellValueAsString(cell).toLowerCase();
            mapColumn(text, i, map);
        }
        return map;
    }

    private Map<String, Integer> buildColumnMappingFromList(List<String> headers) {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            String text = headers.get(i).toLowerCase();
            mapColumn(text, i, map);
        }
        return map;
    }

    private void mapColumn(String text, int colIdx, Map<String, Integer> map) {
        if ((text.contains("নাম") || text.contains("name")) && !map.containsKey("name")) {
            map.put("name", colIdx);
        } else if ((text.contains("কোড") || text.contains("code")) && !map.containsKey("code")) {
            map.put("code", colIdx);
        } else if (text.contains("বারকোড") || text.contains("barcode")) {
            map.put("barcode", colIdx);
        } else if (text.contains("ক্যাটাগরি") || text.contains("category")) {
            map.put("category", colIdx);
        } else if (text.contains("ব্র্যান্ড") || text.contains("brand")) {
            map.put("brand", colIdx);
        } else if (text.contains("ক্রয়") || text.contains("cost") || text.contains("purchase")) {
            map.put("costPrice", colIdx);
        } else if (text.contains("বিক্রয়") || text.contains("price") || text.contains("sale")) {
            map.put("price", colIdx);
        } else if (text.contains("প্রাথমিক") || text.contains("opening") || text.contains("স্টক") || text.contains("stock")) {
            if (text.contains("ন্যূনতম") || text.contains("সতর্কতা") || text.contains("min") || text.contains("alert")) {
                map.put("minStock", colIdx);
            } else if (!map.containsKey("openingStock")) {
                map.put("openingStock", colIdx);
            }
        } else if (text.contains("একক") || text.contains("unit") || text.contains("uom")) {
            map.put("unit", colIdx);
        }
    }

    private String getCellValueAsString(Cell cell) {
        if (cell == null) return "";
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> {
                double val = cell.getNumericCellValue();
                if (val == Math.floor(val)) {
                    yield String.valueOf((long) val);
                } else {
                    yield String.valueOf(val);
                }
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> {
                try {
                    yield cell.getStringCellValue().trim();
                } catch (Exception e) {
                    yield String.valueOf(cell.getNumericCellValue());
                }
            }
            default -> "";
        };
    }

    private boolean isRowEmpty(Row row) {
        for (int c = row.getFirstCellNum(); c < row.getLastCellNum(); c++) {
            Cell cell = row.getCell(c);
            if (cell != null && cell.getCellType() != CellType.BLANK && !getCellValueAsString(cell).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private List<String> parseCsvLine(String line) {
        List<String> list = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                list.add(sb.toString().trim());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        list.add(sb.toString().trim());
        return list;
    }

    private String getColVal(List<String> cols, int idx) {
        if (idx >= 0 && idx < cols.size()) {
            String val = cols.get(idx);
            if (val.startsWith("\"") && val.endsWith("\"") && val.length() >= 2) {
                val = val.substring(1, val.length() - 1);
            }
            return val.trim();
        }
        return "";
    }
}

