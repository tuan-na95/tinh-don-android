# Tính Đơn — Máy tính cộng tổng đơn hàng Android (có chụp ảnh OCR)

Ứng dụng Android tối giản giúp cộng tổng đơn hàng nhanh nhất, tích hợp chụp ảnh hóa đơn / tin nhắn / sổ ghi tay để tự động nhận diện số tiền và cộng vào đơn ngay trên thiết bị (offline 100%, không cần API key).

## Tải file APK cài trực tiếp

- **Tải ngay**: [TinhDon-v1.0.0.apk (37 MB)](https://github.com/tuan-na95/tinh-don-android/raw/main/releases/TinhDon-v1.0.0.apk)
- Hỗ trợ: Android 7.0 trở lên (`arm64-v8a`, `armeabi-v7a`).
- Cách cài: Tải file `.apk` về điện thoại → mở file → cho phép *"Cài đặt ứng dụng không rõ nguồn gốc"* nếu máy hỏi → Cài đặt.

## Tính năng chính

- **Cộng dồn đơn hàng cực nhanh**:
  - Phím tắt `000` (nhập `25` + `000` -> `25.000`).
  - Hỗ trợ nhân số lượng × đơn giá (ví dụ: `3 × 35.000 = 105.000`).
  - Hỗ trợ giảm giá / trừ tiền (`−`), xóa từng dòng, chạm vào dòng để sửa số tiền hoặc ghi chú, hoàn tác (`Hoàn tác`).
  - Hiển thị **Tổng đơn** cỡ lớn và **Tạm tính** ngay khi đang gõ.
- **Chụp ảnh để tính (CameraX + Google ML Kit OCR offline)**:
  - Chụp trực tiếp bằng camera trong app (có đèn flash) hoặc chọn ảnh từ thư viện (ảnh chụp màn hình Zalo/Messenger).
  - Tự động nhận diện các định dạng giá tiếng Việt: `45k`, `45.5k`, `45.000đ`, `1.250.000 VND`, `2 x 35.000`, `25k + 30k`.
  - Tự lọc bỏ ngày tháng, giờ, số điện thoại, phần trăm, mã hóa đơn.
  - Tự phát hiện dòng tổng (`Tổng cộng`, `Thành tiền`, `Khách đưa`, `Tiền thừa`...) và bỏ chọn mặc định để tránh cộng trùng.
  - Cho phép tick chọn/bỏ chọn hoặc sửa từng khoản trước khi bấm **Cộng vào đơn**.
- **Lưu lịch sử & Sao chép đơn**:
  - Lưu tối đa 50 đơn gần nhất trên máy, mở lại đơn cũ chỉ bằng 1 chạm.
  - Sao chép chi tiết đơn hàng dạng văn bản gọn đẹp để dán gửi Zalo/Messenger.

## Hướng dẫn build & cài đặt

```bash
# Chạy unit test
./gradlew testDebugUnitTest

# Build file APK debug
./gradlew assembleDebug
```

File APK sau khi build nằm tại:
`app/build/outputs/apk/debug/app-debug.apk`
