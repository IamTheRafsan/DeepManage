# Phase 1 — POS Discount + Tax

**Status:** Planning (design only — no code written yet)
**Date:** 2026-07-15
**Scope owners:** DeepManage backend (Spring Boot) + `deep_manage_app` (Flutter)

> Path note: the Flutter root is `/home/evan/Desktop/Evan/Flutter Apps/deep_manage_app`.
> All FE paths below are relative to that root. Backend paths are relative to
> `src/main/java/com/digitalrangersbd/DeepManage`.

---

## 1. Goal & scope

Make discount and tax **actually usable from the POS UI** for Sales and Purchases.

In scope for Phase 1:

- **Item-level discount + tax** — expose the already-working backend fields in the
  Flutter add/edit item dialog (percent or fixed discount; tax via a **TaxRate master
  dropdown** with a manual `%` fallback). Compute a live `itemTotal` in the dialog that
  mirrors the backend `LineItemCalculator`.
- **Cart-level (whole-invoice) discount** — a manual **amount or percent** entered once
  per Sale/Purchase, subtracted from `totalAmount`. Wire the existing-but-dead
  `totalDiscountPercent` / `totalDiscountAmount` entity fields end-to-end.

Explicitly **out of scope / deferred**:

- **Coupon** application (the `Sale.coupon` relation and `Coupon` entity stay dead for
  now). Cart discount is manual-only.
- Cart-level tax (only item-level tax in Phase 1).
- Any new reporting/analytics on discount/tax.

**Locked decisions:**
- Item tax = dropdown from the `TaxRate` master, with a manual `%` fallback field.
- Cart discount = manual amount/percent now; Coupon deferred.

---

## 2. What already exists (backend vs frontend)

### Backend — item-level is DONE

- `Entity/SaleItem.java` & `Entity/PurchaseItem.java` already have:
  `discountPercent`, `discountAmount`, `taxPercent`, `taxAmount`, `itemTotal`
  (all `BigDecimal`).
- `Util/LineItemCalculator.calculateItemTotal(price, quantity, discountPercent,
  discountAmount, taxPercent, taxAmount)` computes the line total. Logic:
  - `subtotal = price * quantity`
  - discount: **percent wins if `> 0`, else fixed amount**; discount is **capped at
    subtotal**; percent path rounds `HALF_UP` scale 2.
  - `afterDiscount = subtotal - appliedDiscount`
  - tax: **percent wins if `> 0`, else fixed amount**; **tax base is `afterDiscount`**
    (post-discount); percent path rounds `HALF_UP` scale 2.
  - returns `afterDiscount + appliedTax`.
- `Service/SaleService.calculateItemTotal(SaleItem)` and
  `Service/PurchaseService.calculateItemTotal(PurchaseItem)` already call the calculator
  for every item on both **create** and **update** paths, then set `itemTotal`.
- `Dto/SaleDto.java` carries `List<SaleItem>` and `Dto/PurchaseDto.java` carries
  `List<PurchaseItem>` — **the raw entities**. `SaleUpdateDto`/`PurchaseUpdateDto` do the
  same. So any item field the FE sends (discount/tax) is deserialized straight onto the
  entity and flows through with **zero backend changes**.
- `totalAmount` is computed server-side as `sum(itemTotal)` in both services (create +
  update), so it already includes item-level discount/tax.

### Backend — cart-level is DEAD

- `Entity/Sale.java` has `totalDiscountPercent`, `totalDiscountAmount`, and a
  `@ManyToOne Coupon coupon` — **none are in `SaleDto`/`SaleUpdateDto`, never set, never
  subtracted from `totalAmount`.**
- `Entity/Purchase.java` has `totalDiscountPercent`, `totalDiscountAmount` — same: dead.
- `Entity/Coupon.java` (`code`, `discountType`, `discountValue`, `expiryDate`, `maxUses`,
  `currentUses`) exists but is unused by the sale flow → **stays deferred**.

### Backend — TaxRate master exists

- `Entity/TaxRate.java` = `{ id, name, rate:BigDecimal }`.
- `Controller/TaxRateController.java` exposes `GET /api/tax-rates` (list) and
  `POST /api/tax-rates` (create). Enough to populate a dropdown.

### Frontend — item-level NOT wired

- `View/Sale/AddSaleScreen.dart`: the item dialog is the private class **`_ProductDialog`**
  (not `_SaleItemDialog`). It has **only Product / Quantity / Price**. On save it emits
  `{ productId, productName, productCode, productUnit, quantity, salePrice,
  itemTotal: quantity * price }` — **no discount/tax**, and `itemTotal` is just
  `qty * price`.
- `_AddSaleScreenState._calculateTotalAmount()` returns `sum(quantity * salePrice)` —
  ignores `itemTotal` entirely and has no discount/tax.
- `Model/Sale/SaleModel.dart` → `toApiJson()` emits each item as
  `{ product:{id}, price, quantity }` — **strips discount/tax/itemTotal**. `fromJson`
  parses back only `quantity`, `price`/`salePrice`, `itemTotal` (no discount/tax).
- `View/Purchase/AddPurchaseScreen.dart`: same `_ProductDialog` shape; save emits
  `{ ..., quantity, purchasePrice, itemTotal: quantity*price }`. Its
  `_calculateTotalAmount()` **does** sum `item['itemTotal']` (unlike Sale, which
  recomputes `qty*price`).
- `Model/Purchase/PurchaseModel.dart` → `toApiJson()` emits
  `{ [id], product:{id}, price, quantity, itemTotal }` — no discount/tax.
- `View/Sale/UpdateSaleScreen.dart` and `View/Purchase/UpdatePurchaseScreen.dart` each
  have their **own copy** of `_ProductDialog` and build the same `SaleModel`/`PurchaseModel`
  → same gaps, plus their item maps must round-trip discount/tax on edit.

### Frontend — TaxRate slice ready to consume

- `Model/TaxRate/TaxRateModel.dart` = `{ id, name, rate:double, deleted, ... }`.
- `Bloc/TaxRate/TaxRateBloc.dart`: `LoadTaxRates` → `TaxRateLoading` →
  `TaxRateLoaded(List<TaxRateModel>)` (already filters `!deleted`) / `TaxRateError`.
- `TaxRateBloc` is registered **globally** in `main.dart` (MultiBlocProvider, ~line 295),
  so any dialog can `context.read<TaxRateBloc>()` / `BlocBuilder<TaxRateBloc,...>` without
  extra wiring.
- `ApiService/TaxRateApi/TaxRateApi.dart` + `Repository/TaxRateRepository.dart` back it.

---

## 3. Backend changes (file-by-file)

**Item-level: confirmed NOTHING to change.** Entities, `LineItemCalculator`, both
services, and all four DTOs already carry and compute item discount/tax. The FE just has
to send the fields.

Only cart-level needs work.

### 3.1 `Dto/SaleDto.java`
Add two nullable fields (Lombok `@Getter/@Setter` already present):
```java
private BigDecimal totalDiscountPercent;
private BigDecimal totalDiscountAmount;
```

### 3.2 `Dto/SaleUpdateDto.java`
Add the same two fields.

### 3.3 `Dto/PurchaseDto.java` and `Dto/PurchaseUpdateDto.java`
Add the same two fields to each.

### 3.4 New util: `Util/CartDiscountCalculator.java` (recommended)
Mirror `LineItemCalculator`'s precedence/rounding so cart math matches item math.
```java
public final class CartDiscountCalculator {
    private CartDiscountCalculator() {}

    /** Returns the discount to subtract from itemsTotal (never exceeds itemsTotal). */
    public static BigDecimal resolveDiscount(BigDecimal itemsTotal,
                                             BigDecimal discountPercent,
                                             BigDecimal discountAmount) {
        BigDecimal discount = BigDecimal.ZERO;
        if (discountPercent != null && discountPercent.compareTo(BigDecimal.ZERO) > 0) {
            discount = itemsTotal.multiply(discountPercent)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        } else if (discountAmount != null && discountAmount.compareTo(BigDecimal.ZERO) > 0) {
            discount = discountAmount;
        }
        if (discount.compareTo(itemsTotal) > 0) discount = itemsTotal;
        return discount;
    }
}
```
(Inlining in the services is acceptable, but a util keeps the percent-wins/cap/rounding
rule in one place.)

### 3.5 `Service/SaleService.java`
Both `createSale` and `updateSale` currently do:
```java
BigDecimal totalAmount = sale.getSaleItem().stream()
        .map(SaleItem::getItemTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
sale.setTotalAmount(totalAmount);
```
Change to compute an items subtotal, apply the cart discount, persist both raw inputs and
the net total. In **`createSale`** (read from `SaleDto`):
```java
BigDecimal itemsTotal = sale.getSaleItem().stream()
        .map(SaleItem::getItemTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

BigDecimal cartDiscount = CartDiscountCalculator.resolveDiscount(
        itemsTotal, dto.getTotalDiscountPercent(), dto.getTotalDiscountAmount());

sale.setTotalDiscountPercent(dto.getTotalDiscountPercent());
sale.setTotalDiscountAmount(dto.getTotalDiscountAmount());
BigDecimal totalAmount = itemsTotal.subtract(cartDiscount);
sale.setTotalAmount(totalAmount);
```
`paidAmount` default and `PaymentStatusResolver.resolve(...)` continue to use the (now
net) `totalAmount` — no other change. In **`updateSale`**, apply the identical block but
read from `SaleUpdateDto dto`. If a discount field is omitted on update,
`resolveDiscount` treats null as zero → total falls back to items subtotal; set the
entity fields from the dto values (null clears a previously applied cart discount —
document this as intended).

### 3.6 `Service/PurchaseService.java`
Exact mirror of 3.5 in `createPurchase` / `updatePurchase`, using
`purchase.getPurchaseItem()`, `PurchaseItem::getItemTotal`, `PurchaseDto` /
`PurchaseUpdateDto`, and `purchase.setTotalDiscount*`.

### 3.7 No DB migration needed
All target columns (`totalDiscountPercent`, `totalDiscountAmount`, item
`discount*/tax*/itemTotal`) already exist on the entities/tables; only their population
changes.

---

## 4. Frontend changes (file-by-file)

### 4.1 `View/Sale/AddSaleScreen.dart` — `_ProductDialog` (item dialog)

**State fields** — add alongside `quantity`, `price`:
```dart
double discountPercent = 0;
double discountAmount = 0;
double taxPercent = 0;     // populated from selected TaxRate or manual fallback
double taxAmount = 0;      // manual fixed-tax fallback
String? selectedTaxRateId; // for the dropdown value
```
In `initState`, hydrate these from `widget.existingItem` when editing (same pattern as
`quantity`/`price`).

**Load tax rates**: in `initState` dispatch `context.read<TaxRateBloc>().add(LoadTaxRates())`
(bloc is global). Alternatively dispatch once from `_AddSaleScreenState.initState` so the
list is warm before the dialog opens.

**Dialog form additions** (below the existing Price field, all `keyboardType: number`):
- `TextInputField(label: "Discount %")` → `discountPercent`
- `TextInputField(label: "Discount Amount")` → `discountAmount`
- **Tax dropdown** wrapped in `BlocBuilder<TaxRateBloc, TaxRateState>`:
  - `TaxRateLoading` → small spinner; `TaxRateError` → fall back to manual field only.
  - `TaxRateLoaded(taxRates)` → `DropDownInputField<String>` whose items are the tax
    rates (`value: t.id`, `child: Text("${t.name} (${t.rate}%)")`), plus a leading
    "None / Manual" option. `onChanged` sets `selectedTaxRateId` and
    `taxPercent = selectedRate.rate`.
- `TextInputField(label: "Tax % (manual)")` → `taxPercent` (editing it clears
  `selectedTaxRateId`). Optional `TextInputField(label:"Tax Amount")` → `taxAmount`
  for the fixed-tax fallback.

**Live itemTotal in-dialog — mirror `LineItemCalculator` exactly** (percent-wins, cap at
subtotal, tax on post-discount, 2-dp rounding):
```dart
double _computeItemTotal() {
  final subtotal = price * quantity;
  double discount = discountPercent > 0
      ? _round2(subtotal * discountPercent / 100)
      : (discountAmount > 0 ? discountAmount : 0);
  if (discount > subtotal) discount = subtotal;
  final afterDiscount = subtotal - discount;
  final tax = taxPercent > 0
      ? _round2(afterDiscount * taxPercent / 100)
      : (taxAmount > 0 ? taxAmount : 0);
  return afterDiscount + tax;
}
double _round2(double v) => (v * 100).roundToDouble() / 100;
```
Show the running total in the dialog. **The backend recomputes authoritatively**, so this
value is display/UX only — but keep the rule identical to avoid confusing deltas.

**onSave map** — emit the new keys so they survive to `toApiJson`:
```dart
widget.onSave({
  'productId': productId!,
  'productName': productName ?? 'Unknown Product',
  'productCode': productCode,
  'productUnit': productUnit,
  'quantity': quantity,
  'salePrice': price,
  'discountPercent': discountPercent,
  'discountAmount': discountAmount,
  'taxPercent': taxPercent,
  'taxAmount': taxAmount,
  'itemTotal': _computeItemTotal(),
});
```

### 4.2 `View/Sale/AddSaleScreen.dart` — item card + totals + cart discount

- **`_itemCard`**: add small lines for discount and tax when non-zero (read
  `item['discountPercent']` / `item['discountAmount']` / `item['taxPercent']` /
  `item['taxAmount']`), and change the displayed line total to use `item['itemTotal']`.
- **`_calculateTotalAmount()`**: currently `sum(quantity * salePrice)`. Change to
  `sum(item['itemTotal'])`, then subtract the cart discount (below).
- **Cart discount controllers** on `_AddSaleScreenState`:
  ```dart
  final _cartDiscountPercentController = TextEditingController();
  final _cartDiscountAmountController = TextEditingController();
  ```
  Add two number fields near the totals Card ("Cart Discount %" / "Cart Discount Amount").
  Dispose them in `dispose()`.
- **Totals Card**: show `Sub Total` (sum of itemTotals), `Cart Discount`
  (resolved, percent-wins), and `Total Amount` (net). Reuse the same
  percent-wins/cap/2dp rule as the backend `CartDiscountCalculator`.

### 4.3 `Model/Sale/SaleModel.dart`

- **New cart fields** on the model: `totalDiscountPercent`, `totalDiscountAmount`
  (nullable `double`), plumbed through the constructor.
- **`toApiJson()` — item map**: add the four item keys + `itemTotal` so backend receives
  them:
  ```dart
  'saleItem': saleItems.map((item) => {
    'product': {'id': int.tryParse(item['productId'].toString()) ?? 0},
    'price': item['salePrice'] ?? 0.0,
    'quantity': item['quantity'] ?? 0.0,
    'discountPercent': item['discountPercent'] ?? 0.0,
    'discountAmount': item['discountAmount'] ?? 0.0,
    'taxPercent': item['taxPercent'] ?? 0.0,
    'taxAmount': item['taxAmount'] ?? 0.0,
    'itemTotal': item['itemTotal'] ?? 0.0,
  }).toList(),
  ```
- **`toApiJson()` — cart keys**: add
  `'totalDiscountPercent': totalDiscountPercent`,
  `'totalDiscountAmount': totalDiscountAmount` (send only if set). `totalAmount` is
  computed server-side, so the FE value is advisory.
- **`fromJson()`**: parse item `discountPercent/discountAmount/taxPercent/taxAmount` back
  into the item maps (so **UpdateSale** pre-fills them), and parse the two cart fields.
  Without this, editing a sale silently drops previously-entered discount/tax.

### 4.4 Purchase mirror

Apply 4.1–4.3 to the Purchase side:
- `View/Purchase/AddPurchaseScreen.dart` `_ProductDialog`: same new fields, same tax
  dropdown, same `_computeItemTotal`; onSave uses `purchasePrice` (not `salePrice`) and
  adds the four discount/tax keys + `itemTotal`. Its `_calculateTotalAmount()` already
  sums `itemTotal`; add the cart-discount subtraction + the two cart-discount controllers
  and totals lines.
- `Model/Purchase/PurchaseModel.dart`: add cart fields; extend the `toApiJson` item map
  (which already sends `id`, `product`, `price`, `quantity`, `itemTotal`) with the four
  discount/tax keys; add cart keys; parse all of them back in `fromJson`.

### 4.5 Update screens

`View/Sale/UpdateSaleScreen.dart` and `View/Purchase/UpdatePurchaseScreen.dart` each have
their **own** `_ProductDialog` copy and build the model that calls `toApiJson`. Because the
model changes in 4.3/4.4 are shared, the update flow inherits them — but you must:
- Apply the **same dialog changes** (4.1) to each screen's local `_ProductDialog`.
- Ensure the screen's item list carries discount/tax when loaded from `fromJson` (4.3) so
  edits pre-fill instead of resetting to zero.
- Load the existing cart discount into the two cart-discount controllers and pass
  `totalDiscountPercent/Amount` into the `SaleModel`/`PurchaseModel` built in
  `_updateSale` / `_updatePurchase`.
- Remember the backend update path **clears and rebuilds** items (full replace), so every
  item must resend its discount/tax each time — the shared `toApiJson` handles this.

---

## 5. Build order (numbered steps)

1. **Backend DTOs** — add `totalDiscountPercent` / `totalDiscountAmount` to `SaleDto`,
   `SaleUpdateDto`, `PurchaseDto`, `PurchaseUpdateDto`.
2. **Backend util** — add `Util/CartDiscountCalculator.java`.
3. **Backend services** — apply the cart-discount block in `SaleService.createSale` +
   `updateSale` and `PurchaseService.createPurchase` + `updatePurchase`.
4. **Verify item-level backend** with a raw JSON POST (Section 6) — no code change
   expected; confirms the field pass-through.
5. **FE model** — `SaleModel`: add item discount/tax keys + cart fields to `toApiJson`,
   parse in `fromJson`.
6. **FE AddSale dialog** — extend `_ProductDialog` (fields + tax dropdown + `_computeItemTotal`).
7. **FE AddSale screen** — item card lines, `_calculateTotalAmount` net math, cart-discount
   controllers + totals Card.
8. **FE UpdateSale** — mirror the dialog + preload cart discount/item fields.
9. **Purchase mirror** — repeat 5–8 for `PurchaseModel`, `AddPurchaseScreen`,
   `UpdatePurchaseScreen`.
10. **End-to-end pass** — create + edit a Sale and a Purchase with item and cart discount
    and a TaxRate-dropdown tax; verify DB + API response (Section 6).

---

## 6. Verification / test steps

### Backend (before touching FE — proves the pass-through)
Raw sale POST with an item carrying discount/tax and a cart discount:
```json
{
  "reference": "S-TEST-1", "outlet": 1,
  "saleItem": [{
    "product": {"id": 1}, "price": 100, "quantity": 2,
    "discountPercent": 10, "taxPercent": 5
  }],
  "totalDiscountPercent": 10
}
```
Expected math: subtotal `200` → −10% `= 180` → +5% tax `= 189` (`itemTotal`). Cart −10% of
`189` → `18.90` → `totalAmount = 170.10`.
- Check the JSON response: `saleItem[0].itemTotal == 189.00`, `totalAmount == 170.10`,
  `totalDiscountPercent == 10`.
- Check DB: `sale_item` row has `discount_percent`, `tax_percent`, `item_total`
  populated; `sale` row has `total_discount_percent` and the net `total_amount`.
- Repeat via the **update** endpoint (change quantity) → totals recompute; omit
  `totalDiscountPercent` → `totalAmount` returns to `189.00`.
- Purchase: same, via the purchase endpoints.

### Precedence / edge checks (backend)
- Send **both** `discountPercent` and `discountAmount` → percent must win (matches
  `LineItemCalculator`).
- Send `discountAmount` greater than subtotal → discount capped at subtotal, `itemTotal`
  never negative; same cap for cart discount vs items subtotal.
- Send only `taxAmount` (no `taxPercent`) → fixed tax added on the post-discount base.

### Frontend (manual)
- Add-Sale: add an item, pick a tax rate from the dropdown → dialog `itemTotal` updates
  live and equals the backend value after save. Item card shows discount/tax lines.
- Enter a cart discount → totals Card `Total Amount` drops accordingly; the saved Sale's
  `totalAmount` in the list/detail view matches.
- Edit the Sale → dialog and cart-discount fields **pre-fill** with the saved
  discount/tax (confirms `fromJson` round-trip); re-save keeps the numbers.
- Repeat all of the above on the Purchase screens.
- Manual tax fallback: with no tax rates configured (or dropdown = None), type a manual
  Tax % → still flows through.

---

## 7. Risks, edge cases, decisions

- **Percent-vs-amount precedence:** percent takes priority whenever `> 0`, else the fixed
  amount — for item discount, item tax, and cart discount alike. FE `_computeItemTotal`
  and the cart-total math **must replicate this** or the UI preview will disagree with the
  server. Backend is source of truth.
- **Rounding / BigDecimal:** backend uses `BigDecimal` `HALF_UP` scale 2 on percent paths.
  Flutter uses `double`; keep FE math display-only and always trust the recomputed
  `itemTotal`/`totalAmount` from the response. Use a 2-dp round in the dialog to stay
  visually consistent.
- **Tax base = post-discount:** tax is applied to `afterDiscount`, not the raw subtotal.
  Order the dialog fields Discount → Tax so users understand the base.
- **Cart discount cap:** capped at the items subtotal so `totalAmount` can't go negative;
  mirror on FE.
- **Null clears on update:** omitting a cart-discount field on update sets it to null
  (treated as zero) — editing a sale and clearing the field removes the discount. This is
  intended; the Update screens must preload existing values so an edit doesn't wipe them
  accidentally.
- **Two copies of `_ProductDialog`** (Add vs Update, ×2 for Purchase) — four dialogs to
  keep in sync. Consider (optional) extracting a shared `ProductLineDialog` widget.
- **Sale `toApiJson` currently omits item `id`** (Purchase includes it). Full-replace on
  update makes this harmless, but keep in mind if item identity ever matters.
- **`paidAmount` default** follows the **net** `totalAmount`; a large cart discount lowers
  the auto-paid amount and thus `PaymentStatus` resolution — expected, but verify.
- **Coupon deferred:** `Sale.coupon` stays null; no coupon UI in Phase 1.

---

## 8. Definition of done

- [ ] `SaleDto`, `SaleUpdateDto`, `PurchaseDto`, `PurchaseUpdateDto` expose
      `totalDiscountPercent` + `totalDiscountAmount`.
- [ ] `CartDiscountCalculator` added; both services subtract the resolved cart discount
      from the items subtotal and persist the raw discount fields + net `totalAmount`
      on create **and** update.
- [ ] A raw API create/update with item discount/tax + cart discount returns the correct
      `itemTotal` and `totalAmount`, and the DB rows show the populated columns
      (Section 6 numbers verified).
- [ ] Flutter Add-Sale item dialog collects discount (%/amount), tax (TaxRate dropdown +
      manual fallback), shows a live `itemTotal`, and sends all fields via `toApiJson`.
- [ ] Add-Sale screen shows Sub Total / Cart Discount / Total Amount and sends the cart
      discount.
- [ ] `SaleModel.fromJson` round-trips item + cart discount/tax so Update pre-fills.
- [ ] Purchase side reaches full parity (dialog, screen, model, update).
- [ ] Manual E2E: create + edit one Sale and one Purchase with item + cart discount and a
      dropdown tax; FE preview matches the server-recomputed totals in list/detail.
- [ ] Coupon and cart-level tax remain untouched/deferred.
