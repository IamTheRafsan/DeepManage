# DeepManage — Launch Readiness Plan

_Last updated: 2026-07-15 · Status: **PLAN ONLY — no code written yet**_

## 📁 Detailed per-phase design docs

Each phase has a full file-by-file design doc (exact classes, fields, screens, build order, tests, risks) in [docs/plans/](docs/plans/):

| Phase | Doc | Effort |
|---|---|---|
| 1 — POS discount + tax | [PHASE-1-pos-discount-tax.md](docs/plans/PHASE-1-pos-discount-tax.md) | M |
| 2 — Stock operations (adjust add / transfer / ledger) | [PHASE-2-stock-operations.md](docs/plans/PHASE-2-stock-operations.md) | S+M+M |
| 3 — Purchase Return end-to-end | [PHASE-3-purchase-return.md](docs/plans/PHASE-3-purchase-return.md) | M |
| 4 — Product image on Add | [PHASE-4-product-image.md](docs/plans/PHASE-4-product-image.md) | S |
| 5 — Dashboard truth | [PHASE-5-dashboard.md](docs/plans/PHASE-5-dashboard.md) | M |
| 6 — Audit / Activity Log | [PHASE-6-audit-log.md](docs/plans/PHASE-6-audit-log.md) | S→L |
| 7 — Backlog (Tier A/B/C) | [PHASE-7-backlog.md](docs/plans/PHASE-7-backlog.md) | varies |

**Corrections discovered while drafting the detailed docs** (they supersede this overview where they differ):
- The Sale/Purchase item dialog is named `_ProductDialog` (not `_SaleItemDialog`).
- Backend `POST /product/add` already returns the created `Product` (201 + body) — Phase 4's void gap is on the Flutter side (`ProductApi.addProduct` is `Future<void>`).
- `StockAdjustmentModel.toApiJson()` omits the required `adjustedBy` field — a one-line model fix is bundled into Phase 2a.
- ⚠️ Security (pre-launch, outside the phases): `JwtService` has a hardcoded secret with ~50-year token expiry; `NotificationController` is `@CrossOrigin("*")`. Fix before launch.

This document is the implementation plan for closing DeepManage's launch-blocking gaps. It is grounded in the actual codebase (real entity/DTO/screen names). **Customer/Supplier user work is intentionally excluded** pending a modeling decision (they are currently `User` rows with `UserType.CUSTOMER/SUPPLIER`).

## Codebases

| Side | Path | Stack |
|---|---|---|
| Backend | `/home/evan/Desktop/Evan/DIGITAL RANGERS FILES/Projects/DeepManage/DeepManage` | Spring Boot / MySQL, pkg `com.digitalrangersbd.DeepManage` |
| Frontend | `/home/evan/Flutter Apps/deep_manage_app` | Flutter, BLoC + Retrofit |

## Conventions (match these in all new code)

**Backend**
- Controllers: `@RequestMapping("/kebab-case")`, sub-paths `/add`, `/view`, `/view/{id}`, `/update/{id}`, `/delete/{id}`.
- Return **raw DTOs** (SaleReturn style), let `GlobalExceptionHandler` handle errors. No `ApiResponse` wrapper exists.
- Stock changes go through `StockManagementService.recordStockMovement()` via `Util/StockMovementHelper` (idempotent, per-location `ProductStock`, writes `StockLedger` + `AuditLog`).
- Line totals computed by `Util/LineItemCalculator`; payment status by `Util/PaymentStatusResolver`.

**Frontend**
- Per feature, 5 layers: `Model → ApiService (Retrofit) → Repository → Bloc (Event/State) → View`, all instantiated + provided in `lib/main.dart` (`MultiBlocProvider`).
- Create screens follow the `AddWeightLessScreen` template: `GlobalScaffold` + `BlocConsumer` + a private `_XItemDialog` + `_submit()`.
- After adding/editing any Retrofit Api, run `build_runner` to regenerate `.g.dart`.
- Shared components: `TextInputField`, `DropDownInputField`, `PrimaryButton`, `SuccessSnackBar`/`WarningSnackBar`, `FileExportService`.

## Locked decisions (agreed 2026-07-12)

| Decision | Choice | Consequence |
|---|---|---|
| Item tax source | **Dropdown from `TaxRate` master** (`/api/tax-rates`), manual % fallback | Item tax field is a `TaxRateBloc`-backed dropdown |
| Profit calculation | **Add `SaleItem.costPriceAtSale` snapshot**, populate in `SaleService.createSale` | Migration + 1 service line; accurate profit on dashboard AND profit reports |
| Purchase Return stock | **New ledger path** (`StockMovementHelper` + `PURCHASE_RETURN` enum) | Do NOT copy SaleReturn's legacy `product.setStock()`; that path is tech-debt |
| Cart discount | **Manual now, `Coupon` wiring later** | Phase 1 adds manual cart discount only |

**Still open:** Audit scope (expose stock logs only vs. instrument all modules); Customer/Supplier modeling.

---

## PHASE 1 — POS discount + tax _(hard blocker · effort: M · FE-heavy)_

Item-level discount/tax is **already built and used** on the backend (`SaleItem`/`PurchaseItem` have `discountPercent/discountAmount/taxPercent/taxAmount/itemTotal`, computed by `LineItemCalculator`). Cart-level fields (`Sale.totalDiscountPercent/Amount`, `Coupon`) exist but are **dead**.

**Frontend (Sale, then mirror to Purchase)**
1. `_SaleItemDialog` (`AddSaleScreen.dart`): add item discount + tax-rate dropdown; mirror `LineItemCalculator` in the local `itemTotal`; include new keys in the `onSave` map.
2. `SaleModel.toApiJson()`: emit `discountPercent/discountAmount/taxPercent/taxAmount` per `saleItem` (backend binds them straight onto the entity).
3. Totals `Card`: subtotal / total discount / total tax / grand total; extend `_calculateTotalAmount()`.
4. Cart discount: controllers + field in totals card; add `totalDiscountPercent/totalDiscountAmount` to `SaleModel` top-level `toApiJson`.
5. Repeat for `AddPurchaseScreen` / `_PurchaseItemDialog` / `PurchaseModel` (no coupon on purchase).
6. Apply to `UpdateSaleScreen` / `UpdatePurchaseScreen`.

**Backend (cart-level wire-up only)**
7. Add `totalDiscountPercent/totalDiscountAmount` to `SaleDto`/`PurchaseDto`; set in create/update services; subtract from `totalAmount` (respect `PaymentStatusResolver`).

---

## PHASE 2 — Stock operations

### 2a. Stock Adjustment "Add" screen _(effort: S · FE only)_
All plumbing exists (`StockAdjustmentApi.addStockAdjustment` → `POST /stock-adjustment/add`; Bloc handles `CreateStockAdjustment`; `StockAdjustmentModel` ready). Build `AddStockAdjustmentScreen.dart` (copy `AddWeightLessScreen`): warehouse/outlet dropdowns, `adjustmentType` (INCREASE/DECREASE/CORRECTION), reason, item dialog, `_submit` → `CreateStockAdjustment`. Add route + "＋" button on `ViewStockAdjustmentScreen`.

### 2b. Stock Transfer end-to-end _(effort: M · BE + FE)_
Domain exists (`StockTransfer`/`StockTransferItem`, DTOs, repos); **no controller/service/screen**.
- Backend: `StockTransferService` (mirror `SaleReturnService`) + `StockTransferController` at `/stock-transfer`. Per item: `recordStockOut(...STOCK_TRANSFER_OUT, fromWarehouse)` + `recordStockIn(...STOCK_TRANSFER_IN, toOutlet)`. Auto-generate `reference`, validate availability.
- Frontend: new slice (Model/Api/Repo/Bloc/View) copying StockAdjustment; `AddStockTransferScreen` with from-warehouse + to-outlet dropdowns + item list. Wire in `main.dart`.
- Note: entity direction is fixed warehouse→outlet.

### 2c. Stock Ledger / History view _(effort: M · BE + FE)_
`StockLedger` is written on every movement but has **no read endpoint**.
- Backend: `StockLedgerController` (`/stock-ledger`) + service wrapping `StockLedgerRepository.findLatestByProductId`; add paged product/location/date-range query + `StockLedgerResponseDto`.
- Frontend: read-only screen copying `StockReportScreen`; show in/out/balance rows.

---

## PHASE 3 — Purchase Return end-to-end _(effort: M · BE + FE)_

Domain exists (`PurchaseReturn`/`PurchaseReturnItem`, DTOs, repo); **no controller/service/screen**. Mirror the SaleReturn module.
- Backend: `PurchaseReturnService` (copy `SaleReturnService`: permission check, reference uniqueness, load parent `Purchase`, per-item match `PurchaseItem`, validate `0 < qty ≤ purchasedQty`) + `PurchaseReturnController` at `/purchase-return`. **Move stock via the new ledger path** (`StockMovementHelper` + `PURCHASE_RETURN` enum, deduct direction).
- Frontend: copy the SaleReturn slice (Model json_serializable, Api `/purchase-return/*`, Repo, Bloc, `AddPurchaseReturnScreen`); wire in `main.dart`.
- Tech-debt note: `SaleReturnService` uses legacy `product.setStock()` — flag for later migration to the ledger.

---

## PHASE 4 — Product image on Add _(effort: S–M · FE + tiny BE)_

Plumbing exists: `image_picker` in pubspec; `ProductDetailScreen` already picks + uploads via `UploadProductImage` → `ProductApi.uploadImage` → `POST /product/{id}/image`. Only the Add screen lacks it.
- `AddProductScreen`: add image picker (copy `ProductDetailScreen` usage), hold the `File`.
- Two-step flow: create product → on success, get new id → dispatch `UploadProductImage(id, file)`.
- Backend tweak: `POST /product/add` currently returns `void`; change `ProductController.add` to return the created product/id so the FE can chain the upload. _(Recommended over looking up by `code`.)_

---

## PHASE 5 — Dashboard truth _(effort: M · BE-heavy)_

`DashboardService` hardcodes many fields. Fixes by ease:
- **Trivial** (repos exist + injected): `todayExpenses` → `ExpenseRepository.getTotalExpenseAmountByDateRange(today,today)`; `todayDeposits` → `DepositRepository.getTotalDepositAmountByDateRange(today,today)`.
- **Easy**: `lowStockCount` / `outOfStockCount` / `lowStockAlerts` from `ProductRepository.findByDeletedFalseAndStockLessThan` / `findByDeletedFalseAndStock(0)`.
- **New aggregation**: `monthlySales`/`monthlyPurchases` via existing `getTotalRevenueByDateRange(firstOfMonth, today)`; `totalSalesDue`/`totalPurchaseDue` via new `@Query` summing `(totalAmount − paidAmount)` where `paymentStatus != PAID`.
- **Profit** (per decision): add `SaleItem.costPriceAtSale`, populate in `SaleService.createSale`; compute `todayProfit`/`monthlyProfit = revenue − Σ(costPriceAtSale × qty)`. Also improves `ProfitLossReportService`.
- **Frontend**: extend `DashboardModel` + `HomeScreen` cards; wire the 4 Quick Actions buttons (currently `onTap: () {}`).

---

## PHASE 6 — Audit / Activity Log _(effort: S → L · BE + FE)_

`AuditLog` + `AuditLogService.logStockChange` exist (stock-only), no read endpoint.
- Backend: `AuditLogController` (`/audit-log`) with paged `/view` + filters; add repo query methods.
- **Decision pending**: expose existing stock logs only (**S**) vs. add generic `logChange(...)` to Sale/Purchase/Product/etc. for a true activity feed (**L**).
- Frontend: read-only list copying `NotificationsScreen`.

---

## PHASE 7 — Remaining backlog

**Tier A — cheap & high-value (do before launch)**
- Report period presets (Daily/Weekly/Monthly/Yearly): FE-only preset buttons over existing `startDate/endDate` endpoints. **S**
- Text search (Product/Customer/Supplier): backend `...Containing` `@Query` + `?search=`; FE search box. **S–M**
- Dead Stock report: query `StockLedger` for no movement in N days; add to stock report. **S–M**
- Deleted Records ("Trash") viewer: `restore*` already exists; add `findByDeletedTrue` endpoints + screen. **M**

**Tier B — moderate, defensible to defer**
- Invoice Settings (prefix/numbering/footer/terms) on `ShopSettings` + PDF. **M**
- Timezone setting on `ShopSettings`. **S**
- Login History: record on `POST /auth/login` + read endpoint + screen. **M**
- Physical Count / Opening Balance workflows (enums exist) via ledger. **M each**
- Real notifications (Low Stock / Due Reminder): `@EnableScheduling` + job generating `Notification` rows. **M**

**Tier C — larger, genuinely post-launch**
- Excel Export: add Apache POI (BE) generating `.xlsx` bytes, reuse `FileExportService`; generalize sales-only CSV. **M–L**
- Product Variants: new entity/relations; touches product + sale/purchase item selection. **L**
- Product Expiry (+ notifications): `expiryDate` on Product (single) or per-batch. **M–L**
- Backup/Restore: none exists. Manual export endpoint first; defer auto + restore. **M → L**

---

## Suggested sequencing

1. **Launch-critical:** Phase 1 → 2a → 4 → 5 → Tier A
2. **Fast-follow:** Phase 2b/2c → Phase 3 → Phase 6 → Tier B
3. **Post-launch:** Tier C

## Effort legend
S = small (hours) · M = medium (1–2 days) · L = large (multi-day)
