# Phase 7 — Remaining Backlog: Implementation Design Doc

Status: PLANNING ONLY — no source code has been modified.
Date: 2026-07-15

Backend root: `/home/evan/Desktop/Evan/DIGITAL RANGERS FILES/Projects/DeepManage/DeepManage`
(Java package root: `src/main/java/com/digitalrangersbd/DeepManage` — abbreviated below as `BE/`)
Frontend root: `/home/evan/Desktop/Evan/Flutter Apps/deep_manage_app` (abbreviated below as `FE/`)

---

## 1. Overview + Tier Table

Phase 7 sweeps up every remaining backlog item, grouped by cost/benefit:

- **Tier A** — cheap and high value; do before launch.
- **Tier B** — moderate effort; deferrable to immediately post-launch.
- **Tier C** — larger features; explicitly post-launch.

| # | Item | Tier | Effort | Launch-critical? |
|---|------|------|--------|------------------|
| A1 | Report period presets (Today / This Week / This Month / etc.) | A | S | Yes |
| A2 | Text search (products, customers, suppliers) | A | S | Yes |
| A3 | Dead Stock report | A | S–M | Yes |
| A4 | Deleted Records / Trash viewer | A | S–M | Yes |
| B1 | Invoice Settings (branded PDF receipt) | B | M | No |
| B2 | Timezone setting | B | M | No |
| B3 | Login History | B | S–M | No |
| B4 | Physical Count workflow | B | M | No |
| B5 | Opening Balance workflow | B | S–M | No |
| B6 | Real notifications engine | B | M | No |
| C1 | Excel (XLSX) export | C | M–L | No |
| C2 | Product Variants | C | L | No |
| C3 | Product Expiry tracking | C | M–L | No |
| C4 | Backup / Restore | C | L | No |

Effort legend: S = under a day, M = 1–3 days, L = 3+ days.

---

## 2. Tier A — Cheap & High Value (do before launch)

### A1. Report Period Presets

**Current state.** Every report controller takes optional `startDate`/`endDate` as ISO `LocalDate` `@RequestParam`s — e.g. `BE/Controller/SaleReportController.java` (`GET /sale-report` with `startDate`, `endDate`, `outletId`, `customerId`, `soldById`, `productId`, `paymentTypeId`, `reference`); same pattern in `PurchaseReportController`, `ExpenseReportController`, `ProfitLossReportController`, `CustomerSaleReportController`, `SupplierReportController`. On the frontend, `FE/lib/View/Reports/SaleReportScreen.dart` uses two `TextEditingController`s (lines 47–48) filled by `showDatePicker` via `_pickDate()` (line 113) — the user must manually pick both dates every time. Sibling screens (`PurchaseReportScreen.dart`, `ExpenseReportScreen.dart`, `ProfitLossReportScreen.dart`, `CustomerReportScreen.dart`, `SupplierReport.dart`) share the pattern.

**Backend changes.** None. The existing `startDate`/`endDate` params already support any range; presets are purely a client concern.

**Frontend changes.**
1. New shared widget `FE/lib/View/Reports/Widgets/ReportPeriodPresets.dart`: a horizontal `Wrap`/`SingleChildScrollView` of `ChoiceChip`s — **Today, Yesterday, This Week, Last Week, This Month, Last Month, This Year, Custom**.
2. Widget contract: `onRangeSelected(DateTime start, DateTime end)` callback; each chip computes its range with pure Dart (`DateTime.now()`, `DateUtils`), formats as `yyyy-MM-dd` (matching the ISO format the controllers parse), and writes into the two existing `TextEditingController`s, then triggers the existing fetch (the same code path as the current "apply filters" action, e.g. the block around line 87 in `SaleReportScreen.dart` that calls `_textOrNull(startDateController)`).
3. Extract the range math into `FE/lib/Utility/DateRangePresets.dart` (pure function `DateTimeRange rangeFor(PresetType)`) so it is unit-testable.
4. Drop the widget into all 6 date-filtered report screens above `startDateController`/`endDateController` fields (~5 lines per screen). `StockReportScreen.dart` is excluded (its controller `BE/Controller/StockReportController.java` takes no dates — only `warehouseId`/`outletId`/`categoryId`/`status`).
5. Selecting "Custom" simply focuses the existing manual pickers; manually editing a date deselects the active chip.

**Effort:** S. **Launch-critical:** Yes — biggest day-to-day UX win for the least code.

---

### A2. Text Search (Products, Customers, Suppliers)

**Current state.** `BE/Controller/ProductController.java` `GET /product/view` accepts only `page`/`size`; `BE/Repository/ProductRepository.java` has `findByDeletedFalse(Pageable)` and a `@Query` `findFilteredProducts(categoryId, pageable)` but **no `...Containing` search method**. `BE/Controller/UserController.java` `GET /user/view` likewise takes only `page`/`size` (customers and suppliers are `User` rows — `BE/Entity/User.java` has `firstName`, `lastName`, `email`, `mobile`, `companyName`). Product lookup by exact barcode exists (`findByBarcodeAndDeletedFalse`) but there is no free-text search anywhere.

**Backend changes.**
1. `ProductRepository`: add
   ```java
   @Query("SELECT p FROM Product p WHERE p.deleted = false AND " +
          "(LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
          " LOWER(p.code) LIKE LOWER(CONCAT('%', :q, '%')) OR " +
          " LOWER(p.barcode) LIKE LOWER(CONCAT('%', :q, '%')))")
   Page<Product> searchProducts(@Param("q") String q, Pageable pageable);
   ```
   (An explicit `@Query` is preferred over a derived `findByDeletedFalseAndNameContainingIgnoreCaseOr...` name, which becomes unreadable across 3 fields.)
2. `ProductController /product/view`: add `@RequestParam(required = false) String search`; when non-blank, `ProductService` delegates to `searchProducts`, otherwise the current `findByDeletedFalse(pageable)` path. Also thread `search` through the existing `findFilteredProducts` category filter (extend that `@Query` with the same `LIKE` clause guarded by `:search IS NULL`).
3. `UserRepository`: mirror with `searchUsers(@Param("q") String q, Pageable pageable)` over `firstName`, `lastName`, `email`, `mobile`, `companyName` (all `deleted = false`). If user listing is already role-filtered (customer vs supplier), add the role predicate to the same query; otherwise expose `?search=` on `GET /user/view` and let the existing role filtering compose.
4. `UserController /user/view`: add optional `?search=` identically.

**Frontend changes.**
1. Product list screen: add a `TextField` search bar (debounced ~400 ms via a `Timer` in the screen state) that appends `search` to the existing paged product query in `FE/lib/Repository/ProductRepository.dart` / product API class; reset to page 0 on each new query.
2. Customer and Supplier list screens: same debounced search bar wired to the user list call with `?search=`.
3. Bloc events: add `SearchChanged(String query)` to the relevant Blocs (`Product`, and the customer/supplier user Blocs) that re-dispatches the existing "load page" event with the query included — no new state shapes needed.

**Effort:** S. **Launch-critical:** Yes — table-stakes for any list with more than ~30 rows.

---

### A3. Dead Stock Report

**Current state.** `BE/Entity/StockLedger.java` records every movement (`transactionType`, `quantityIn/Out`, `balanceAfter`, `transactionDate`). `BE/Repository/StockLedgerRepository.java` has only `calculateBalanceForLocation(...)` and `findLatestByProductId(...)`. `BE/Service/StockReportService.java` builds `ProductStockDto`s from per-source quantity maps (purchased/sold/returned/transferred/adjusted) but has no "no movement since X" concept. There is no dead-stock endpoint or screen.

**Backend changes.**
1. `StockLedgerRepository`: add a "last sale date per product" query:
   ```java
   @Query("SELECT sl.product.id AS productId, MAX(sl.transactionDate) AS lastDate " +
          "FROM StockLedger sl WHERE sl.transactionType = com.digitalrangersbd.DeepManage.Enum.StockTransactionType.SALE " +
          "AND sl.product.id IN :productIds GROUP BY sl.product.id")
   List<ProductLastMovementProjection> findLastSaleDates(@Param("productIds") List<Long> productIds);
   ```
   plus an interface projection `ProductLastMovementProjection { Long getProductId(); LocalDate getLastDate(); }` alongside the existing projections used by `StockReportService`.
2. New DTO `DeadStockItemDto` (productId, name, code, category, currentStock, stockValue = stock × `costPrice`, lastSaleDate nullable, daysSinceLastSale).
3. New service method `StockReportService.getDeadStockReport(int inactiveDays, Long warehouseId, Long outletId, Long categoryId, Pageable pageable)`:
   - fetch non-deleted products with stock > 0 (reuse `ProductRepository.findByDeletedFalse...` family),
   - join with `findLastSaleDates`; a product is dead when `lastSaleDate == null` (never sold) or `lastSaleDate < today − inactiveDays`,
   - sort by `stockValue` desc so the most capital-locking items surface first.
4. New endpoint on `BE/Controller/StockReportController.java`: `GET /stock-report/dead-stock?inactiveDays=90&warehouseId=&outletId=&categoryId=&page=&size=` (default `inactiveDays` 90), returning `Page<DeadStockItemDto>` plus a summary header object (total dead items, total locked value).

**Frontend changes.**
1. New screen `FE/lib/View/Reports/DeadStockReportScreen.dart` mirroring `StockReportScreen.dart` (same filter dropdowns for warehouse/outlet/category), plus an `inactiveDays` selector (chips: 30 / 60 / 90 / 180 days).
2. Repository method `getDeadStockReport(...)` in the stock-report repository/API class; simple table with product, stock, value, "last sold N days ago / never".
3. Register the route in the reports menu next to the existing Stock Report entry.

**Effort:** S–M. **Launch-critical:** Yes — direct inventory-cost visibility, and it reuses the existing report scaffolding.

---

### A4. Deleted Records / Trash Viewer

**Current state.** Soft-delete is universal: `BE/Entity/BaseEntity.java` carries `deleted`, `deletedById`, `deletedByName`, `deletedDate`, `deletedTime`. Repositories expose only `findByDeletedFalse` (e.g. `BE/Repository/ProductRepository.java`) — **there is no `findByDeletedTrue` anywhere**, so deleted rows are invisible. The frontend already ships restore plumbing: `FE/lib/Repository/WarehouseRepository.dart` `restoreWarehouse()` (line 73) PUTs `{deleted:false, deletedById:null, ...}` through the generic update endpoint, and `restoreSale`, `restorePurchase`, `restorePaymentType`, `restoreWeightLess`, `restoreWeightWastage` exist with matching Bloc events (`WarehouseBloc.dart` line 82 etc.) — but there is no screen listing deleted records to restore *from*.

**Backend changes.**
1. Add `Page<X> findByDeletedTrue(Pageable pageable)` to the repositories of the entity types worth surfacing in v1 of the trash: `Product`, `User`, `Warehouse`, `Outlet`, `Category`, `Brand`, `PaymentType`, `Sale`, `Purchase`, `Expense` (one derived method each — trivially cheap).
2. New `BE/Controller/TrashController.java`:
   - `GET /trash/{entityType}?page=&size=` → paged list of deleted rows for that type, mapped to a slim `TrashItemDto` (id, displayName, deletedByName, deletedDate, deletedTime) via a small `TrashService` with a `switch` over an `entityType` string enum. This avoids N nearly-identical endpoints.
   - `PUT /trash/{entityType}/{id}/restore` → sets `deleted=false` and nulls the four `deletedBy*/deletedDate/deletedTime` fields **server-side**. This is deliberately added even though the frontend currently fakes restore through `/update/{id}`: routing restore through update means the update DTO must accept `deleted` — a dedicated endpoint is safer, auditable, and lets update DTOs stop exposing the flag later.
3. Guard both endpoints to admin role (same `SecurityException` convention used across controllers, e.g. `ProductController`).

**Frontend changes.**
1. New screen `FE/lib/View/Settings/TrashScreen.dart`: entity-type tab bar or dropdown (Products, Users, Warehouses, …) + paged list; each row shows name, "deleted by X on date", and a Restore button with confirm dialog.
2. New `FE/lib/Repository/TrashRepository.dart` with `getDeleted(entityType, page, size)` and `restore(entityType, id)` hitting the new endpoints; small `TrashBloc`.
3. Existing per-entity `restore*` repository methods keep working during transition; migrate them to the `/trash/.../restore` endpoint opportunistically (not a blocker).

**Effort:** S–M (repetitive but shallow). **Launch-critical:** Yes — soft-delete without a trash viewer means "deleted by accident" equals "gone" for end users.

---

## 3. Tier B — Moderate, Deferrable

### B1. Invoice Settings (Branded PDF Receipt)

**Current state.** `BE/Entity/ShopSettings.java` holds `shopName`, `address`, `contactNumber`, `email`, `currencySymbol`, `logoUrl`; `BE/Controller/ShopSettingsController.java` exposes `GET`/`POST /api/shop-settings`. But `BE/Service/PdfReceiptService.java` (OpenPDF, `com.lowagie.text`) ignores all of it — it prints a hardcoded "Invoice / Receipt" title and hardcodes `"$"` for amounts (lines 50–51), with no logo, footer, or shop identity.

**Backend changes.**
1. Extend `ShopSettings` with invoice fields: `invoiceHeaderText`, `invoiceFooterText` (e.g. return policy / thank-you line), `invoicePrefix` (e.g. "INV-"), `showLogoOnInvoice` (boolean), `invoiceTermsAndConditions` (TEXT). (Simple nullable columns — Hibernate DDL handles them the same way the existing columns were added.)
2. Inject `ShopSettingsService` into `PdfReceiptService`; render: logo (fetched from `logoUrl` if `showLogoOnInvoice`), `shopName`/`address`/`contactNumber`/`email` header block, `currencySymbol` instead of the hardcoded `$`, footer text + terms at the bottom. Guard every field for null so a fresh install still prints.
3. No new endpoints — the existing `POST /api/shop-settings` upsert carries the new fields automatically since the controller binds the whole entity.

**Frontend changes.**
1. Extend the Shop Settings screen/model (`ShopSettings` model + settings form) with the five new fields (text fields + a switch for the logo).
2. No changes to receipt viewing — the PDF bytes already flow through `FE/lib/Service/FileExportService.dart` (`saveAndShare`).

**Effort:** M. **Launch-critical:** No — receipts already print; this is polish (though high-perceived-value polish).

### B2. Timezone Setting

**Current state.** All timestamps use server-default zone: `BaseEntity` stores `LocalDate`/`LocalTime` pairs, `StockLedger.transactionDate/transactionTime` likewise; nothing references `ZoneId` anywhere in `BE/`. `ShopSettings` has no timezone field. If the server runs in UTC but the shop is in Asia/Dhaka, "today's report" boundaries are wrong by 6 hours.

**Backend changes.**
1. Add `private String timezone;` (IANA id, e.g. `"Asia/Dhaka"`) to `ShopSettings`; default null ⇒ server zone.
2. New `@Component TimeProvider` (`LocalDate today()`, `LocalTime now()`, `ZonedDateTime nowZoned()`) that reads `ShopSettings.timezone` (cached, invalidated on settings save) and falls back to `ZoneId.systemDefault()`.
3. Sweep every `LocalDate.now()` / `LocalTime.now()` call site (entity-auditing helpers that populate `BaseEntity` created/updated fields, `StockManagementService` ledger stamping, report "default to today" logic, receipt dates) to use `TimeProvider`. This sweep is the real work — grep-driven, mechanical, but must be complete to be correct.
4. Report controllers stay unchanged (client already sends explicit dates); only *server-side defaults* change.
5. Do **not** migrate stored data — existing `LocalDate/LocalTime` values are interpreted as shop-local going forward. Document this in the migration note.

**Frontend changes.**
1. Timezone dropdown on the Shop Settings screen (curated list of common IANA zones + search, or a plain text field validated against a known list from a static JSON asset).
2. Display side needs nothing: the app already shows the server's date/time strings verbatim.

**Effort:** M (small feature, wide mechanical sweep). **Launch-critical:** No if server zone is set to the shop's zone at deploy time (recommended stop-gap: set `TZ`/`-Duser.timezone` in the `Dockerfile`); Yes only for multi-region SaaS ambitions.

### B3. Login History

**Current state.** `BE/Controller/AuthController.java` `POST /auth/login` → `LoginService.login()` → `JwtService.generateToken(email, user_id)` (`BE/JWT/JwtService.java`). Nothing is persisted about the event. (Side finding worth fixing in the same PR: `JwtService` hardcodes the secret and issues tokens with a **50-year expiry** — line `1000 * 60 * 60 * 24 * 365 * 50`.)

**Backend changes.**
1. New entity `LoginHistory extends BaseEntity`: `userId`, `userName`, `email`, `success` (boolean), `failureReason` (nullable), `ipAddress`, `userAgent`, `loginDate`, `loginTime`.
2. New `LoginHistoryRepository` (`Page<LoginHistory> findAll(Pageable)`, `Page<LoginHistory> findByUserId(String, Pageable)`).
3. In `LoginService.login()` (or in `AuthController` where `HttpServletRequest` is available): record a row on both success and failure (bad password / unknown email), extracting `X-Forwarded-For`→remote addr and `User-Agent`. Persist failures in a `try/catch` so history writes can never break login.
4. New `LoginHistoryController`: `GET /auth/login-history?userId=&page=&size=` — admin-only; a user may fetch their own.
5. (Same-PR hygiene) externalize `SECRET_KEY` to a property/env var and cut token life to e.g. 30 days with the frontend already handling 401 → re-login via `AuthGate`.

**Frontend changes.**
1. New screen `FE/lib/View/Settings/LoginHistoryScreen.dart`: paged table (user, date/time, success ✓/✗, IP, device), optional user filter for admins.
2. Repository + Bloc following the existing list-screen pattern.

**Effort:** S–M. **Launch-critical:** No — but cheap audit/security value; schedule early in post-launch.

### B4. Physical Count Workflow

**Current state.** `BE/Enum/StockTransactionType.java` already defines `PHYSICAL_COUNT`, and `BE/Service/StockManagementService.recordStockMovement(StockMovementRequest)` already handles ledger creation, `ProductStock` upsert with locking (`findByProductAndWarehouseAndOutletForUpdate`), retry, and idempotency records. But nothing *initiates* a physical count — no endpoint, no UI, and no logic that converts "counted quantity" into an in/out delta.

**Backend changes.**
1. New DTO `PhysicalCountRequest`: `warehouseId`/`outletId` (exactly one), `List<CountLine>{ productId, countedQuantity }`, `note`, `idempotencyKey`.
2. New method `StockManagementService.applyPhysicalCount(request)`:
   - per line: read current balance via `StockLedgerRepository.calculateBalanceForLocation(productId, warehouseId, outletId)`;
   - `delta = countedQuantity − currentBalance`; skip zero deltas;
   - build a `StockMovementRequest` with `transactionType = PHYSICAL_COUNT`, `quantityIn = max(delta,0)`, `quantityOut = max(−delta,0)`, `reason = "Physical count" + note`, and delegate to the existing `recordStockMovement` so locking/idempotency/audit (`AuditLogService`) are reused verbatim;
   - wrap the batch in one `@Transactional`.
3. New endpoint `POST /stock/physical-count` (on the existing stock controller or a small new `PhysicalCountController`), returning per-line results (old balance, counted, delta, new balance).
4. Optional v1.1: a `PhysicalCountSession` header entity for history; **not** required for v1 — the ledger rows (`transactionType = PHYSICAL_COUNT`, shared `sourceReference`) are already the audit trail.

**Frontend changes.**
1. New screen `FE/lib/View/Stock/PhysicalCountScreen.dart`: pick location → searchable product list (reuses A2 search) → enter counted quantity per product (show system quantity next to it) → review deltas → submit.
2. Repository method + Bloc; success screen shows the applied adjustments.

**Effort:** M (backend is thin because `recordStockMovement` does the heavy lifting; the counting UI is most of the cost). **Launch-critical:** No — `POSITIVE/NEGATIVE_ADJUSTMENT` flows cover corrections at launch.

### B5. Opening Balance Workflow

**Current state.** `OPENING_BALANCE` exists in `StockTransactionType`, and `BE/Entity/Product.java` has an `openingStock` column (`BigDecimal`, default ZERO) — but nothing turns `openingStock` into a `StockLedger` row, so opening quantities never reach `calculateBalanceForLocation` or the stock report.

**Backend changes.**
1. Decide the model: **deprecate the bare `Product.openingStock` column as the source of truth**; the ledger becomes truth (consistent with everything else).
2. New endpoint `POST /stock/opening-balance` with DTO `{ warehouseId|outletId, lines: [{productId, quantity, unitCost?}], idempotencyKey }`; service method builds `StockMovementRequest`s with `transactionType = OPENING_BALANCE`, `quantityIn = quantity`, delegating to `recordStockMovement`.
3. Guard: reject a line if that product already has *any* ledger rows at that location (opening balance must be first), returning a clear per-line error; allow override only via the Physical Count flow.
4. Product-create convenience: when a product is created with `openingStock > 0` and a default location is configured, `ProductService.createProduct` fires the same service call — keeping the existing create-form UX working while landing the data in the ledger.

**Frontend changes.**
1. Reuse the Physical Count screen shell as an "Opening Balance" mode (identical table, different endpoint and copy), or a dedicated slim screen.
2. Keep the existing `openingStock` field on the product form; it now feeds the ledger path.

**Effort:** S–M (mostly a thin wrapper over B4's plumbing — build B4 first). **Launch-critical:** No, *provided* onboarding uses purchases or adjustments to seed stock; Yes if launch customers migrate from another system with existing inventory — decide per launch plan.

### B6. Real Notifications Engine

**Current state.** `BE/Entity/Notification.java` (title, message, `readStatus`, `user`) exists with a CRUD-only `NotificationService`/`NotificationController` (`GET /api/notifications` returns **all** notifications for all users; `POST` creates one manually). Nothing generates notifications automatically, there is no mark-as-read or unread-count endpoint, and **no `@EnableScheduling`/`@Scheduled` exists anywhere** (`DeepManageApplication.java` is bare `@SpringBootApplication`). Meanwhile `Product` already carries the triggers: `minimumStockLevel` and `reorderAlertEnabled`.

**Backend changes.**
1. Enable scheduling: add `@EnableScheduling` to `DeepManageApplication` (first scheduler in the codebase — also unblocks C3 and C4).
2. `NotificationRepository`: add `findByUserUserIdAndDeletedFalseOrderByIdDesc(String, Pageable)` and `countByUserUserIdAndReadStatusFalseAndDeletedFalse(String)`.
3. `NotificationController` rework:
   - `GET /api/notifications` → current user only (from `UserContext`, as used in `UserController`), paged;
   - `GET /api/notifications/unread-count`;
   - `PUT /api/notifications/{id}/read` and `PUT /api/notifications/read-all`;
   - keep `POST` as an admin "announcement" tool.
4. New `NotificationRuleService` with `@Scheduled(cron = "0 0 8 * * *")` (respect B2's `TimeProvider` when it lands):
   - **Low stock**: products where `reorderAlertEnabled && stock <= minimumStockLevel` → one notification per product per day to admin users (dedupe by title+date).
   - **Payment due** (if credit sales carry due data): overdue receivables/payables digest.
   - Event-driven hooks (call `NotificationService.createNotification` inline): large negative adjustment, sale return created.
5. Dedupe strategy: `existsByTitleAndUserUserIdAndCreatedDate(...)` check before insert.

**Frontend changes.**
1. Notification bell with unread badge in the app bar (polling the unread-count endpoint on app resume + a periodic timer; push/WebSocket is out of scope for Phase 7).
2. Notification list screen with mark-read on tap and "mark all read"; `NotificationRepository.dart` + Bloc.

**Effort:** M. **Launch-critical:** No — reports expose the same information pull-style at launch.

---

## 4. Tier C — Larger, Post-Launch

### C1. Excel (XLSX) Export

**Current state.** Only CSV-for-sales exists: `BE/Service/CsvExportService.java` (`generateSalesCsv`, StringBuilder-based). `pom.xml` has **no Apache POI**. The frontend has **no excel/csv package** in `pubspec.yaml`; `FE/lib/Service/FileExportService.dart` just saves server-provided bytes and opens the share sheet — so exports must stay **server-side bytes**, which is the right architecture already.

**Backend changes.**
1. Add `org.apache.poi:poi-ooxml` (5.x) to `pom.xml`.
2. New `ExcelExportService` with a small generic core: `byte[] buildWorkbook(String sheetName, List<String> headers, List<List<Object>> rows)` using `SXSSFWorkbook` (streaming, bounded memory) with typed cells (numbers as numeric cells, dates as date-formatted cells) — this is the actual value over CSV.
3. Per-report adapters that map existing report DTOs (`SaleReportResponseDto`, stock report `ProductStockDto` page, A3's `DeadStockItemDto`, expenses, purchases, profit/loss) to header+rows. Reuse each report service's existing filter method so the export always matches what the screen shows.
4. Endpoints: `GET /{report}/export?format=xlsx|csv&<same filters as the report>` returning `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet` with `Content-Disposition: attachment`. Fold the existing `CsvExportService` behind `format=csv` for a uniform surface.

**Frontend changes.**
1. "Export" action (menu: PDF where available / Excel / CSV) on each report screen calling the export endpoint with the screen's current filters, then `FileExportService.saveAndShare(bytes, "sales-report-2026-07-15.xlsx", <xlsx mime>)`. No new packages needed.

**Effort:** M–L (M for the engine + 2 reports, L to cover all 7 report screens). **Launch-critical:** No — CSV/PDF paths exist for the launch demo.

### C2. Product Variants

**Current state.** `BE/Entity/Product.java` is flat — one row = one SKU (`code` and `barcode` both unique, single `price`/`costPrice`/`stock`). No variant, attribute, or parent/child concept anywhere; `StockLedger`, `ProductStock`, sale/purchase lines all FK straight to `Product`.

**Backend changes (design: keep `Product` as the stock-keeping unit — "template + variant-products" model).** A full `ProductVariant` child table would ripple through every FK in the system (ledger, batches, sale/purchase items, reports). Instead:
1. New entity `ProductTemplate` (name, brand, category, description, image) + `VariantAttribute`/`VariantOption` entities (e.g. Size: S/M/L; Color: Red/Blue).
2. Add nullable `template_id` + `variantLabel` (e.g. "Red / L") columns to `Product`. Each variant **is** a `Product` row → **zero changes** to `StockManagementService`, `StockLedger`, batches, sales, purchases, or any report. Standalone products simply have `template_id = null`.
3. Endpoints: CRUD for templates; `POST /product-template/{id}/generate-variants` takes the option matrix and bulk-creates `Product` rows (auto-suffixed `code`, per-variant `barcode`/`price` editable after generation); `GET /product/view` gains `?groupByTemplate=true` for grouped listing.
4. Migration: nothing to migrate — existing products remain standalone.

**Frontend changes.**
1. Product form: "Has variants" toggle → attribute/option editor → generated-variant grid (edit price/barcode per variant before saving).
2. Product list: grouped display (template header row, expandable variant children); POS/sale product picker shows variant label.
3. Models/Repos/Blocs for templates; `ProductModel` gains `templateId`/`variantLabel`.

**Effort:** L. **Launch-critical:** No — largest schema/UX item in the backlog; only pull forward if a signed launch customer sells apparel-like inventory.

### C3. Product Expiry Tracking

**Current state.** `Product` has no `expiryDate`; no batch-level expiry exists on purchase batches; `Notification` (see B6) is the natural alert channel but has no generator.

**Backend changes.**
1. Two-level design, shipped in order:
   - **v1 (product-level):** add nullable `expiryDate` (`LocalDate`) + `expiryAlertDays` (int, default 30) to `Product`; expose in `ProductDto`/`ProductUpdateDto`. Suits shops where a product's stock is one lot at a time.
   - **v2 (batch-level, optional later):** add `expiryDate` to the purchase-batch entity used by `StockReportService`'s `purchaseBatchRepository` path, plus FEFO pick-order in sales — substantially bigger; keep out of Phase 7 scope but design columns now so v1 doesn't block it.
2. `ProductRepository`: `findByDeletedFalseAndExpiryDateBetween(LocalDate from, LocalDate to)` and `...AndExpiryDateBefore(LocalDate)`.
3. Extend B6's `NotificationRuleService` scheduled job: "expiring within `expiryAlertDays`" and "expired with stock > 0" notifications (dedupe per product/day). **Dependency: B6 (scheduler) must land first.**
4. New report endpoint `GET /stock-report/expiry?withinDays=30` (expired / expiring-soon buckets, quantity, value) following A3's controller pattern.

**Frontend changes.**
1. Product form: expiry date picker + alert-days field; product list row badge (red = expired, amber = expiring soon).
2. Expiry report screen (mirrors A3's Dead Stock screen); notifications arrive via B6's bell.

**Effort:** M–L (M for v1 product-level; batch-level is the L). **Launch-critical:** No — unless launch verticals are pharmacy/food, in which case pull v1 into Tier B.

### C4. Backup / Restore

**Current state.** Nothing exists — no backup code, no scheduler (see B6), no admin tooling. A `Dockerfile` exists at the backend root, so deployment is containerized; the database is the single stateful asset (plus uploaded images, e.g. `Product.imageUrl` targets).

**Backend changes.**
1. **Layer 1 — operational (do first, near-zero code):** documented `pg_dump`/`mysqldump` cron on the host or a sidecar container, retained to object storage. This is the actual safety net and should be treated as a launch-ops task independent of app code. Document in `docs/` with restore drill steps.
2. **Layer 2 — in-app backup (Phase 7 scope):**
   - `BackupService.createBackup()`: invoke the DB dump binary via `ProcessBuilder` (connection settings from Spring datasource properties), stream to a timestamped `.sql.gz` in a configurable `backup.dir`, optionally zip together with the uploads folder; record a `BackupRecord` entity row (filename, size, status, trigger = MANUAL|SCHEDULED).
   - Endpoints (admin-only): `POST /api/backup` (run now), `GET /api/backup` (list records), `GET /api/backup/{id}/download` (stream file).
   - Scheduled nightly backup via `@Scheduled` + retention pruning (keep N) — **depends on B6's `@EnableScheduling`**.
3. **Restore:** deliberately **not** an in-app one-click action (a live Spring app cannot safely restore its own database under itself). Ship as: download backup + documented CLI restore procedure + a `--restore` note in the runbook. In-app restore is out of scope for Phase 7.

**Frontend changes.**
1. Settings → "Backup" screen: Backup Now button, backup list (date, size, status), download via `FileExportService.saveAndShare`. Restore surface is documentation-only.

**Effort:** L (mostly hardening/ops edges, not lines of code). **Launch-critical:** The *code* is not; **Layer 1 ops backups ARE launch-critical** — schedule the dump cron as part of launch checklist regardless of when Layer 2 ships.

---

## 5. Suggested Order Within Phase 7

Rationale: unblock dependencies early (`@EnableScheduling` gates B6→C3/C4; B4 plumbing gates B5), front-load launch-critical Tier A, batch mechanically-similar work.

1. **A1 Report period presets** — frontend-only, zero risk, immediate UX win.
2. **A2 Text search** — small backend + frontend; A3/B4 UIs reuse the product search bar.
3. **A4 Trash viewer** — repetitive repo/controller additions; independent of everything else.
4. **A3 Dead Stock report** — reuses report scaffolding; last Tier A item. → **Launch gate after this point** (plus the C4 Layer-1 ops backup cron on the launch checklist).
5. **B3 Login History** (+ JWT secret/expiry hygiene in the same PR) — small, security-adjacent, best done before real users log in.
6. **B6 Notifications engine** — lands `@EnableScheduling`, unblocking C3 and C4 scheduling.
7. **B4 Physical Count** → 8. **B5 Opening Balance** — B5 is a thin wrapper over B4's service plumbing.
9. **B1 Invoice Settings** → 10. **B2 Timezone** — both touch `ShopSettings`/settings screen; batch them.
11. **C1 Excel Export** — engine + top 2 reports first, remaining reports incrementally.
12. **C3 Product Expiry (v1 product-level)** — rides on B6's scheduler.
13. **C4 Backup Layer 2 (in-app)** — Layer 1 ops cron already running since launch.
14. **C2 Product Variants** — last; largest and most isolated by the template-model design.
