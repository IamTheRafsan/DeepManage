# Phase 2 — Stock Operations: Implementation Design

> Status: PLANNING (no source code modified)
> Date: 2026-07-15
> Backend root: `/home/evan/Desktop/Evan/DIGITAL RANGERS FILES/Projects/DeepManage/DeepManage`
> Frontend root: `/home/evan/Desktop/Evan/Flutter Apps/deep_manage_app`
> Backend package root: `src/main/java/com/digitalrangersbd/DeepManage` (abbreviated below as `BE/`)
> Frontend lib root: `lib/` (abbreviated below as `FE/`)

---

## 1. Goal & Scope

Phase 2 completes the three missing stock-operation surfaces:

| Part | Name | Backend work | Frontend work |
|------|------|-------------|---------------|
| 2a | Stock Adjustment — Add screen | **None** (controller/service/DTO all exist) | One new screen: `AddStockAdjustmentScreen.dart` + drawer entry |
| 2b | Stock Transfer — end-to-end | New `StockTransferService` + `StockTransferController` (entities, DTOs, repos already exist) | Entire new slice: Model, Api, Repository, Bloc, View (list/detail/add), main.dart wiring |
| 2c | Stock Ledger / History view | New `StockLedgerController` + `StockLedgerService` + repo query + `StockLedgerResponseDto` | One new read-only report-style screen + slice |

Out of scope: purchase returns, physical counts, opening balances, batch transfers UI, editing ledger entries (ledger is append-only by design).

---

## 2. What Already Exists

### Backend (all verified by reading the source)

- **`BE/Controller/StockAdjustmentController.java`** — full CRUD at `/stock-adjustment/{add,view,view/{id},update/{id},delete/{id}}`, wraps `StockAdjustmentService`. Nothing to add for 2a.
- **`BE/Service/StockAdjustmentService.java`** — create/view/update/delete with `RoleAuthorization.has*StockAdjustmentPermission` checks. `adjustmentType` is `Enum/StockAdjustmentStatus` = `INCREASE | DECREASE | CORRECTION`.
- **`BE/Entity/StockTransfer.java`** — `id`, unique `reference`, `fromWarehouse` (ManyToOne Warehouse), `toOutlet` (ManyToOne Outlet), `transferDate`, `reason`, `transferredBy` (User), `items` (OneToMany `StockTransferItem`, cascade ALL, orphanRemoval). Extends `BaseEntity` (soft-delete fields, created/updated audit columns).
- **`BE/Entity/StockTransferItem.java`** — `stockTransfer` back-ref, `product`, `quantity BigDecimal(19,3)`.
- **`BE/Dto/`** — `StockTransferDto` (reference, fromWarehouseId, toOutletId, transferDate, reason, transferredBy:String, items), `StockTransferItemDto` (productId, quantity), `StockTransferResponseDto` (+names, itemResponse list), `StockTransferItemResponseDto`, `StockTransferUpdateDto` (same shape as create DTO). **All exist, none used yet.**
- **`BE/Repository/StockTransferRepository.java`** — `existsByReference`, `existsByReferenceAndIdNot`, `findByDeletedFalse`. **`BE/Repository/StockTransferBatchRepository.java`** — grouped transferred-in/out sums (used by stock report; not needed by the new service but must stay consistent).
- **`BE/Service/StockManagementService.java`** — `recordStockMovement(StockMovementRequest)`: idempotency check (`IdempotencyRepository`), validation, pessimistic-lock `ProductStock` fetch (`findByProductAndWarehouseAndOutletForUpdate`), negative-stock guard (`InsufficientStockException` unless `allowNegative`), ledger entry creation with generated reference `TYPE-epochMillis-uuid8`, optimistic-lock retry (3x), idempotency record, audit log.
- **`BE/Util/StockMovementHelper.java`** — static `recordStockIn/recordStockOut/reverseStockIn/reverseStockOut(stockService, productId, warehouseId, outletId, quantity, type, sourceReference, reason, idempotencySuffix)`. Idempotency key = `TYPE-DIRECTION-sourceReference-productId-suffix`. Already used by `PurchaseService` and `SaleService`.
- **`BE/Enum/StockTransactionType.java`** — includes `STOCK_TRANSFER_IN` and `STOCK_TRANSFER_OUT`.
- **`BE/Entity/StockLedger.java`** — unique `reference`, `product`, `warehouse`, `outlet`, `transactionType` (STRING enum), `quantityIn/quantityOut/balanceAfter BigDecimal(19,3)`, `sourceReference`, `reason`, `transactionDate/Time`. Written by every movement; **no read controller exists**.
- **`BE/Repository/StockLedgerRepository.java`** — only `calculateBalanceForLocation` and `findLatestByProductId`. No paged/filtered query.
- **`BE/Entity/ProductStock.java`** — unique `(product_id, warehouse_id, outlet_id)`, `currentStock`, `@Version` optimistic lock.
- **`BE/Controller/StockReportController.java`** — the paged-controller template: `Page<Dto>` + `@PageableDefault` + optional `@RequestParam` filters.
- **`BE/Authorization/RoleAuthorization.java`** — has `hasCreate/View/Update/DeleteStockAdjustmentPermission`. **No transfer/ledger-specific methods**; `Enum/Permission.java` has generic `VIEW_STOCK / CREATE_STOCK / UPDATE_STOCK / DELETE_STOCK` and `VIEW_STOCK_REPORT` (decision in §8).
- **`BE/Controller/SaleReturnController.java` + `Service/SaleReturnService.java`** — the mirror pattern for new controller/service pairs: constructor injection, `@RequestMapping("/kebab-case")`, `/add /view /view/{id} /update/{id} /delete/{id}`, controller returns raw DTOs (no ResponseEntity wrapping — exceptions flow to `GlobalExceptionHandler`), service does `UserContext.getUserId()` + permission check, `mapToResponseDto` private mapper, soft delete via `deleted` flag.

### Frontend (all verified)

- **StockAdjustment slice is complete except the Add screen**:
  - `FE/Model/StockAdjustment/StockAdjustmentModel.dart` — `toApiJson()` already emits `{reference, warehouse:int, outlet:int, reason, adjustmentType, stockItems:[{product:{id}, quantity, type}]}` matching `StockAdjustmentDto`.
  - `FE/ApiService/StockAdjustmentApi/StockAdjustmentApi.dart` — `@POST("/stock-adjustment/add")` etc. (`.g.dart` already generated).
  - `FE/Repository/StockAdjustmentRepository.dart` — `addStockAdjustment(model)` calls `toApiJson()`.
  - `FE/Bloc/StockAdjustment/` — `CreateStockAdjustment(StockAdjustmentModel)` event → `StockAdjustmentCreated` state already handled.
  - `FE/View/StockAdjustment/` — has `ViewStockAdjustmentScreen.dart` and `StockAdjustmentDetailScreen.dart`; **no Add screen**, and the drawer (`GlobalScaffold.dart` ~line 838) only has a "View Stock Adjustments" entry.
- **`FE/View/WeightLess/AddWeightLessScreen.dart`** — the create-screen template: `GlobalScaffold` + `BlocConsumer` listener for Created/Error, dropdown pickers via sibling blocs, item list managed as `List<Map<String,dynamic>>`, `_itemCard` with edit/delete, private `_ItemDialog` StatefulWidget with `onSave` callback, `_submit()` with `WarningSnackBar` validation, `SuccessSnackBar` + `Navigator.pop` on success.
- **`FE/View/Reports/StockReportScreen.dart`** — the read-only report template: filter card (Warehouse/Outlet/Category/Status dropdowns fed by existing blocs), infinite scroll (`ScrollController` + `page/size`), `BlocConsumer` accumulating pages.
- **`FE/main.dart`** — wiring pattern: instantiate `XApi(dio)` → `XRepository(xApi: ...)` → `BlocProvider(create: (_) => XBloc(xRepository: ...))` inside `MultiBlocProvider`.
- **`FE/Model/PaginatedResponse.dart`** — generic Spring `Page` deserializer (content/totalPages/last/...).
- **No StockTransfer or StockLedger frontend code exists at all** (no Model/Api/Repo/Bloc/View).
- pubspec: `retrofit ^4.9.2`, `retrofit_generator ^10.2.6`, `build_runner ^2.5.4` — new `@RestApi` classes need one `build_runner` run.

---

## 3. Part 2a — Stock Adjustment Add Screen (frontend only)

### 3.1 Backend changes

**None.** `/stock-adjustment/add` accepts `StockAdjustmentDto`; the FE model's `toApiJson()` already matches it. Note the DTO's `@NotNull` fields: `reference`, `stockItems`, `adjustedBy`, `reason`, `adjustmentType` — the screen must send all of them. `toApiJson()` currently does **not** include `adjustedBy`; see decision D-1 in §8 (add it to the JSON map at submit time via the repository call or extend `toApiJson()` — preferred: add optional `adjustedById` param handling in the model, keeping the model the single serializer).

### 3.2 New file: `FE/View/StockAdjustment/AddStockAdjustmentScreen.dart`

Copy the structure of `AddWeightLessScreen.dart` verbatim and adapt:

- **Class**: `AddStockAdjustmentScreen` (StatefulWidget), `GlobalScaffold(title: "Add Stock Adjustment")`.
- **State fields**:
  - `_referenceController` (TextEditingController) — user-entered reference like `AddSaleReturnScreen` (line 133) does.
  - `_reasonController`.
  - `String? _selectedWarehouseId`, `String? _selectedOutletId` — populated from `WarehouseBloc`/`OutletBloc` (`LoadWarehouse(showDeleted:false)`, `LoadOutlet(showDeleted:false)` in `initState`, same as `StockReportScreen`).
  - `String _adjustmentType = 'INCREASE'` — `DropDownInputField<String>` with items `INCREASE / DECREASE / CORRECTION` (mirrors `StockAdjustmentStatus`).
  - `List<Map<String,dynamic>> _stockItems` — each `{productId, productName, productCode, quantity, type}`.
  - `_currentUserId` loaded from `SharedPreferences` (`prefs.getString('userId')`), exactly as `AddWeightLessScreen._loadUser()`.
- **Layout (top to bottom)**: Reference* → Warehouse dropdown → Outlet dropdown → Adjustment Type dropdown* → Reason* (multiline) → "Adjustment Items" header with `+` IconButton → item cards → totals card (item count, total quantity) → `PrimaryButton("Save Adjustment")`.
- **Item dialog** (`_StockAdjustmentItemDialog`, private StatefulWidget like `_WeightLessItemDialog`): product dropdown fed by `ProductBloc` (`LoadProducts` in parent `initState`), quantity `TextInputField` (numeric), per-item `type` dropdown defaulting to the screen-level `_adjustmentType`. Validate quantity > 0.
- **Submit** (`_submit()`): validate reference non-empty, at least warehouse **or** outlet selected, reason non-empty, `_stockItems.isNotEmpty`, `_currentUserId` non-empty; then build `StockAdjustmentModel(...)` and dispatch `context.read<StockAdjustmentBloc>().add(CreateStockAdjustment(model))`.
- **BlocConsumer listener**: `StockAdjustmentCreated` → `SuccessSnackBar` + `Navigator.pop(context)`; `StockAdjustmentError` → `WarningSnackBar` + clear `_isLoading`.

### 3.3 Route / drawer entry

`FE/Component/GlobalScaffold/GlobalScaffold.dart` (~line 838, "Stock Adjustment" `DrawerExpansionTile`): add a second `DrawerSubMenuItem` — `icon: Icons.add_box_outlined, title: "Add Stock Adjustment"` → `Navigator.push(... AddStockAdjustmentScreen())`, mirroring the "Add Weight Less" entry at line 697. Add the import at the top.

### 3.4 "+" button on the list screen

`FE/View/StockAdjustment/ViewStockAdjustmentScreen.dart`: pass `actions: [IconButton(icon: Icon(Icons.add), onPressed: ...push AddStockAdjustmentScreen then re-dispatch LoadStockAdjustments...)]` to `GlobalScaffold` (it already accepts `actions`, line 63 of GlobalScaffold).

No new Bloc/Api/Repo/model code and **no build_runner run** needed for 2a.

---

## 4. Part 2b — Stock Transfer End-to-End

Direction is fixed **warehouse → outlet** (entity shape enforces this: `fromWarehouse`/`toOutlet`).

### 4.1 Backend — new `BE/Service/StockTransferService.java`

Mirror `SaleReturnService` (constructor injection, `@Service @Transactional`, `UserContext` + `RoleAuthorization`, private `mapToResponseDto`). Dependencies: `StockTransferRepository`, `WarehouseRepository`, `OutletRepository`, `ProductRepository`, `UserRepository`, `StockManagementService`, `RoleAuthorization`.

Methods:

1. **`StockTransferResponseDto createStockTransfer(StockTransferDto dto)`**
   - Permission: `roleAuthorization.hasPermission(userId, Permission.CREATE_STOCK)` (see D-2).
   - Validate: `reference` non-blank + `existsByReference` uniqueness; `fromWarehouseId` and `toOutletId` both required and must resolve (`findById` orElseThrow); `items` non-empty; each item quantity `> 0` (`BigDecimal.compareTo`).
   - Build entity: reference, fromWarehouse, toOutlet, `transferDate` (dto or `LocalDate.now()`), reason, `transferredBy` = `userRepository.findById(dto.getTransferredBy() != null ? dto.getTransferredBy() : userId)`, audit fields (`Created_date/time`, `created_by_id`) as in SaleReturnService lines 64–68.
   - Add each `StockTransferItem` (set back-reference), then `stockTransferRepository.save(stockTransfer)` **first** so the reference is committed within the tx.
   - **Move stock — for every item, inside the same transaction**:
     ```java
     StockMovementHelper.recordStockOut(stockManagementService,
         item.getProduct().getId(), transfer.getFromWarehouse().getId(), null,
         item.getQuantity(), StockTransactionType.STOCK_TRANSFER_OUT,
         transfer.getReference(), "Stock transfer to outlet " + outlet.getName(),
         String.valueOf(item.getId()));   // or item index if id not yet assigned — save() first assigns ids
     StockMovementHelper.recordStockIn(stockManagementService,
         item.getProduct().getId(), null, transfer.getToOutlet().getId(),
         item.getQuantity(), StockTransactionType.STOCK_TRANSFER_IN,
         transfer.getReference(), "Stock transfer from warehouse " + warehouse.getName(),
         String.valueOf(item.getId()));
     ```
     `recordStockOut` runs **first** so the negative-stock guard (`allowNegative=false` → `InsufficientStockException`) aborts the whole transfer before any IN is written. Both calls join the caller's `@Transactional` context (`recordStockMovement` is default `REQUIRED`), so any failure rolls back the transfer row and all ledger rows atomically (see §8 R-3).
   - Return `mapToResponseDto(saved)`.

2. **`List<StockTransferResponseDto> getAllStockTransfers()`** — permission `VIEW_STOCK`; `findByDeletedFalse()` → map.

3. **`StockTransferResponseDto getStockTransferById(Long id)`** — `findById` orElseThrow → map.

4. **`StockTransferResponseDto updateStockTransfer(Long id, StockTransferUpdateDto dto)`** — permission `UPDATE_STOCK`. **Scope-limited update (D-3)**: only metadata (`transferDate`, `reason`, `reference` with `existsByReferenceAndIdNot` check). Changing warehouses/outlets/items would require full reversal + re-application of movements; Phase 2 explicitly **rejects** item/location changes (`throw new InvalidStockOperationException("Delete and recreate the transfer to change items or locations")` when `dto.getItems() != null` or location ids differ). Set `Updated_date/time`, `updated_by_id`.

5. **`StockTransfer deleteStockTransfer(Long id)`** — permission `DELETE_STOCK`. Soft delete (`setDeleted(true)`, `deletedById/Date/Time` as SaleReturnService lines 253–257) **plus stock reversal** so ProductStock/Ledger stay truthful:
   ```java
   for (StockTransferItem item : transfer.getItems()) {
       StockMovementHelper.reverseStockIn(stockService, productId, null, toOutletId,
           qty, StockTransactionType.STOCK_TRANSFER_IN, reference, "Transfer deleted", itemId);
       StockMovementHelper.reverseStockOut(stockService, productId, fromWarehouseId, null,
           qty, StockTransactionType.STOCK_TRANSFER_OUT, reference, "Transfer deleted", itemId);
   }
   ```
   Reverse the outlet IN **before** re-adding warehouse stock so the negative guard catches outlets that already sold the transferred goods (see §8 R-4). The helper appends `-REV` to the idempotency suffix, so deletion is itself idempotent-safe.

6. **`mapToResponseDto(StockTransfer)`** — fill `StockTransferResponseDto`: ids + `fromWarehouseName`, `toOutletName`, `transferredById/Name` (`user.getFirstName() + " " + user.getLastName()` pattern from SaleReturnService mapper), item list with `productName`/`productCode`.

**Reference generation**: the client supplies `reference` (consistent with SaleReturn/StockAdjustment). Server-side fallback if blank: `"TRF-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0,8)` (same shape as `StockManagementService.generateReference`). Ledger rows get their own auto reference; the transfer's reference lands in `sourceReference` — this is the join key for 2c drill-down.

### 4.2 Backend — new `BE/Controller/StockTransferController.java`

Exact mirror of `SaleReturnController`:

```java
@RestController
@RequestMapping("/stock-transfer")
public class StockTransferController {
    // constructor-injected StockTransferService

    @PostMapping("/add")            StockTransferResponseDto create(@RequestBody StockTransferDto dto)
    @GetMapping("/view")            List<StockTransferResponseDto> getAll()
    @GetMapping("/view/{id}")       StockTransferResponseDto getById(@PathVariable Long id)
    @PutMapping("/update/{id}")     StockTransferResponseDto update(@PathVariable Long id, @RequestBody StockTransferUpdateDto dto)
    @DeleteMapping("/delete/{id}")  StockTransfer delete(@PathVariable Long id)
}
```

Raw DTO returns; `SecurityException`/`RuntimeException`/`InsufficientStockException` propagate to `GlobalExceptionHandler`. No new DTOs or repository methods are required for 2b backend.

### 4.3 Frontend — new slice (7 new files + 2 edits)

1. **`FE/Model/StockTransfer/StockTransferModel.dart`** — mirrors `StockAdjustmentModel` style (manual `fromJson`/`toApiJson`, all ids as `String`):
   - Fields: `id, reference, fromWarehouseId, fromWarehouseName?, toOutletId, toOutletName?, transferDate?, reason?, transferredById?, transferredByName?, List<Map<String,dynamic>> items` (each `{id, productId, productName, productCode, quantity:double}`).
   - `fromJson` reads the **flat** `StockTransferResponseDto` shape (`fromWarehouseId`, `fromWarehouseName`, `items:[{productId, productName, productCode, quantity}]`) — note this differs from StockAdjustment which deserializes nested entities.
   - `toApiJson()` → `{reference, fromWarehouseId:int, toOutletId:int, transferDate:'yyyy-MM-dd', reason, transferredBy, items:[{productId:int, quantity:double}]}` matching `StockTransferDto`.

2. **`FE/ApiService/StockTransferApi/StockTransferApi.dart`** — retrofit interface mirroring `StockAdjustmentApi`:
   ```dart
   @POST("/stock-transfer/add")        Future<dynamic> addStockTransfer(@Body() Map<String,dynamic> data);
   @GET("/stock-transfer/view")        Future<dynamic> getStockTransfers();
   @GET("/stock-transfer/view/{id}")   Future<dynamic> getStockTransferById(@Path("id") String id);
   @PUT("/stock-transfer/update/{id}") Future<dynamic> updateStockTransfer(@Path("id") String id, @Body() Map<String,dynamic> data);
   @DELETE("/stock-transfer/delete/{id}") Future<void> deleteStockTransfer(@Path("id") String id);
   ```
   Use `Future<dynamic>` + repository-side `fromJson` (avoids needing json_serializable on the model). Generates `StockTransferApi.g.dart` via build_runner.

3. **`FE/Repository/StockTransferRepository.dart`** — `addStockTransfer(model)` (calls `toApiJson`), `getAllStockTransfers()` (maps `List` response → `List<StockTransferModel>`; endpoint is non-paged `List`, so **no** `PaginatedResponse` here, unlike StockAdjustment), `getStockTransferById`, `updateStockTransfer`, `deleteStockTransfer`.

4. **`FE/Bloc/StockTransfer/StockTransferEvent.dart`** — `LoadStockTransfers`, `LoadStockTransferById(id)`, `CreateStockTransfer(StockTransferModel)`, `UpdateStockTransfer(id, model)`, `DeleteStockTransfer(id)` (copy StockAdjustmentEvent).

5. **`FE/Bloc/StockTransfer/StockTransferState.dart`** — `Initial/Loading/Loaded(list)/LoadedSingle(model)/Created/Updated/Deleted/Error(message)`.

6. **`FE/Bloc/StockTransfer/StockTransferBloc.dart`** — copy `StockAdjustmentBloc` handler-per-event structure against the new repository.

7. **`FE/View/StockTransfer/`** — three screens:
   - `ViewStockTransferScreen.dart` — copy `ViewStockAdjustmentScreen` (ViewCard list/grid, RefreshIndicator, empty/error states); card shows `reference`, `fromWarehouseName → toOutletName`, item count, `transferDate`; `actions` "+" button → Add screen.
   - `StockTransferDetailScreen.dart` — copy `StockAdjustmentDetailScreen`: dispatch `LoadStockTransferById`, show header fields + item table + delete button (confirm dialog → `DeleteStockTransfer` → pop on `StockTransferDeleted`).
   - **`AddStockTransferScreen.dart`** — copy `AddWeightLessScreen` structure. Fields top-to-bottom:
     1. `Reference *` — TextInputField.
     2. `From Warehouse *` — `DropDownInputField<String>` fed by `WarehouseBloc` (`LoadWarehouse(showDeleted:false)` in initState).
     3. `To Outlet *` — `DropDownInputField<String>` fed by `OutletBloc`.
     4. `Transfer Date` — date picker row defaulting to today (format `yyyy-MM-dd`).
     5. `Reason *` — multiline TextInputField.
     6. `Transfer Items` header + `+` IconButton → private `_StockTransferItemDialog` (product dropdown from `ProductBloc` + quantity input; validate qty > 0; prevent duplicate product in the list).
     7. Item cards with edit/delete (reuse `_itemCard` pattern).
     8. Totals card (item count / total qty).
     9. `PrimaryButton("Create Transfer")` → validate reference/warehouse/outlet/reason/items → build model (`transferredBy` = `_currentUserId` from SharedPreferences) → `CreateStockTransfer`.
     - Listener: `StockTransferCreated` → SuccessSnackBar + pop; `StockTransferError` → WarningSnackBar (backend `InsufficientStockException` message surfaces here — show it verbatim so users see "Insufficient stock for product ...").

8. **Edit `FE/main.dart`** — add in the established order: import block; `final stockTransferApi = StockTransferApi(dio);`; `final stockTransferRepository = StockTransferRepository(stockTransferApi: stockTransferApi);`; `BlocProvider(create: (_) => StockTransferBloc(stockTransferRepository: stockTransferRepository))`.

9. **Edit `FE/Component/GlobalScaffold/GlobalScaffold.dart`** — new `DrawerExpansionTile` "Stock Transfer" (icon `Icons.swap_horiz_rounded`) after the Stock Adjustment tile, with "View Stock Transfers" and "Add Stock Transfer" sub-items.

10. **Codegen**: `flutter pub run build_runner build --delete-conflicting-outputs` (required for `StockTransferApi.g.dart`, and `StockLedgerApi.g.dart` from 2c — run once after both are written).

---

## 5. Part 2c — Stock Ledger / History View

### 5.1 Backend

1. **New `BE/Dto/StockLedgerResponseDto.java`** — Lombok `@Getter @Setter @NoArgsConstructor`:
   `Long id; String reference; Long productId; String productName; String productCode; Long warehouseId; String warehouseName; Long outletId; String outletName; String transactionType; BigDecimal quantityIn; BigDecimal quantityOut; BigDecimal balanceAfter; String sourceReference; String reason; LocalDate transactionDate; LocalTime transactionTime;`

2. **Extend `BE/Repository/StockLedgerRepository.java`** — one paged, filtered query (same optional-param idiom already used in `calculateBalanceForLocation`):
   ```java
   @Query("""
       SELECT sl FROM StockLedger sl
       WHERE (:productId IS NULL OR sl.product.id = :productId)
       AND (:warehouseId IS NULL OR sl.warehouse.id = :warehouseId)
       AND (:outletId IS NULL OR sl.outlet.id = :outletId)
       AND (:transactionType IS NULL OR sl.transactionType = :transactionType)
       AND (:fromDate IS NULL OR sl.transactionDate >= :fromDate)
       AND (:toDate IS NULL OR sl.transactionDate <= :toDate)
       AND (:sourceReference IS NULL OR sl.sourceReference = :sourceReference)
       ORDER BY sl.transactionDate DESC, sl.transactionTime DESC, sl.id DESC
       """)
   Page<StockLedger> findFiltered(@Param("productId") Long productId,
                                  @Param("warehouseId") Long warehouseId,
                                  @Param("outletId") Long outletId,
                                  @Param("transactionType") StockTransactionType transactionType,
                                  @Param("fromDate") LocalDate fromDate,
                                  @Param("toDate") LocalDate toDate,
                                  @Param("sourceReference") String sourceReference,
                                  Pageable pageable);
   ```
   (Keep the explicit ORDER BY rather than Pageable sort so timeline order is stable; pass an unsorted Pageable from the service.)

3. **New `BE/Service/StockLedgerService.java`** — read-only:
   - `Page<StockLedgerResponseDto> getLedger(Long productId, Long warehouseId, Long outletId, String transactionType, LocalDate fromDate, LocalDate toDate, String sourceReference, Pageable pageable)`
   - Permission: `roleAuthorization.hasPermission(userId, Permission.VIEW_STOCK_REPORT)` (read-only report semantics; D-2).
   - Parse `transactionType` via `StockTransactionType.valueOf` inside try/catch → `InvalidStockOperationException("Unknown transaction type")` on bad input.
   - `repository.findFiltered(...).map(this::mapToDto)` — mapper copies scalar fields and null-safe product/warehouse/outlet names (entities are LAZY; mapping inside `@Transactional(readOnly = true)` service method).
   - Optional convenience: `List<StockLedgerResponseDto> getLedgerBySourceReference(String ref)` for the transfer/adjustment detail drill-down.

4. **New `BE/Controller/StockLedgerController.java`** — read endpoints only (no add/update/delete: ledger is append-only, written exclusively by `StockManagementService`). Follows `StockReportController`'s paged style while keeping the `/view` naming convention:
   ```java
   @RestController
   @RequestMapping("/stock-ledger")
   public class StockLedgerController {
       @GetMapping("/view")
       Page<StockLedgerResponseDto> getLedger(
           @RequestParam(required=false) Long productId,
           @RequestParam(required=false) Long warehouseId,
           @RequestParam(required=false) Long outletId,
           @RequestParam(required=false) String transactionType,
           @RequestParam(required=false) @DateTimeFormat(iso = ISO.DATE) LocalDate fromDate,
           @RequestParam(required=false) @DateTimeFormat(iso = ISO.DATE) LocalDate toDate,
           @RequestParam(required=false) String sourceReference,
           @PageableDefault(size = 20) Pageable pageable)

       @GetMapping("/view/{id}")
       StockLedgerResponseDto getById(@PathVariable Long id)
   }
   ```

### 5.2 Frontend — read-only slice (copying StockReportScreen)

1. **`FE/Model/StockLedger/StockLedgerModel.dart`** — manual `fromJson` of `StockLedgerResponseDto` (id/reference/productName/productCode/warehouseName/outletName/transactionType/quantityIn/quantityOut/balanceAfter/sourceReference/reason/transactionDate/transactionTime as String/double).
2. **`FE/ApiService/StockLedgerApi/StockLedgerApi.dart`** — retrofit:
   ```dart
   @GET("/stock-ledger/view")
   Future<dynamic> getStockLedger({
     @Query("productId") int? productId,
     @Query("warehouseId") int? warehouseId,
     @Query("outletId") int? outletId,
     @Query("transactionType") String? transactionType,
     @Query("fromDate") String? fromDate,
     @Query("toDate") String? toDate,
     @Query("sourceReference") String? sourceReference,
     @Query("page") int page = 0,
     @Query("size") int size = 20,
   });
   ```
3. **`FE/Repository/StockLedgerRepository.dart`** — `getStockLedger(...)` returning `PaginatedResponse<StockLedgerModel>` via the existing `PaginatedResponse.fromJson`.
4. **`FE/Bloc/StockLedger/`** — `LoadStockLedger(filters..., page, size, isLoadingMore)` event; `StockLedgerLoading/Loaded(page, hasMore, isLoadingMore)/Error` states; bloc mirrors `StockReportBloc`.
5. **`FE/View/Reports/StockLedgerScreen.dart`** — copy `StockReportScreen.dart` wholesale:
   - Filter card: Product dropdown (`ProductBloc`), Warehouse (`WarehouseBloc`), Outlet (`OutletBloc`), Transaction Type dropdown (static list of the 12 `StockTransactionType` names), From/To date pickers, Apply + Clear buttons.
   - Infinite-scroll list of ledger rows; each row card shows: transactionType chip (green for IN qty > 0, red for OUT), product name/code, `+qtyIn / -qtyOut`, `balanceAfter`, warehouse/outlet name, `sourceReference`, date+time. Strictly read-only — no FAB, no edit/delete.
6. **Wiring**: `main.dart` (api → repo → BlocProvider) and a "Stock Ledger" `DrawerSubMenuItem` under the existing "Reports" section of `GlobalScaffold.dart` (next to "Stock Reports", ~line 184). Optionally, `StockTransferDetailScreen` and `StockAdjustmentDetailScreen` link to this screen pre-filtered by `sourceReference`.
7. Included in the single `build_runner` run from 4.3 step 10.

---

## 6. Build Order

1. **2a FE**: `AddStockAdjustmentScreen.dart` → GlobalScaffold drawer entry → `ViewStockAdjustmentScreen` "+" action → (if D-1 accepted) `adjustedBy` in `StockAdjustmentModel.toApiJson()`. Test against the already-running backend.
2. **2b BE**: `StockTransferService` (create + view + viewById first) → `StockTransferController` → manual API test (§7) → add update/delete with reversal.
3. **2c BE**: `StockLedgerResponseDto` → `StockLedgerRepository.findFiltered` → `StockLedgerService` → `StockLedgerController` → manual API test (transfer from step 2 produces visible ledger rows).
4. **2b FE**: Model → Api → Repository → Bloc (event/state/bloc) → `build_runner` (also generates 2c api if written) → main.dart wiring → ViewStockTransferScreen → AddStockTransferScreen → StockTransferDetailScreen → drawer entries.
5. **2c FE**: Model → Api → Repository → Bloc → StockLedgerScreen → main.dart + drawer wiring.
6. Cross-links (optional polish): detail screens → ledger drill-down by `sourceReference`.

Rationale: 2a ships value with zero backend risk; 2b backend before any transfer FE; 2c backend right after 2b backend so ledger rows created by transfer testing are immediately inspectable; single build_runner pass after both new Api files exist.

---

## 7. Verification / Test Steps

**Backend (curl/Postman with a JWT for an admin user):**
1. `POST /stock-adjustment/add` with the exact JSON `AddStockAdjustmentScreen` will send → 201, row visible in `GET /stock-adjustment/view`.
2. Seed: ensure a warehouse-scoped `ProductStock` exists (e.g., via an existing purchase) with known `currentStock`.
3. `POST /stock-transfer/add` `{reference:"TRF-TEST-1", fromWarehouseId, toOutletId, items:[{productId, quantity: 5}]}` →
   - response DTO echoes names + items;
   - `product_stock` warehouse row decreased by 5, outlet row created/increased by 5;
   - **two** `stock_ledger` rows with `sourceReference = "TRF-TEST-1"`: `STOCK_TRANSFER_OUT` (warehouse, balanceAfter correct) and `STOCK_TRANSFER_IN` (outlet);
   - two `idempotency_record` rows.
4. Re-POST the same movement scenario (simulated retry): create with same reference → 4xx "reference already exists" (repo-level guard); a hypothetical duplicate movement with the same idempotency key → `DuplicateTransactionException`.
5. Over-transfer: quantity > warehouse stock → error containing "Insufficient stock"; verify **no** transfer row, **no** ledger rows, **no** ProductStock change (transaction rollback — R-3).
6. `PUT /stock-transfer/update/{id}` reason/date change → 200; attempt to change items → 4xx with the "delete and recreate" message.
7. `DELETE /stock-transfer/delete/{id}` → transfer soft-deleted, stock restored to pre-transfer values, 4 total ledger rows (2 original + 2 `-REV` reversals). Delete again → duplicate-idempotency error (proves reversal can't double-apply).
8. `GET /stock-ledger/view?productId=X&size=5` → newest-first page; filter combos (`transactionType=STOCK_TRANSFER_OUT`, `fromDate/toDate`, `sourceReference=TRF-TEST-1` returning exactly the 2 rows); `page=1` returns next page with correct `last` flag.
9. Permission negative test: user without stock permissions → 403 on all new endpoints.

**Frontend (run app against local backend):**
10. 2a: drawer → Add Stock Adjustment → fill all fields, add 2 items via dialog, save → success snackbar, pops, new row on View screen, detail screen renders items.
11. 2a validation: submit with missing reference/reason/items → warning snackbars, no request fired.
12. 2b: Add Stock Transfer → dropdowns populate; create → appears in View list; detail shows items; stock report screen reflects moved quantities; delete from detail → list refreshes, stock restored.
13. 2b failure path: transfer more than available → backend error text shown in `WarningSnackBar`, screen stays (no pop), can correct and resubmit.
14. 2c: Stock Ledger screen loads page 1; infinite scroll fetches page 2; each filter narrows results; clear-filters restores; screen has no mutating controls.
15. `flutter analyze` clean for all new/edited files; `mvn -q compile` clean on backend.

---

## 8. Risks / Edge Cases / Decisions

**R-1 Negative stock guard.** All transfer movements use `allowNegative=false`; `StockManagementService` throws `InsufficientStockException` before writing. The OUT-before-IN ordering in create, and IN-reversal-before-OUT-reversal ordering in delete, guarantee the guard fires before any counterpart entry exists.

**R-2 Idempotency keys.** Helper key = `TYPE-DIR-sourceReference-productId-suffix`. Using `item.getId()` as suffix requires saving the transfer (and cascaded items) **before** recording movements so ids are assigned; alternatively use the loop index. Duplicate product ids in one transfer with an index suffix would still be unique; with `item.getId()` they are too. Decision: save-first + `item.getId()` (matches how `PurchaseService` sequences it). Reversals get `-REV`, making delete non-repeatable (second delete throws `DuplicateTransactionException` — acceptable; a deleted transfer can't be deleted twice anyway because of the `deleted` check to add in `deleteStockTransfer`).

**R-3 Transfer atomicity / rollback if IN fails after OUT.** `StockTransferService.createStockTransfer` is one `@Transactional` method; `recordStockMovement` is `@Transactional(rollbackFor = Exception.class)` with default `REQUIRED` propagation, so all ledger rows, ProductStock updates, idempotency records, and the transfer row share one physical transaction — an IN failure rolls the OUT back automatically. **Caveat to verify during implementation**: `updateStockWithRetry` re-reads `ProductStock` inside the same tx on optimistic-lock failure; retries inside one tx may re-read stale state — acceptable for Phase 2 since the pessimistic `...ForUpdate` fetch makes intra-tx conflicts unlikely, but note it. Also `AuditLogService.logStockChange` participates in the tx; if it must survive rollback that is a pre-existing concern, not introduced here.

**R-4 Delete-reversal insufficiency.** If the outlet already sold the transferred goods, reversing the outlet IN would drive outlet stock negative → `InsufficientStockException` blocks the delete. This is the desired behavior (data integrity over convenience); surface the message to the FE user.

**R-5 Dual stock systems drift.** `SaleReturnService` still mutates the legacy `Product.stock` float while Purchase/Sale use the ledger system, and `StockTransferBatchRepository` sums transfer items directly for the stock report. New transfer code must **not** touch `Product.stock`; it writes only through `StockMovementHelper`. Verify the stock report doesn't double-count (batch-repo sums + ledger-driven ProductStock) — if it does, the batch queries become redundant once transfers write the ledger, and the report should read `ProductStock` only (flag for a follow-up, do not change report logic in Phase 2).

**D-1 `adjustedBy` field.** `StockAdjustmentDto.adjustedBy` is `@NotNull`, but `StockAdjustmentModel.toApiJson()` omits it → creates would 400. Decision: extend the model with `adjustedById` included in `toApiJson()`; Add screen sets it from SharedPreferences `userId`. (Verify against a live POST during step 1 of the build order; the backend also falls back to `UserContext` for audit columns but the DTO validation still requires the field.)

**D-2 Permissions.** No `STOCK_TRANSFER`/`LEDGER` permissions exist in `Enum/Permission.java`. Decision: reuse generic `CREATE_STOCK / VIEW_STOCK / UPDATE_STOCK / DELETE_STOCK` via `roleAuthorization.hasPermission(userId, Permission.X)` for transfers, and `VIEW_STOCK_REPORT` for the ledger. Adding dedicated enum values is deferred (touching `Permission` may affect stored role rows).

**D-3 Transfer update semantics.** Full item/location edits require reverse-all + re-apply (as SaleReturnService does for the legacy float stock). With idempotency keys in play this gets hairy (`-REV` then re-apply needs versioned suffixes). Decision: Phase 2 allows metadata-only updates; item changes = delete + recreate. Documented in the API error message.

**D-4 List vs paged for `/stock-transfer/view`.** SaleReturn convention returns a raw `List`. Stock adjustments' FE already aggregates a paginated endpoint. Decision: follow the SaleReturn mirror (plain `List`) for transfers to keep the pattern; ledger (2c) is paged because it grows unboundedly.

**Edge cases to code for:** empty items list; qty ≤ 0; same product twice in one transfer (allow, but FE dialog blocks duplicates for UX); fromWarehouse or toOutlet soft-deleted (reject on create); transfer date in the future (allow, matches SaleReturn's permissiveness); ledger filter with bad enum string (clean 400, not 500); FE double-tap on submit (`_isLoading` guard, present in the template).

---

## 9. Definition of Done

- [ ] 2a: `AddStockAdjustmentScreen.dart` exists; reachable from drawer and "+" on the View screen; creates adjustments end-to-end (verified against running backend, all three adjustment types); validation snackbars for every required field; `StockAdjustmentModel.toApiJson()` sends `adjustedBy`.
- [ ] 2b BE: `StockTransferController` + `StockTransferService` compile and serve `/stock-transfer/add|view|view/{id}|update/{id}|delete/{id}`; create moves stock warehouse→outlet via `StockMovementHelper` with `STOCK_TRANSFER_OUT`/`STOCK_TRANSFER_IN`; over-transfer rejected with zero side effects; delete soft-deletes and reverses stock; update restricted to metadata; permission checks on every method.
- [ ] 2b FE: full StockTransfer slice (Model/Api+g.dart/Repository/Bloc/3 screens) wired in `main.dart` and the drawer; create/list/detail/delete flows work on-device; backend errors surfaced verbatim.
- [ ] 2c BE: `StockLedgerController` `/stock-ledger/view` returns a filtered `Page<StockLedgerResponseDto>` (product/warehouse/outlet/type/date-range/sourceReference), newest-first; `/view/{id}` works; read-only (no mutating endpoints).
- [ ] 2c FE: `StockLedgerScreen` with filter card + infinite scroll, wired in `main.dart` and Reports drawer section; strictly read-only.
- [ ] `mvn compile` (or `./mvnw compile`) passes; `flutter analyze` passes; `build_runner` outputs committed.
- [ ] All §7 verification steps executed and passing, including rollback test (7.5) and reversal test (7.7).
- [ ] No changes to `Product.stock` legacy float from any new code; no schema migrations required (all entities pre-exist).
