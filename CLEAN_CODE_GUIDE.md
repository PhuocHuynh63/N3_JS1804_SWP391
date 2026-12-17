# Clean Code Guide — Spring Boot (Me&Be)

Tổng hợp từ các dự án Spring mẫu trên GitHub, áp dụng cụ thể cho `BE/Project_MeBe`.
Đi kèm `REFACTOR_NOTES.md` (nhật ký refactor). Mỗi mục có: **quy tắc → hiện trạng trong dự án → cách sửa**.

## Nguồn tham khảo

| Repo | Học được gì |
|---|---|
| [spring-projects/spring-petclinic](https://github.com/spring-projects/spring-petclinic) | Dự án mẫu chính thức: package theo tính năng, controller mỏng, ít abstraction thừa |
| [spring-projects/spring-modulith](https://github.com/spring-projects/spring-modulith) | Modular monolith: mỗi module 1 package gốc, API công khai nhỏ, `ApplicationModules.verify()` kiểm tra phụ thuộc, giao tiếp bằng event |
| [thombergs/buckpal](https://github.com/thombergs/buckpal) | Hexagonal / Clean Architecture: use case, port in/out, adapter web/persistence |
| [ddd-by-examples/library](https://github.com/ddd-by-examples/library) | DDD: logic nghiệp vụ nằm trong domain object, không nằm hết trong service |
| [abchau/spring-petclinic](https://github.com/abchau/spring-petclinic) | Cùng 1 bài toán viết theo Layered / Hexagonal / Clean / Onion để so sánh |
| [helpermethod/spring-boot-style-guide](https://github.com/helpermethod/spring-boot-style-guide) | Constructor injection, controller mỏng, DTO bất biến, unit test không cần Spring, AssertJ |

---

## 1. Controller mỏng — chỉ nhận request, gọi service, trả response

**Hiện trạng** (`catalog/controller/ProductController.java`): controller tự `new ObjectMapper()` để parse JSON, tự bọc `ResponseData`, trả `ResponseEntity<?>`, và 2 method copy-paste giống hệt nhau.

```java
// TRƯỚC
@PostMapping(value = "/create_product", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
public ResponseEntity<?> createProduct(@RequestPart("file") MultipartFile file, @RequestPart("product") String productJson) {
    ObjectMapper objectMapper = new ObjectMapper();
    ProductRequest request;
    try { request = objectMapper.readValue(productJson, ProductRequest.class); }
    catch (IOException e) { return new ResponseEntity<>("Invalid product JSON", HttpStatus.BAD_REQUEST); }
    ResponseData responseData = new ResponseData();
    boolean isSuccess = productService.createProduct(file, request);
    responseData.setData(isSuccess);
    return new ResponseEntity<>(responseData, HttpStatus.OK);
}
```

```java
// SAU — Spring tự parse part JSON (FE gửi part "product" với Content-Type application/json),
// @Valid kiểm tra dữ liệu, lỗi do GlobalExceptionHandler xử lý
@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
@ResponseStatus(HttpStatus.CREATED)
ProductResponse create(@RequestPart("file") MultipartFile file,
                       @RequestPart("product") @Valid ProductRequest request) {
    return productService.create(file, request);
}
```

Quy tắc:
- Không có `try/catch`, `if` nghiệp vụ, `new ObjectMapper()` trong controller.
- Trả về DTO cụ thể, không dùng `ResponseEntity<?>` / `boolean` / `String "Product deleted"`.
- Dùng `@ResponseStatus` (201 khi tạo, 204 khi xóa) thay vì luôn trả 200.

## 2. Thiết kế URL REST

**Hiện trạng**: `/update_product={id}`, `/delete/product_id={id}`, `/list_subcate={slug}`, và **8 endpoint sắp xếp riêng** (`/list/price_asc`, `/list/price_desc`, `/list/acs_name`, `/list/create_at_desc`...).

| Trước | Sau |
|---|---|
| `POST /product/create_product` | `POST /products` |
| `PUT /product/update_product={id}` | `PUT /products/{id}` |
| `DELETE /product/delete/product_id={id}` | `DELETE /products/{id}` |
| `PUT /product/update_status/product_id={id}` | `PATCH /products/{id}/status` |
| `GET /product/list_subcate={slug}` | `GET /products?subCategory={slug}` |
| 8 endpoint `/list/...` + `/search` | `GET /products?name=&minPrice=&maxPrice=&sort=price,desc&page=0&size=20` |

```java
// 1 endpoint thay cho 9 endpoint — kết hợp với mục 1.7 trong REFACTOR_NOTES (Specification)
@GetMapping
Page<ProductResponse> search(ProductFilter filter,
                             @PageableDefault(size = 20, sort = "createdAt", direction = DESC) Pageable pageable) {
    return productService.search(filter, pageable);
}

public record ProductFilter(String name, String subCategory, BigDecimal minPrice, BigDecimal maxPrice) {}
```

Quy tắc: danh từ số nhiều, id nằm trong path (`/{id}`), lọc/sắp xếp/phân trang bằng query param, động từ do HTTP method thể hiện.
⚠️ Đổi URL phải sửa FE cùng lúc → làm theo từng module, có thể giữ URL cũ song song một thời gian.

## 3. Service: một method = một việc, không phải "god class"

**Hiện trạng**: `UserService` 566 dòng, `OrderService` 383 dòng với **12 dependency**, `createOrder` dài ~70 dòng làm 6 việc (lấy user, set guest, sinh mã, lưu order, lưu detail + cập nhật kho, lưu payment, gửi mail). Có `// <editor-fold>` để giấu code dài, biến `check` vô nghĩa, trả `boolean` luôn `true`.

```java
// SAU — method chính đọc như một đoạn văn, chi tiết đẩy xuống method private / class khác
@Transactional
public OrderResponse createOrder(OrderRequest request) {
    Order order = Order.place(resolveCustomer(request), request.shipAddress(), generateOrderCode());
    request.items().forEach(item -> order.addItem(productService.reserve(item.productId(), item.quantity())));
    orderRepository.save(order);
    paymentService.createFor(order, request.paymentMethod(), request.transactionReference());
    events.publishEvent(new OrderPlaced(order.getId()));   // mail gửi ở listener, không chặn transaction
    return orderMapper.toResponse(order);
}
```

Quy tắc:
- Method public ≤ ~20 dòng; nếu cần `editor-fold` hoặc comment `// bước 1, bước 2` → tách method.
- Class > ~300 dòng hoặc > 6–7 dependency → tách theo use case (vd. `OrderPlacementService`, `OrderCancellationService`, `OrderQueryService`).
- Không trả `boolean` báo thành công — thất bại thì **ném exception**, thành công thì trả dữ liệu.
- **Giá tiền tính ở server** (`product.getPrice()`), không lấy `item.getPrice()` / `totalAmount` từ client.
- Việc phụ (gửi mail, ghi log) tách bằng `ApplicationEventPublisher` + `@TransactionalEventListener` (bước đầu của Phase 4).

## 4. Logic nghiệp vụ đặt trong entity (rich domain model)

**Hiện trạng**: service tự cộng trừ `totalSold`, `quantity`, set `ProductStatus.IN_STOCK` ở nhiều chỗ (`saveOrderDetails`, `cancelOrderDetails`, `ProductService`...).

```java
// SAU — quy tắc kho nằm 1 chỗ duy nhất, service chỉ gọi
@Entity
public class Product {
    public void sell(int qty) {
        if (qty > quantity) throw new AppException(ErrorCode.PRODUCT_OUT_OF_STOCK);
        quantity -= qty;
        totalSold += qty;
        status = quantity == 0 ? ProductStatus.OUT_OF_STOCK : ProductStatus.IN_STOCK;
    }

    public void restock(int qty) {
        quantity += qty;
        totalSold -= qty;
        status = ProductStatus.IN_STOCK;
    }
}
```

Quy tắc: entity bỏ setter công khai dần dần, thay bằng method có tên nghiệp vụ (`order.cancel()`, `product.sell(n)`, `voucher.apply(total)`).

## 5. DTO: dùng `record` + validation

**Hiện trạng**: 47 DTO là class Lombok `@Data` (có setter, mutable), hầu như không có annotation validation nên dữ liệu sai đi thẳng xuống service.

```java
public record CreateAddressRequest(
        @NotBlank @Size(max = 100) String title,
        @NotBlank String address) {}

public record ProductSummaryResponse(int id, String name, BigDecimal price, String image) {}
```

- Request/response DTO = `record` (bất biến, ngắn, có sẵn equals/toString). Dự án đã bắt đầu ở Phase 1 (`ProductSummaryResponse`).
- ModelMapper hỗ trợ record kém và lỗi lúc runtime → nên chuyển sang **MapStruct** (lỗi map phát hiện lúc compile) hoặc map tay bằng static factory `ProductResponse.from(product)`.
- Tên rõ chiều dữ liệu: `XxxRequest`, `XxxResponse`; không trả entity ra API.

## 6. Xử lý lỗi thống nhất — `ProblemDetail` (RFC 9457)

**Hiện trạng**:
- `AppException` **luôn trả 400**, kể cả "không tồn tại" (đáng ra 404) hay "đã tồn tại" (409).
- `ErrorCode` trộn tiếng Anh/Việt, tên không thống nhất (`Address_NO_EXIST`, `PRODUCT_QUANTITY_NOT_OUT` = "đã hết hàng"), có mã trùng nghĩa (`SUB_CATEGORY_NO_EXIST` / `SUB_CATEGORY_ID_NO_EXIST`), mã không dùng (`PRODUCT_SKU_NO_EXIST`, `INVENTORY_NO_EXIST`...).
- `handleRuntimeException` nuốt lỗi, **không log** → lỗi 500 không biết nguyên nhân.
- Lỗi validate chỉ trả lỗi của 1 field.

```java
public enum ErrorCode {
    PRODUCT_NOT_FOUND(HttpStatus.NOT_FOUND, "Sản phẩm không tồn tại"),
    PRODUCT_OUT_OF_STOCK(HttpStatus.CONFLICT, "Sản phẩm đã hết hàng"),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "Email đã tồn tại"),
    ...;
    private final HttpStatus status;
    private final String message;
}

@RestControllerAdvice
@Slf4j
class GlobalExceptionHandler {
    @ExceptionHandler(AppException.class)
    ProblemDetail handleApp(AppException e) {
        ErrorCode code = e.getErrorCode();
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(code.getStatus(), code.getMessage());
        pd.setProperty("code", code.name());
        return pd;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleValidation(MethodArgumentNotValidException e) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ");
        pd.setProperty("errors", e.getFieldErrors().stream()
                .collect(Collectors.toMap(FieldError::getField, FieldError::getDefaultMessage, (a, b) -> a)));
        return pd;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception e) {
        log.error("Unexpected error", e);                         // luôn log lỗi 500
        return ProblemDetail.forStatus(HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
```

Quy tắc: đặt tên `<ĐỐI_TƯỢNG>_<TÌNH_TRẠNG>` (`*_NOT_FOUND`, `*_ALREADY_EXISTS`, `*_INVALID`), 1 ngôn ngữ cho message, mỗi mã gắn sẵn HTTP status.
⚠️ Đổi format lỗi ảnh hưởng FE (`message`, `status`) → thống nhất với FE trước, hoặc giữ `ApiResponse` nhưng sửa status code cho đúng.

## 7. Response wrapper

**Hiện trạng**: có 2 lớp bọc (`ResponseData` cũ + `ApiResponse`) và `GlobalResponseAdvice` tự bọc mọi response, kể cả `String`.
**Đề xuất**: chỉ giữ `ApiResponse`, xóa `ResponseData`; controller trả DTO thô và để advice bọc (hoặc bỏ hẳn advice, trả DTO/`Page` trực tiếp như petclinic — phải đổi FE). Không trộn 2 kiểu.

## 8. Interface và tên class

**Hiện trạng**: mọi service có interface `IXxxService` + 1 class impl duy nhất; module khác lại inject thẳng class (`OrderService` dùng `UserService`, `ProductService` chứ không dùng interface).

- Tiền tố `I` không phải quy ước Java → `ProductService` (interface) / `ProductServiceImpl`, hoặc bỏ interface nếu chỉ có 1 implementation (YAGNI — Mockito mock được class).
- Giữ interface **chỉ ở ranh giới module** (port theo kiểu buckpal / Spring Modulith): vd. `order` chỉ được gọi `catalog.ProductApi`, không đụng `ProductRepository` của `catalog`.
- Đặt tên method theo nghiệp vụ, đúng chính tả: `getListProductByPriceAcs` → `search(filter, pageable)`, `sortCreatAtAsc` → bỏ, `saveGuessUserAddress` → `saveGuestAddress`, `code_order` → `orderCode` (camelCase).

## 9. Ranh giới module (Spring Modulith)

**Hiện trạng**: đã chia module (Phase 0) nhưng `order` inject 12 bean của `user`, `catalog`, `payment`, `notification`, gồm cả repository của module khác.

```java
// test kiểm tra kiến trúc — fail khi module gọi vào phần nội bộ của module khác
class ModularityTests {
    @Test
    void verifyModules() {
        ApplicationModules.of(ProjectMeBeApplication.class).verify();
    }
}
```

Bước làm: (1) thêm `spring-modulith-starter-core` + test trên, (2) mỗi module lộ ra 1 API nhỏ ở package gốc, đưa phần còn lại vào `internal`, (3) thay gọi trực tiếp bằng event khi không cần kết quả trả về (gửi mail, cập nhật wishlist).

## 10. Cấu hình, thời gian, log

- Nhóm config bằng `@ConfigurationProperties` + `record` (đã làm cho VNPay — làm tiếp cho JWT, CORS, frontend-url) thay vì rải `@Value`.
- `java.util.Date` (34 chỗ `new Date()`) → `Instant` / `LocalDateTime`; dùng `@CreationTimestamp` / `@UpdateTimestamp` (hoặc JPA Auditing `@CreatedDate`) thay vì `new Date()` trong mọi service.
- Log bằng `@Slf4j` (`log.info("Order {} created", code)`), không `System.out.println` / `e.printStackTrace()` (hiện còn 13 chỗ); không log mật khẩu, OTP, token.
- `spring.jpa.show-sql=true` chỉ bật ở profile `dev`, không bật mặc định.

## 11. Comment và format

- Xóa comment thừa nhắc lại code (`// Delete product by id` trên `deleteProduct(id)`), code chết, `// chua can`, `// chua them vao`, khối `/** Request from Client */`.
- Comment giải thích **tại sao**, không phải **cái gì** (giữ kiểu `// Chỉ cho phép hủy khi đơn đang ở các trạng thái này`).
- Bỏ `<editor-fold>` — dấu hiệu method quá dài.
- Thống nhất format bằng plugin: [Spotless](https://github.com/diffplug/spotless) + google-java-format/palantir chạy lúc `mvn verify`.

## 12. Test

- Unit test không cần Spring: JUnit 5 + Mockito + AssertJ (dự án đã làm đúng ở Phase 0).
- Đặt tên theo hành vi: `cancelOrder_whenDelivered_throwsOrderNotCancellable()`; viết theo khung `// given / when / then`.
- Test slice: `@WebMvcTest` cho controller (URL, validation, mã lỗi), `@DataJpaTest` cho repository; Testcontainers cho integration test.
- Mỗi lần sửa bug → thêm 1 test hồi quy trước khi sửa.

---

## Thứ tự áp dụng đề xuất

Gói theo các phase trong `REFACTOR_NOTES.md`, mỗi bước 1 PR nhỏ, test xanh trước khi merge.

1. ✅ **Dọn rẻ, không đổi API** (nhánh `refactor/clean-code-step1`): comment thừa, code chết, `editor-fold`, import thừa, tên biến/method sai, ErrorCode không dùng, `System.out`/`printStackTrace` → `@Slf4j`, log lỗi 500. (mục 8 phần tên, 10, 11)
2. **Lỗi & validation**: `ErrorCode` có HTTP status, trả tất cả lỗi field, gộp `ResponseData` vào `ApiResponse`. (mục 6, 7) — báo FE trước.
   Kèm `Date` → `Instant`/`LocalDateTime`: **đổi format ngày trong JSON** nên phải làm cùng FE. Spotless: format lại toàn bộ code → làm thành 1 PR riêng khi không ai đang có nhánh dở.
3. **Phase 1 còn lại**: logic kho trong entity + UPDATE có điều kiện, `@Version`, API tìm kiếm phân trang thay 9 endpoint sort. (mục 2, 4)
4. **Phase 2 Security**: giá tính ở server, JWT có role/exp. (mục 3)
5. **Tách service lớn + ranh giới module**: `OrderService`, `UserService`; Spring Modulith test; event cho mail. (mục 3, 9)
6. **DTO record + MapStruct** theo từng module. (mục 5)
7. **Đổi URL REST** theo từng module, sửa FE cùng lúc. (mục 1, 2)
