# D2C Food — Nền tảng đặt món & điều phối giao hàng (D2C F&B)

Android Kotlin + Jetpack Compose, Firebase Spark (Auth + Firestore, không Cloud Functions, không billing).

## Tính năng (Must M1–M13)
- Menu theo nhóm + tùy biến chọn 1/chọn nhiều, voucher %/tiền cố định.
- Giỏ hàng tách dòng theo cấu hình, tính tiền minh bạch (giảm giá không trừ phí ship).
- Báo giá ship theo địa chỉ + khoảng cách (Haversine / nhập km), COD & thanh toán trước (giả lập).
- Quán: chuông đơn mới, xác nhận, màn bếp nổi bật ghi chú, từ chối + hoàn tiền.
- Trạng thái quán (Mở/Bận/Đóng) + lịch, gọi shipper (mock), theo dõi giao hàng, notification từng mốc.
- Đánh giá 1–5 sao + nhận xét, đặt lại đơn.

## Cấu trúc
- `app/src/main/java/com/d2cfood/app/domain` — model + `PricingCalculator`, `VoucherValidator`, `HaversineCalculator` (pure, unit-tested).
- `app/src/main/java/com/d2cfood/app/data` — repository contracts + Firebase impl + demo fallback + `MockShippingProvider`.
- `app/src/main/java/com/d2cfood/app/ui` — Compose screens (Menu/Cart/Checkout/Orders/Tracking/Rating, Store owner dashboard).
- `firestore.rules` — rules §7.3 (3 state machine, money lock, P0-E).
- `firebase-tests/` — rules tests (mocha + emulator).

## Build (Android)
Yêu cầu JDK 17 và Android SDK. Tạo `local.properties`:
```
sdk.dir=D:/Android/Sdk
```
(forward slashes).

```powershell
$env:JAVA_HOME='D:\Android\jdk-17'; $env:ANDROID_HOME='D:\Android\Sdk'
gradle :app:testDebugUnitTest :app:assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`.

Hoặc mở project trong Android Studio → Run.

## Chạy app
- Nếu có `app/google-services.json`: dùng Firebase thật (Auth + Firestore).
- Nếu không: tự chuyển sang demo mode (in-memory) — UI vẫn chạy đầy đủ, dữ liệu không lưu.

## Unit test (domain)
```powershell
gradle :app:testDebugUnitTest
```
14 test: `PricingCalculatorTest`, `VoucherAndCartTest`, `ShippingAndOrderTest`.

## Firebase Emulator Suite (rules §7.4)
Cần Node + firebase-tools + JDK 21.

```powershell
# terminal 1
$env:JAVA_HOME='C:\Users\ADMIN\.gradle\jdks\eclipse_adoptium-21-amd64-windows.2'
firebase emulators:start --only firestore --project demo-d2cfood

# terminal 2
cd firebase-tests
npx mocha rules.test.js
```
29 test pass (§7.4.1–§7.4.4).

## Quirk đã biết
`get()/getAfter()` trên emulator trả object chỉ có `.data`/`.id` — không có `.exists`. Rules dùng `.data != null`.

## Giới hạn (Won't have)
Không có Cloud Functions, shipper thật, cổng thanh toán thật, server push, upload ảnh (Spark). Vận chuyển là mock; bản đồ là canvas fallback (VIETMAP SDK chưa tích hợp).
