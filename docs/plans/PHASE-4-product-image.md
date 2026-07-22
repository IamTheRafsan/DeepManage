# Phase 4 — Product Image on Add (create → upload chain)

Status: PLANNED (no code changes yet)
Backend root: `/home/evan/Desktop/Evan/DIGITAL RANGERS FILES/Projects/DeepManage/DeepManage`
Frontend root: `/home/evan/Desktop/Evan/Flutter Apps/deep_manage_app`

---

## 1. Goal & scope

Let the user attach a product image while creating a product in `AddProductScreen`. Since the image endpoint is `POST /product/{id}/image` (needs an id), the flow is two-step: **create product → capture returned id → upload image**, executed as one user action inside `ProductBloc`.

Out of scope: multi-image, camera capture (gallery only, matching `ProductDetailScreen`), image deletion, backend storage changes.

## 2. What already exists

Backend — `Controller/ProductController.java`:
- **CORRECTION to the planning brief**: `POST /product/add` does NOT return void. `createProduct(@Valid @RequestBody ProductDto)` already returns `ResponseEntity<Product>` with HTTP 201 and the created `Product` (incl. `id`) in the body (lines 32–43). **No backend change is required.**
- `POST /product/{id}/image` (lines 119–128): `uploadImage(@PathVariable Long id, @RequestParam("file") MultipartFile file)` → 200 with updated `Product`; 403 on `SecurityException`, 400 otherwise.

Frontend:
- `pubspec.yaml`: `image_picker: ^1.2.3`, `dio ^5.4.0`, `retrofit ^4.9.2` already present.
- `lib/View/Product/ProductDetailScreen.dart`: working reference — `_pickAndUploadImage()` uses `ImagePicker().pickImage(source: ImageSource.gallery, imageQuality: 80)` then dispatches `UploadProductImage(widget.productId, File(picked.path))`; `_buildImageSection` resolves `imageUrl` against `AppSetup.baseUrl` with placeholder fallback. Platform permissions therefore already work.
- `lib/ApiService/ProductApi/ProductApi.dart`:
  - `@POST("/product/add") Future<void> addProduct(@Body() Map<String,dynamic> data);` ← **the actual void gap is here (client-side)**.
  - `@POST("/product/{id}/image") @MultiPart() Future<ProductModel> uploadImage(@Path("id") String id, @Part(name: "file") File file);` (generated impl builds `FormData` with field name `file` — matches backend).
- `lib/Repository/ProductRepository.dart`: `addProduct` returns `Future<void>`; `uploadImage(String id, File file)` returns `Future<ProductModel>`.
- `lib/Bloc/Product/`: `CreateProduct(Map data)` → discards response → `ProductCreated()`; `UploadProductImage(String productId, File file)` → `ProductUpdated()` (comment in code already suggests a dedicated state).
- `lib/View/Product/AddProductScreen.dart` (429 lines): text fields + brand/category dropdowns; `_submit()` builds `productData` map and dispatches `CreateProduct`; `BlocConsumer` navigates to `ViewProductScreen` on `ProductCreated`. **No image picker anywhere.**
- `lib/Model/Product/ProductModel.dart`: `imageUrl` field parsed from `json['imageUrl']` — no model change needed.

## 3. Backend changes (file-by-file)

**None required.** `POST /product/add` already returns the created `Product` (201 + body).

Optional (non-blocking) hardening, only if desired:
- `Controller/ProductController.java` `createProduct`: replace bare `.build()` error responses with a message body so the FE can distinguish duplicate-code vs server errors. Not needed for this phase.

## 4. Frontend changes (file-by-file)

### 4.1 `lib/ApiService/ProductApi/ProductApi.dart`
Change `addProduct` signature to consume the response body:
```dart
@POST("/product/add")
Future<ProductModel> addProduct(@Body() Map<String, dynamic> data);
```
Then regenerate `ProductApi.g.dart` via build_runner.

### 4.2 `lib/Repository/ProductRepository.dart`
```dart
Future<ProductModel> addProduct(Map<String, dynamic> data) {
  return productApi.addProduct(data);
}
```
(`uploadImage` unchanged.)

### 4.3 `lib/Bloc/Product/ProductEvent.dart`
Extend `CreateProduct` with an optional image:
```dart
class CreateProduct extends ProductEvent {
  final Map<String, dynamic> data;
  final File? imageFile;
  CreateProduct(this.data, {this.imageFile});
}
```
(`UploadProductImage` stays for the detail screen.)

### 4.4 `lib/Bloc/Product/ProductState.dart`
- Change `ProductCreated` to optionally carry the created product: `class ProductCreated extends ProductState { final ProductModel? product; ProductCreated([this.product]); }` (backward compatible — existing `state is ProductCreated` checks still pass).
- NEW `class ProductCreatedImageFailed extends ProductState { final ProductModel product; final String message; ... }` for the partial-failure case.
- Optional cleanup: `ProductImageUploaded` state to replace the `ProductUpdated()` reuse in the upload handler (the code comment already asks for it); if added, update `ProductDetailScreen` line ~129 listener accordingly.

### 4.5 `lib/Bloc/Product/ProductBloc.dart`
Rewrite the `CreateProduct` handler to chain:
```dart
on<CreateProduct>((event, emit) async {
  emit(ProductLoading());
  ProductModel? created;
  try {
    created = await productRepository.addProduct(event.data);
  } catch (e) { emit(ProductError(e.toString())); return; }
  if (event.imageFile != null) {
    try {
      created = await productRepository.uploadImage(created.id, event.imageFile!);
    } catch (e) {
      emit(ProductCreatedImageFailed(created!, "Product created but image upload failed"));
      return;
    }
  }
  emit(ProductCreated(created));
});
```
Key point: create-failure and upload-failure are distinct states so the screen never re-submits a product that was actually created.

### 4.6 `lib/View/Product/AddProductScreen.dart`
- Imports: `dart:io`, `package:image_picker/image_picker.dart`.
- State: `File? _pickedImage;`
- New method mirroring `ProductDetailScreen._pickAndUploadImage` minus the dispatch:
  ```dart
  Future<void> _pickImage() async {
    final picked = await ImagePicker().pickImage(source: ImageSource.gallery, imageQuality: 80);
    if (picked != null) setState(() => _pickedImage = File(picked.path));
  }
  ```
- New UI block "Product Image" (place after the description field, before the submit button, ~line 243): preview container (`Image.file(_pickedImage!)` or the same grey `Icons.image_outlined` placeholder used by `ProductDetailScreen._imagePlaceholder`), plus "Pick Image" / "Remove" buttons.
- `_submit()` (~line 412): `context.read<ProductBloc>().add(CreateProduct(productData, imageFile: _pickedImage));`
- Listener (~line 78): keep `ProductCreated` → success snackbar + `pushAndRemoveUntil(ViewProductScreen)`; add `ProductCreatedImageFailed` → `WarningSnackBar` ("Product created but image upload failed — retry from product details") and still navigate to `ViewProductScreen` (the product exists; retry lives in `ProductDetailScreen`).

### 4.7 Codegen
`dart run build_runner build --delete-conflicting-outputs` (regenerates `ProductApi.g.dart`).

### 4.8 No changes
`ProductModel.dart` (imageUrl already parsed), `ProductDetailScreen.dart` (unless the optional `ProductImageUploaded` rename in 4.4 is taken), `main.dart` (ProductBloc already wired), backend.

## 5. Wiring

None — no new bloc/repo/api instance; existing `ProductBloc` provider in `main.dart` is reused.

## 6. Build order

1. `ProductApi.addProduct` → `Future<ProductModel>`; run build_runner.
2. `ProductRepository.addProduct` return type.
3. `ProductEvent.CreateProduct` (+`imageFile`), `ProductState` additions.
4. `ProductBloc` create-then-upload handler.
5. Fix any compile fallout from `ProductCreated` signature (grep shows only `AddProductScreen` listens for it; positional-optional ctor keeps it source-compatible).
6. `AddProductScreen` UI + submit + listener.
7. `flutter analyze`, then manual verification (§7).

## 7. Verification / test steps

1. Add product WITHOUT image → 201, `ProductCreated`, navigates; product listed; detail screen shows placeholder.
2. Add product WITH image → network log shows `POST /product/add` (JSON, 201 w/ body incl. `id`) then `POST /product/{id}/image` (multipart field `file`, 200); detail screen renders image from `imageUrl` (relative path resolved with `AppSetup.baseUrl`).
3. Partial failure: kill backend (or force 400) between the two calls → warning snackbar "created but image failed"; product exists WITHOUT image; retry upload from `ProductDetailScreen` succeeds.
4. Create failure (duplicate code / missing name) → error snackbar, NO product created, NO image call made, form preserved.
5. Remove-image button clears preview; submit then sends create only.
6. Regression: `ProductDetailScreen` upload flow and `UpdateProductScreen` (`ProductUpdated` listener) still work.
7. Large gallery photo → confirm `imageQuality: 80` keeps request under backend multipart limits (check `spring.servlet.multipart.max-file-size` if a 413/400 appears).

## 8. Risks / edge cases / decisions

- **DECISION (brief correction)**: backend `/product/add` already returns the created `Product`; the change is FE-only (`ProductApi.addProduct` void → `ProductModel`). No API contract change, so no risk to other clients.
- **DECISION — chain inside the bloc** (not screen-dispatched `UploadProductImage`): one loading cycle, no race with navigation, and a precise partial-failure state.
- **Partial failure semantics**: product without image is acceptable; user retries via detail screen. Do NOT auto-delete the product on upload failure.
- `ResponseEntity` error paths return empty bodies (403/500 `.build()`), so Dio errors carry no message — bloc falls back to `e.toString()`; acceptable.
- `ProductCreated` state signature change: keep positional-optional field to avoid breaking `state is ProductCreated` checks.
- `uploadImage` bloc handler still emits `ProductUpdated` (shared with the update flow); only rename to `ProductImageUploaded` if `ProductDetailScreen`'s listener is updated in the same commit.
- Backend `Product` JSON must deserialize into `ProductModel.fromJson` — it already does for `/view/{id}`/barcode responses, same entity serialization.
- iOS/Android gallery permissions: already proven working by `ProductDetailScreen`; no manifest/plist changes expected.

## 9. Definition of done

- [ ] `ProductApi.addProduct` returns `ProductModel`; `.g.dart` regenerated; repository/bloc updated.
- [ ] `AddProductScreen` shows image picker with preview + remove; submit chains create→upload via a single `CreateProduct(data, imageFile: ...)` event.
- [ ] All §7 scenarios pass on device/emulator against the running backend (with-image, without-image, both failure modes, regression on detail/update screens).
- [ ] `flutter analyze` clean; no backend source modified.
