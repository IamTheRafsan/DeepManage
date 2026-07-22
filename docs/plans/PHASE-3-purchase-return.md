# Phase 3 — Purchase Return (End-to-End)

Status: PLANNED (no code changes yet)
Backend root: `/home/evan/Desktop/Evan/DIGITAL RANGERS FILES/Projects/DeepManage/DeepManage`
Frontend root: `/home/evan/Desktop/Evan/Flutter Apps/deep_manage_app`
Backend package: `com.digitalrangersbd.DeepManage` under `src/main/java/com/digitalrangersbd/DeepManage/`

---

## 1. Goal & scope

Deliver a complete Purchase Return feature mirroring the existing Sale Return slice:

- Backend: `PurchaseReturnController` + `PurchaseReturnService` (CRUD: add / view / view-by-id / update / soft-delete), reference uniqueness, per-item validation against the parent `PurchaseItem`.
- Stock: **DEDUCT** stock via the NEW ledger path — `StockMovementHelper.recordStockOut(...)` with `StockTransactionType.PURCHASE_RETURN` — NOT the legacy `product.setStock()` path that `SaleReturnService` still uses (recorded as tech debt, §8).
- Frontend: full slice — Model, Retrofit API, Repository, Bloc, and 4 screens (`Add`, `View`, `Detail`, `Update`) under `lib/*/PurchaseReturn/`, wired in `main.dart` and the `GlobalScaffold` drawer.

Out of scope: refunds/payments against returns, migrating SaleReturn to the ledger, reports.

## 2. What already exists

Backend (all under `src/main/java/com/digitalrangersbd/DeepManage/`):
- `Entity/PurchaseReturn.java` — `id`, unique `reference`, `@ManyToOne Purchase purchase`, `returnDate`, `reason`, `@OneToMany(cascade=ALL, orphanRemoval=true) List<PurchaseReturnItem> purchaseReturnItems`, extends `BaseEntity` (audit + soft-delete fields).
- `Entity/PurchaseReturnItem.java` — `purchaseReturn`, `purchaseItem`, `product`, `BigDecimal price`, `float quantity`.
- DTOs: `PurchaseReturnDto` (`reference`, `purchaseId`, `returnDate`, `reason`, `List<PurchaseReturnItemDto>`), `PurchaseReturnItemDto` (`purchaseItemId`, `float quantity`), `PurchaseReturnResponseDto` (incl. `purchaseReference`, `totalReturnAmount`, `totalReturnQuantity`), `PurchaseReturnItemResponseDto`, `PurchaseReturnUpdateDto` (no `purchaseId` — purchase is immutable on update).
- `Repository/PurchaseReturnRepository.java` — `existsByReference`, `existsByReferenceAndIdNot`, `findByDeletedFalse`.
- `Entity/Purchase.java` (has `warehouse`, `reference`, `List<PurchaseItem> purchaseItem`), `Entity/PurchaseItem.java` (`product`, `price`, `float quantity`, `itemTotal`).
- `Util/StockMovementHelper.java` — `recordStockIn/recordStockOut/reverseStockIn/reverseStockOut/toBigDecimal`, builds idempotency keys `TYPE-DIR-sourceRef-productId-suffix`; delegates to `StockManagementService.recordStockMovement` (ledger + `ProductStock`, `allowNegative=false`, throws `InsufficientStockException`).
- `Enum/StockTransactionType.java` — already contains `PURCHASE_RETURN`.
- Template to mirror: `Controller/SaleReturnController.java` + `Service/SaleReturnService.java`.
- `Authorization/RoleAuthorization.java` — `hasCreatePurchasePermission`, `hasViewPurchasePermission`, `hasUpdatePurchasePermission`, `hasDeletePurchasePermission` (lines ~204–221).
- Reference for ledger usage: `Service/PurchaseService.java` `recordPurchaseStockMovements`/`reversePurchaseStockMovements` (lines 246–284) — suffixes `"CREATE"`, `"UPDATE-REVERSE"`, `"UPDATE"`, `"DELETE"`.
- Missing: `Controller/PurchaseReturnController.java`, `Service/PurchaseReturnService.java`.

Frontend:
- Full SaleReturn slice to mirror: `lib/Model/SaleReturn/SaleReturnModel.dart` (+`.g.dart`, json_serializable), `lib/ApiService/SaleReturnApi/SaleReturnApi.dart` (retrofit), `lib/Repository/SaleReturnRepository.dart`, `lib/Bloc/SaleReturn/{SaleReturnBloc,SaleReturnEvent,SaleReturnState}.dart`, `lib/View/SaleReturn/{AddSaleReturnScreen,ViewSaleReturnScreen,SaleReturnDetailScreen,UpdateSaleReturnScreen}.dart`.
- Purchase slice for the "select purchase" dropdown: `PurchaseBloc` (`LoadPurchases({showDeleted})`, `LoadPurchaseById(String id)`, states `PurchaseLoaded`, `PurchaseLoadedSingle`), `PurchaseModel.purchaseItems` is `List<Map<String,dynamic>>` with keys `id`, `productId`, `productName`, `quantity`, `purchasePrice`, `itemTotal` (NOTE: **no `productCode`** in the mapped item).
- `lib/View/Purchase/AddPurchaseScreen.dart` — reference for `BlocBuilder`-driven `DropDownInputField` (Warehouse lines ~99–130, Supplier ~133–162).
- `lib/main.dart` — API construction ~line 140–142, repositories ~173–175, `BlocProvider`s ~259–266.
- `lib/Component/GlobalScaffold/GlobalScaffold.dart` — drawer entries for Sale Return around lines 650–670.
- Frontend has ZERO `PurchaseReturn` references today (verified by grep).

## 3. Backend changes (file-by-file)

### 3.1 NEW `Service/PurchaseReturnService.java`
`@Service @Transactional class PurchaseReturnService`. Constructor-injected: `PurchaseReturnRepository purchaseReturnRepository`, `PurchaseRepository purchaseRepository`, `RoleAuthorization roleAuthorization`, `StockManagementService stockManagementService`. (Deliberately NO `ProductRepository` — no legacy `product.setStock()`.)

Public methods (exact mirrors of `SaleReturnService`, sale→purchase renames):

- `PurchaseReturnResponseDto createPurchaseReturn(PurchaseReturnDto dto)`
  1. `UserContext.getUserId()`; guard `roleAuthorization.hasCreatePurchasePermission(userId)` else `SecurityException`.
  2. `existsByReference(dto.getReference())` → error "Purchase return reference already exists."
  3. Load `Purchase` via `purchaseRepository.findById(dto.getPurchaseId())`; reject if `purchase.isDeleted()`.
  4. Guard `purchase.getWarehouse() != null` (needed for ledger) → error "Purchase has no warehouse; cannot return stock."
  5. Build `PurchaseReturn` (reference, purchase, `returnDate` defaulting `LocalDate.now()`, reason, audit fields `setCreated_date/Created_time/Updated_date/Updated_time/Created_by_id` exactly like SaleReturnService).
  6. Items required (null/empty → error). Per `PurchaseReturnItemDto`:
     - Match `PurchaseItem` by id in `purchase.getPurchaseItem()` stream-filter (mirror of saleItem lookup); error "Purchase item not found in this purchase. PurchaseItem id: X".
     - Validate `itemDto.getQuantity() > 0` and `<= purchaseItem.getQuantity()` ("Return quantity cannot be greater than purchased quantity.").
     - Build `PurchaseReturnItem` (purchaseReturn, purchaseItem, `purchaseItem.getProduct()`, `purchaseItem.getPrice()`, quantity) and add to `purchaseReturn.getPurchaseReturnItems()`.
  7. `purchaseReturnRepository.save(purchaseReturn)`.
  8. `recordReturnStockMovements(saved, "CREATE")` (see below) — after save so `sourceReference` is final.
  9. Return `mapToResponseDto(saved)`.

- `List<PurchaseReturnResponseDto> getAllPurchaseReturns()` — `hasViewPurchasePermission`; `findByDeletedFalse()`; map.
- `PurchaseReturnResponseDto getPurchaseReturnById(Long id)` — `hasViewPurchasePermission`; findById or error.
- `PurchaseReturnResponseDto updatePurchaseReturn(Long id, PurchaseReturnUpdateDto dto)` — `hasUpdatePurchasePermission`; reject deleted; `existsByReferenceAndIdNot`; update `reference`/`returnDate`/`reason` (null-guarded like SaleReturn — but also apply `dto.getReference()` when non-null, matching SaleReturn's uniqueness-check-then-set pattern); set `Updated_date/Updated_time/Updated_by_id`. If `dto.getItems() != null`: first `reverseReturnStockMovements(purchaseReturn, "UPDATE-REVERSE")` for the OLD items (ledger reversal, i.e. `reverseStockOut` = stock back IN), then `purchaseReturn.getPurchaseReturnItems().clear()`, reject empty list, rebuild items with same per-item validation, save, then `recordReturnStockMovements(saved, "UPDATE")`.
- `PurchaseReturn deletePurchaseReturn(Long id)` — `hasDeletePurchasePermission`; soft delete (`setDeleted(true)`, `setDeletedById`, `setDeletedDate`, `setDeletedTime`) AND `reverseReturnStockMovements(purchaseReturn, "DELETE")` before saving. (Improvement over SaleReturn, which leaves stock untouched on delete — see §8 decisions.)

Private helpers:

- `private void recordReturnStockMovements(PurchaseReturn pr, String suffix)`:
  ```java
  Long warehouseId = pr.getPurchase().getWarehouse().getId();
  for (PurchaseReturnItem item : pr.getPurchaseReturnItems()) {
      StockMovementHelper.recordStockOut(          // DEDUCT — goods leave our stock back to supplier
          stockManagementService,
          item.getProduct().getId(),
          warehouseId,
          null,                                     // outletId (PurchaseService passes null too)
          StockMovementHelper.toBigDecimal(item.getQuantity()),
          StockTransactionType.PURCHASE_RETURN,
          pr.getReference(),
          "Purchase return",
          suffix + "-" + item.getPurchaseItem().getId()   // purchaseItemId, not productId (see §8)
      );
  }
  ```
- `private void reverseReturnStockMovements(PurchaseReturn pr, String suffix)` — same loop with `StockMovementHelper.reverseStockOut(...)` (records stock back IN with `"REVERSAL: ..."` reason and `-REV` key suffix).
- `private PurchaseReturnResponseDto mapToResponseDto(PurchaseReturn pr)` — mirror of SaleReturn mapper: id, reference, returnDate, reason; `purchaseId`/`purchaseReference` from `pr.getPurchase()`; per item → `PurchaseReturnItemResponseDto` (id, `purchaseItemId`, productId/name/code from `item.getProduct()`, price, quantity, `total = price.multiply(BigDecimal.valueOf(quantity))`); accumulate `totalReturnAmount` (BigDecimal) and `totalReturnQuantity` (float).

### 3.2 NEW `Controller/PurchaseReturnController.java`
Exact mirror of `SaleReturnController`:
```java
@RestController
@RequestMapping("/purchase-return")
public class PurchaseReturnController {
    @PostMapping("/add")            PurchaseReturnResponseDto createPurchaseReturn(@RequestBody PurchaseReturnDto dto)
    @GetMapping("/view")            List<PurchaseReturnResponseDto> getAllPurchaseReturns()
    @GetMapping("/view/{id}")       PurchaseReturnResponseDto getPurchaseReturnById(@PathVariable Long id)
    @PutMapping("/update/{id}")     PurchaseReturnResponseDto updatePurchaseReturn(@PathVariable Long id, @RequestBody PurchaseReturnUpdateDto dto)
    @DeleteMapping("/delete/{id}")  PurchaseReturn deletePurchaseReturn(@PathVariable Long id)
}
```
No SecurityConfig change needed — `SecurityConfig` already uses `.anyRequest().authenticated()`; authorization is in the service via `RoleAuthorization`.

### 3.3 No changes to
Entities, DTOs, `PurchaseReturnRepository`, `StockMovementHelper`, `StockTransactionType` (enum value exists), `RoleAuthorization` (reuse Purchase permissions).

## 4. Frontend changes (file-by-file)

All mirrors of the SaleReturn slice with sale→purchase renames.

### 4.1 NEW `lib/Model/PurchaseReturn/PurchaseReturnModel.dart` (+ generated `.g.dart`)
`@JsonSerializable() class PurchaseReturnModel { int id; String reference; int purchaseId; String? purchaseReference; String? returnDate; String? reason; List<PurchaseReturnItemModel> items; double totalReturnAmount; double totalReturnQuantity; }` and `PurchaseReturnItemModel { int id; int purchaseItemId; int productId; String? productName; String? productCode; double price; double quantity; double total; }`. `part "PurchaseReturnModel.g.dart";` — regenerate with build_runner.

### 4.2 NEW `lib/ApiService/PurchaseReturnApi/PurchaseReturnApi.dart` (+ `.g.dart`)
Retrofit `@RestApi()` mirror of `SaleReturnApi`:
`@POST('/purchase-return/add') Future<PurchaseReturnModel> addPurchaseReturn(@Body() Map<String,dynamic> data)`; `@GET('/purchase-return/view') Future<List<PurchaseReturnModel>> getPurchaseReturns()`; `@GET('/purchase-return/view/{id}')`; `@PUT('/purchase-return/update/{id}')`; `@DELETE('/purchase-return/delete/{id}') Future<void>`.

### 4.3 NEW `lib/Repository/PurchaseReturnRepository.dart`
Pass-through mirror of `SaleReturnRepository` (5 methods).

### 4.4 NEW `lib/Bloc/PurchaseReturn/` — `PurchaseReturnEvent.dart`, `PurchaseReturnState.dart`, `PurchaseReturnBloc.dart`
Events: `LoadPurchaseReturns`, `LoadPurchaseReturnById(int id)`, `CreatePurchaseReturn(Map data)`, `UpdatePurchaseReturn(int id, Map data)`, `DeletePurchaseReturn(int id)`.
States: `PurchaseReturnInitial/Loading/Loaded(List)/LoadedSingle/Created/Updated/Deleted/Error(message)`.
Bloc: same try/catch → `PurchaseReturnError("Failed to ...")` pattern as `SaleReturnBloc`.

### 4.5 NEW `lib/View/PurchaseReturn/AddPurchaseReturnScreen.dart`
Mirror `AddSaleReturnScreen.dart` with these substitutions:
- `initState`: `context.read<PurchaseBloc>().add(LoadPurchases());`
- Purchase dropdown fed from `PurchaseLoaded.purchases.where((p) => !p.deleted)`; on select dispatch `LoadPurchaseById(purchaseId!)` — **id is a `String`** in `PurchaseEvent` (unlike Sale). Listen for `PurchaseLoadedSingle` to capture `_selectedPurchaseDetails`.
- Item dialog (`_PurchaseReturnItemDialog`) iterates `purchase.purchaseItems` (`List<Map<String,dynamic>>`): item id key `'id'` (string → `int.tryParse`), name `'productName'`, price `'purchasePrice'`, purchased qty `'quantity'`. There is no `productCode` key — omit the code suffix or default to `''`. Validate `0 < quantity <= purchasedQuantity` client-side (mirror of sold-qty check).
- Submit payload: `{ "reference": ..., "purchaseId": int.parse(purchaseId!), "returnDate": ..., "reason": ..., "items": [ { "purchaseItemId": item['purchaseItemId'], "quantity": item['quantity'] } ] }` → `CreatePurchaseReturn(data)`.
- On `PurchaseReturnCreated`: `SuccessSnackBar` + `pushAndRemoveUntil(ViewPurchaseReturnScreen)`.

### 4.6 NEW `lib/View/PurchaseReturn/ViewPurchaseReturnScreen.dart`, `PurchaseReturnDetailScreen.dart`, `UpdatePurchaseReturnScreen.dart`
Line-for-line mirrors of the SaleReturn equivalents (list w/ `LoadPurchaseReturns`, detail w/ `LoadPurchaseReturnById`, update w/ `UpdatePurchaseReturn` and the same reverse-then-rebuild item UX).

## 5. Wiring (main.dart / routes)

`lib/main.dart`:
1. Imports: `ApiService/PurchaseReturnApi/PurchaseReturnApi.dart`, `Bloc/PurchaseReturn/PurchaseReturnBloc.dart`, `Repository/PurchaseReturnRepository.dart` (alongside existing SaleReturn imports at lines ~92–107).
2. After `final saleReturnApi = SaleReturnApi(dio);` (~line 142): `final purchaseReturnApi = PurchaseReturnApi(dio);`
3. After `saleReturnRepository` (~line 175): `final purchaseReturnRepository = PurchaseReturnRepository(purchaseReturnApi: purchaseReturnApi);`
4. After the `SaleReturnBloc` provider (~line 265): `BlocProvider(create: (context) => PurchaseReturnBloc(purchaseReturnRepository: purchaseReturnRepository)),`

`lib/Component/GlobalScaffold/GlobalScaffold.dart`: add imports for `View/PurchaseReturn/{ViewPurchaseReturnScreen,AddPurchaseReturnScreen}.dart` and two `DrawerSubMenuItem`s ("Purchase Return List", "Add Purchase Return") in the Purchases section, mirroring the Sale Return entries around lines 650–670.

## 6. Build order

1. Backend: `Service/PurchaseReturnService.java` (create + mapper + stock helpers first, then get/update/delete).
2. Backend: `Controller/PurchaseReturnController.java`.
3. Backend compile + manual API test (curl/Postman with JWT): add → ledger row (`stock_ledger`) with `PURCHASE_RETURN` OUT + `ProductStock` decremented; update; delete.
4. Frontend: `PurchaseReturnModel.dart` → `PurchaseReturnApi.dart` → run `dart run build_runner build --delete-conflicting-outputs`.
5. Frontend: `PurchaseReturnRepository.dart` → Bloc trio.
6. Frontend: `main.dart` wiring.
7. Frontend: `ViewPurchaseReturnScreen` → `AddPurchaseReturnScreen` → `PurchaseReturnDetailScreen` → `UpdatePurchaseReturnScreen`.
8. `GlobalScaffold` drawer entries.
9. End-to-end verification (§7).

## 7. Verification / test steps

1. Create a purchase (known warehouse, product, qty 10) → confirm `ProductStock` +10.
2. `POST /purchase-return/add` returning qty 4 → 200 w/ `PurchaseReturnResponseDto`; `ProductStock` −4; `stock_ledger` row: type `PURCHASE_RETURN`, `quantityOut=4`, `sourceReference=<return ref>`, idempotency key `PURCHASE_RETURN-OUT-<ref>-<productId>-CREATE-<purchaseItemId>`.
3. Negative: qty 0 → 500/"greater than 0"; qty 11 → "greater than purchased quantity"; duplicate reference → error; bad `purchaseItemId` → "not found in this purchase"; deleted purchase → error.
4. Insufficient stock: sell/adjust stock below return qty, then attempt return → `InsufficientStockException` propagates, transaction rolls back (no orphan return row).
5. `PUT /update/{id}` changing qty 4→2 → net `ProductStock` effect −2 vs pre-return; ledger shows REVERSAL IN 4 + OUT 2.
6. `DELETE /delete/{id}` → row soft-deleted (absent from `/view`), ledger REVERSAL IN restores stock.
7. Flutter: drawer → Add Purchase Return → select purchase → items load → add item (qty guard fires at >purchased) → submit → success snackbar → list shows the return; detail and update screens round-trip.
8. Permission check: user without Purchase create permission gets a failure snackbar (backend 500/SecurityException path).

## 8. Risks / edge cases / decisions

- **DECISION — ledger path**: Purchase Return uses `StockMovementHelper` + `PURCHASE_RETURN` (DEDUCT via `recordStockOut`) into `StockManagementService`. `SaleReturnService` still mutates legacy `product.setStock()` directly — **TECH DEBT**: SaleReturn stock changes bypass `StockLedger`/`ProductStock`, so the two return types will be inconsistent until SaleReturn is migrated (future phase; do NOT mix paths in the new service).
- **DECISION — delete reverses stock**: unlike `SaleReturnService.deleteSaleReturn` (soft delete only, stock untouched — part of the same tech debt), Purchase Return delete reverses ledger movements to keep `ProductStock` truthful.
- **Idempotency-key collision**: `StockMovementHelper.buildKey` uses productId; a purchase can hold the same product on two `PurchaseItem` rows. Suffix with `purchaseItemId` (as designed in §3.1) to keep keys unique.
- **Insufficient stock on return**: goods already sold/transferred since purchase → `InsufficientStockException` (`allowNegative=false`). Surface the message to FE instead of the generic bloc string if desired.
- **Cumulative over-return not prevented**: validation is per-return (`qty <= purchaseItem.quantity`) mirroring SaleReturn; two returns of 6/10 + 6/10 both pass individually. Optional hardening: sum prior non-deleted returns per purchaseItem. Deferred to keep parity with the template.
- **Update after warehouse edit on Purchase**: reversal uses the purchase's current warehouse; acceptable for now (same behavior class as PurchaseService).
- float quantities (`float`/`double`) vs `BigDecimal` money — mirror existing conventions; `toBigDecimal` handles ledger conversion.
- `PurchaseModel.purchaseItems` map has no `productCode`; Add screen must not assume it (unlike the Sale dialog).
- `Purchase.purchaseItem` is LAZY — accessed inside `@Transactional` service, fine; controller returns DTOs so no serialization of lazy proxies (the `deleteSaleReturn`-style raw-entity return is mirrored; consider mapping to DTO if Jackson lazy-init errors appear on `PurchaseReturn.purchase`).
- Missed-permission naming: reusing Purchase permissions for returns (mirrors SaleReturn reusing Sale permissions).

## 9. Definition of done

- [ ] `POST/GET/GET-id/PUT/DELETE /purchase-return/**` implemented, compile clean, mirroring SaleReturn contract shapes.
- [ ] Stock moves ONLY via `StockMovementHelper` + `PURCHASE_RETURN`; create=OUT, update=reverse+re-record, delete=reverse; idempotency keys unique per purchaseItem.
- [ ] All §7 API cases pass (incl. validation errors and insufficient-stock rollback).
- [ ] Flutter slice complete (Model+.g, Api+.g, Repository, Bloc, 4 screens), build_runner clean, `flutter analyze` clean.
- [ ] `main.dart` + `GlobalScaffold` drawer wired; full create→view→update→delete flow works on device against the running backend.
- [ ] SaleReturn legacy-stock tech debt noted in this doc (no code change made to SaleReturn).
