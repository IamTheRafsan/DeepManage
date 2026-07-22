# Phase 5 — Dashboard Truth

**Status:** Planning (no code changed yet)
**Backend root:** `/home/evan/Desktop/Evan/DIGITAL RANGERS FILES/Projects/DeepManage/DeepManage`
**Frontend root:** `/home/evan/Desktop/Evan/Flutter Apps/deep_manage_app`

---

## 1. Goal & Scope

Make `GET /dashboard/summary` return **real numbers for every field** instead of the current mix of real values and hardcoded zeros, add the missing profit/monthly/due metrics, and surface all of it on the Flutter Home screen. Also wire the four dead Quick Actions buttons.

In scope:
- Fill all stubbed `DashboardSummaryDto` fields (expenses, deposits, low/out-of-stock, dues, low-stock alerts).
- Add new fields: `todayProfit`, `monthlySales`, `monthlyProfit`.
- **Locked decision:** add `SaleItem.costPriceAtSale`, populate at sale time, and compute profit as `revenue − SUM(costPriceAtSale × quantity)`. This also improves `ProfitLossReportService`, which currently uses *purchases in the period* as "COGS" (wrong definition of COGS).
- Frontend: extend `DashboardModel` + `HomeDashboardData`, add stat cards, wire Quick Actions.

Out of scope: outlet-scoped dashboard filtering, trend charts data (`revenueTrend`/`expenseTrend` stay empty lists), recentSales/topProducts.

---

## 2. What Already Exists (real vs stubbed)

`DashboardService.getDashboardSummary()` (`src/main/java/com/digitalrangersbd/DeepManage/Service/DashboardService.java`) builds the DTO like this today:

| DTO field | Current status | Fix source |
|---|---|---|
| `todaySales` | **REAL** — `saleRepository.getTotalRevenueByDateRange(today, today)` | Keep (note: this is `SUM(si.price*si.quantity)`, pre-discount/tax; see §7) |
| `todaySalesCount` | **REAL** — `countByDeletedFalseAndSaleDateBetween(today, today)` | Keep |
| `todayPurchases` | **REAL** — `purchaseRepository.getTotalCostByDateRange(today, today)` | Keep |
| `todayPurchasesCount` | **REAL** — `countByDeletedFalseAndPurchaseDateBetween(today, today)` | Keep |
| `todayExpenses` | **STUB = 0.0** | EXISTING `ExpenseRepository.getTotalExpenseAmountByDateRange(today, today)` — trivial wire-up |
| `todayDeposits` | **STUB = 0.0** | EXISTING `DepositRepository.getTotalDepositAmountByDateRange(today, today)` — trivial wire-up |
| `totalProducts` | **REAL-ish** — `productRepository.count()` (includes soft-deleted rows) | Add `long countByDeletedFalse()` to `ProductRepository` |
| `lowStockCount` | **STUB = 0** | EXISTING `ProductRepository.findByDeletedFalseAndStockLessThan(Float)` (see §7 re per-product `minimumStockLevel`) |
| `outOfStockCount` | **STUB = 0** | EXISTING `ProductRepository.findByDeletedFalseAndStock(0f)` |
| `totalSalesDue` | **STUB = 0.0** | NEW `SaleRepository.getTotalSalesDue()` — `SUM(totalAmount − paidAmount)` where `paymentStatus <> PAID` |
| `totalPurchaseDue` | **STUB = 0.0** | NEW `PurchaseRepository.getTotalPurchaseDue()` — same shape |
| `lowStockAlerts` | **STUB = empty list** | Map low-stock `Product`s to existing `LowStockAlertDto` (productId, productName, productCode, currentStock, minimumStockLevel) |
| `todayProfit` | **MISSING** | NEW: `todaySales − SUM(costPriceAtSale × qty)` for today |
| `monthlySales` | **MISSING** | EXISTING `getTotalRevenueByDateRange(firstOfMonth, today)` |
| `monthlyProfit` | **MISSING** | NEW COGS query over month range |

Supporting facts verified in code:
- `Sale`/`Purchase` both have `totalAmount`, `paidAmount` (`BigDecimal`) and `paymentStatus` (`PaymentStatus` enum: `PAID, UNPAID, DUE`, defaults `PAID`).
- `Product` has `costPrice` (`BigDecimal(19,3)`), `stock` (`Float`), `minimumStockLevel` (`BigDecimal`, default 10), `reorderAlertEnabled`.
- `SaleItem` has `price, quantity(float), discount*, tax*, itemTotal` — **NO cost field**.
- `SaleService.createSale` loads the managed `Product` for each item (`productRepository.findById(...)`) before saving — the perfect point to snapshot cost.
- `spring.jpa.hibernate.ddl-auto=update` — Hibernate will auto-add the new column; no manual migration file needed (backfill is still manual, see §7).
- `ProfitLossReportService` computes "COGS" from purchase totals in the period — a cash-flow number, not true COGS. `costPriceAtSale` enables a correct gross profit later.
- `DashboardController` (`/dashboard/summary`) has no permission check even though `Permission.VIEW_DASHBOARD` exists — optional hardening, noted in §7.

Frontend today:
- `lib/View/HomeScreen/HomeScreen.dart` renders via `HomeScreenBloc` (NOT `DashboardBloc`, which also exists but is unused by HomeScreen). Stat cards: Today's Sales, Today's Expenses (always ৳0 today), Today's Profit (computed FE-side as `todaySales − todayExpenses` — wrong, ignores COGS), Sales Orders.
- `HomeScreenBloc._loadDashboard` maps `DashboardModel` → `HomeDashboardData`; derives `inStock = totalProducts − lowStockCount − outOfStockCount`.
- `DashboardModel` (`lib/Model/Dashboard/DashboardModel.dart`) already parses `totalSalesDue`/`totalPurchaseDue`/`lowStockAlerts` — those just need real backend values. It lacks `todayProfit`, `monthlySales`, `monthlyProfit`.
- Quick Actions: `_buildQuickActionsCard` defines New Sale / New Purchase / Add Product / Reports; `_buildActionButton` has `onTap: () {}` (line ~867) — all four dead.
- Target screens already exist: `lib/View/Sale/AddSaleScreen.dart`, `lib/View/Purchase/AddPurchaseScreen.dart`, `lib/View/Product/AddProductScreen.dart`, `lib/View/Reports/*.dart`.

---

## 3. Backend Changes (file-by-file)

### 3.1 `Entity/SaleItem.java`
Add the cost snapshot column:
```java
@Column(precision = 19, scale = 3)
private BigDecimal costPriceAtSale;
```
Nullable on purpose (historic rows). `ddl-auto=update` creates `sale_item.cost_price_at_sale` on next boot.

### 3.2 `Service/SaleService.java`
- `createSale(...)` — in the item loop, right after `item.setProduct(product)`:
  ```java
  item.setCostPriceAtSale(product.getCostPrice()); // snapshot; may be null
  ```
- `updateSale(...)` — same line in its item-rebuild loop (items are cleared and re-added, so the snapshot must be re-set; preserve incoming `costPriceAtSale` if the client sends one, else re-snapshot from `product.getCostPrice()`).

### 3.3 `Repository/SaleRepository.java` — NEW queries
```java
// Outstanding receivables
@Query("""
    SELECT COALESCE(SUM(s.totalAmount - s.paidAmount), 0)
    FROM Sale s
    WHERE s.deleted = false AND s.paymentStatus <> :paid
""")
BigDecimal getTotalSalesDue(@Param("paid") PaymentStatus paid); // call with PaymentStatus.PAID

// COGS from snapshot, falling back to current product cost for pre-migration rows
@Query("""
    SELECT COALESCE(SUM(COALESCE(si.costPriceAtSale, si.product.costPrice, 0) * si.quantity), 0)
    FROM Sale s JOIN s.saleItem si
    WHERE s.deleted = false AND s.saleDate BETWEEN :startDate AND :endDate
""")
BigDecimal getTotalCogsByDateRange(@Param("startDate") LocalDate startDate,
                                   @Param("endDate") LocalDate endDate);
```

### 3.4 `Repository/PurchaseRepository.java` — NEW query
```java
@Query("""
    SELECT COALESCE(SUM(p.totalAmount - p.paidAmount), 0)
    FROM Purchase p
    WHERE p.deleted = false AND p.paymentStatus <> :paid
""")
BigDecimal getTotalPurchaseDue(@Param("paid") PaymentStatus paid);
```

### 3.5 `Repository/ProductRepository.java` — NEW methods
```java
long countByDeletedFalse();

// Per-product threshold low-stock (preferred over the fixed-threshold finder)
@Query("""
    SELECT p FROM Product p
    WHERE p.deleted = false AND p.stock IS NOT NULL AND p.stock > 0
      AND p.stock < p.minimumStockLevel
""")
List<Product> findLowStockProducts();
```
(Existing `findByDeletedFalseAndStockLessThan(Float)` / `findByDeletedFalseAndStock(0f)` remain the fallback if the Float-vs-BigDecimal comparison misbehaves — see §7.)

### 3.6 `Dto/DashboardSummaryDto.java`
Add fields (keep `double` for consistency with the rest of the DTO):
```java
private double todayProfit;
private double monthlySales;
private double monthlyProfit;
```

### 3.7 `Service/DashboardService.java` — replace all stubs
```java
LocalDate today = LocalDate.now();
LocalDate monthStart = today.withDayOfMonth(1);

Double todayExpenses  = expenseRepository.getTotalExpenseAmountByDateRange(today, today);
Double todayDeposits  = depositRepository.getTotalDepositAmountByDateRange(today, today);

List<Product> lowStock  = productRepository.findLowStockProducts();
List<Product> outOfStock = productRepository.findByDeletedFalseAndStock(0f);

BigDecimal salesDue    = saleRepository.getTotalSalesDue(PaymentStatus.PAID);
BigDecimal purchaseDue = purchaseRepository.getTotalPurchaseDue(PaymentStatus.PAID);

Double monthlySales     = saleRepository.getTotalRevenueByDateRange(monthStart, today);
BigDecimal todayCogs    = saleRepository.getTotalCogsByDateRange(today, today);
BigDecimal monthlyCogs  = saleRepository.getTotalCogsByDateRange(monthStart, today);
// todayProfit = todaySales - todayCogs; monthlyProfit = monthlySales - monthlyCogs
```
Plus a private `toLowStockAlertDto(Product p)` mapper filling the existing `LowStockAlertDto` (`currentStock` = `BigDecimal.valueOf(p.getStock())`, `minimumStockLevel` = `p.getMinimumStockLevel()`), and switch `totalProducts` to `countByDeletedFalse()`. Null-guard every repository result exactly as the current code does.

### 3.8 `Controller/DashboardController.java`
No contract change (`GET /dashboard/summary` returns the enriched DTO). Optional: add `RoleAuthorization` + `Permission.VIEW_DASHBOARD` check with a `SecurityException → 403` branch matching `ProductController`'s pattern.

### 3.9 Backfill (one-time, optional but recommended)
```sql
UPDATE sale_item si
JOIN product p ON p.id = si.product_id
SET si.cost_price_at_sale = p.cost_price
WHERE si.cost_price_at_sale IS NULL;
```
Run after first deploy. Until run, the `COALESCE(..., si.product.costPrice, 0)` fallback keeps numbers sane.

### 3.10 `Service/ProfitLossReportService.java` (follow-up note, not this phase)
Once `costPriceAtSale` is populated, `totalCogs` here should switch from "sum of purchases in period" to `saleRepository.getTotalCogsByDateRange(...)`. Document only; do not change in Phase 5 unless trivial.

---

## 4. Frontend Changes (file-by-file)

### 4.1 `lib/Model/Dashboard/DashboardModel.dart`
Add `final double todayProfit; final double monthlySales; final double monthlyProfit;` + constructor params + `fromJson` entries with the same `(json['x'] ?? 0.0).toDouble()` null-safe pattern (backward compatible with old backends).

### 4.2 `lib/Bloc/HomeScreen/HomeScreenState.dart`
Extend `HomeDashboardData` with `todayProfit, monthlySales, monthlyProfit, salesDue, purchaseDue, todayDeposits` (all `double`).

### 4.3 `lib/Bloc/HomeScreen/HomeScreenBloc.dart`
In `_loadDashboard`: stop computing `netProfit: summary.todaySales - summary.todayExpenses`; pass `summary.todayProfit` and the new fields straight through. Keep the `inStock` clamp logic (now fed by real low/out-of-stock counts).

### 4.4 `lib/View/HomeScreen/HomeScreen.dart`
- `_buildStatsGrid` (~line 209): change "Today's Profit" card to `data.todayProfit`; add four cards — Monthly Sales (`data.monthlySales`), Monthly Profit (`data.monthlyProfit`), Sales Due (`data.salesDue`), Purchase Due (`data.purchaseDue`). Grid already adapts (`crossAxisCount` 2/3/4), so 8 tiles lay out fine.
- `_buildQuickActionsCard` / `_buildActionButton` (~lines 821–893): add a `VoidCallback onTap` parameter and wire:
  - New Sale → `Navigator.push(MaterialPageRoute(builder: (_) => const AddSaleScreen()))`
  - New Purchase → `AddPurchaseScreen()`
  - Add Product → `AddProductScreen()`
  - Reports → `ProfitLossReportScreen()` (or the reports entry already exposed via `GlobalScaffold`'s drawer)
  On return (`.then((_) => ...)`), re-dispatch `LoadHomeDashboard()` so the numbers refresh after creating a sale/purchase/product.
- Low-stock alerts: pie chart legend already shows counts; optionally list `summary.lowStockAlerts` (model support exists) — nice-to-have, not required for "truth".

### 4.5 Unused `lib/Bloc/Dashboard/*`
`DashboardBloc` duplicates `HomeScreenBloc` and is unused by HomeScreen. No change required; note for later cleanup.

---

## 5. Build Order

1. Backend: add `SaleItem.costPriceAtSale` + populate in `SaleService.createSale`/`updateSale`.
2. Backend: add repo queries — `SaleRepository.getTotalSalesDue` + `getTotalCogsByDateRange`, `PurchaseRepository.getTotalPurchaseDue`, `ProductRepository.countByDeletedFalse` + `findLowStockProducts`.
3. Backend: extend `DashboardSummaryDto` (todayProfit, monthlySales, monthlyProfit).
4. Backend: rewrite `DashboardService.getDashboardSummary()` to wire everything; boot app (Hibernate adds the column), run SQL backfill.
5. Frontend: extend `DashboardModel.fromJson`.
6. Frontend: extend `HomeDashboardData` + `HomeScreenBloc` mapping.
7. Frontend: HomeScreen stat cards + Quick Actions wiring.
8. End-to-end verification (§6).

---

## 6. Verification / Test Steps

1. Boot backend; confirm `sale_item.cost_price_at_sale` column exists (`DESCRIBE sale_item`).
2. Create a sale via API/app for a product with known `costPrice`; verify the new row's `cost_price_at_sale` equals the product's cost at that moment; then change the product's cost and confirm the old row is untouched.
3. `GET /dashboard/summary` with seeded data and assert:
   - `todayExpenses`/`todayDeposits` match sums of today's non-deleted expenses/deposits (`created_date = today`).
   - Create an `UNPAID` sale of 100 with `paidAmount` 40 → `totalSalesDue` increases by 60; same for purchase due.
   - Set one product `stock=0` and one `stock < minimumStockLevel` → counts = 1/1 and `lowStockAlerts` has the right product.
   - `todayProfit` = todaySales − Σ(costPriceAtSale × qty) for today's items; `monthlySales`/`monthlyProfit` cover 1st-of-month → today.
4. Soft-delete a sale → its revenue/COGS/due drop out of all figures.
5. Flutter: hot-restart, Home screen shows all 8 cards with real values; pull-to-refresh works; each Quick Action navigates and returning refreshes the dashboard.
6. Backward-compat: point FE at an un-upgraded backend — new model fields default to 0.0, no crash.

---

## 7. Risks / Edge Cases / Decisions

- **Cost snapshot backfill:** existing `sale_item` rows have NULL `costPriceAtSale`. Mitigations: (a) `COALESCE(si.costPriceAtSale, si.product.costPrice, 0)` in the COGS query, (b) the one-time SQL backfill. Historic profit is approximate (uses *current* product cost) — accept and note in release notes.
- **NULL `Product.costPrice`:** products created without cost → snapshot NULL → treated as 0 cost → profit overstated. Consider warning in UI or defaulting cost at product create.
- **BigDecimal/Double mixing:** repos return a mix (`Double` revenue, `BigDecimal` COGS/dues); DTO is `double`. Convert exactly once in `DashboardService` (`bd != null ? bd.doubleValue() : 0.0`); never do arithmetic across the two types in JPQL.
- **Revenue definition inconsistency (pre-existing):** `getTotalRevenueByDateRange` = `SUM(price*qty)` (ignores item discount/tax), while `Sale.totalAmount` includes them. `todaySales` vs `totalSalesDue` therefore use different bases. Locked plan keeps the existing revenue query for continuity; flag for a later "definitions" pass.
- **Float `stock` vs BigDecimal `minimumStockLevel`** in `findLowStockProducts` JPQL comparison — verify Hibernate 6 numeric promotion in an integration test; fallback is the existing `findByDeletedFalseAndStockLessThan(10f)` fixed threshold.
- **`updateSale` clears and re-adds items** — snapshot must be re-applied there or edited sales silently lose cost data.
- **Timezone:** `LocalDate.now()` is server-default TZ; "today" on the phone may differ. Accept for launch; note for multi-TZ deployments.
- **7 queries per dashboard call** (was 5) — fine at this scale; cache later if needed.
- **No permission check on `/dashboard/summary`** (pre-existing) — optional `VIEW_DASHBOARD` gate.

---

## 8. Definition of Done

- [ ] No hardcoded values remain in `DashboardService`; every `DashboardSummaryDto` field is backed by a query.
- [ ] `SaleItem.costPriceAtSale` exists, is populated on create AND update, backfill script written and run.
- [ ] New repo queries covered by at least one integration/service test each (dues, COGS, low/out-of-stock).
- [ ] `GET /dashboard/summary` returns `todayProfit`, `monthlySales`, `monthlyProfit` and correct values for all previously stubbed fields.
- [ ] Flutter Home shows Today's Sales/Expenses/Profit, Monthly Sales/Profit, Sales Due, Purchase Due, real stock pie; FE profit is no longer computed client-side.
- [ ] All four Quick Actions navigate to AddSaleScreen / AddPurchaseScreen / AddProductScreen / Reports and refresh on return.
- [ ] Old-backend compatibility verified (new FE fields default to 0).
