# Turbo 3 Optimizer (peridot / Shizuku)

Ứng dụng tối ưu hóa toàn diện cho **Redmi Turbo 3 (HyperOS China)** sử dụng **Shizuku** (không cần root), giao diện **Liquid Glass** kèm chuyển động mượt (Jetpack Compose).

## Tính năng chính
- **Việt hóa điện thoại (ROM HyperOS China không cần Root):**
  - Ép ngôn ngữ **Tiếng Việt (`vi-VN,en-US`)** toàn hệ thống và `cmd locale set-app-locales` cho 100% ứng dụng đã cài (giữ `en-US` dự phòng để Cài đặt Xiaomi không bao giờ lỗi).
  - Đổi múi giờ chuẩn Việt Nam **`Asia/Ho_Chi_Minh` (GMT+7)** sửa lỗi lệch +1h Bắc Kinh.
  - Kích hoạt **Google Basic Services** ẩn trên ROM China, mở tải nhanh bàn phím **Gboard Tiếng Việt**, mở trình đổi bàn phím và ứng dụng **Chủ đề / Font chữ Xiaomi**.
  - **Xóa sạch chữ Trung Quốc trên màn hình:** Tắt nhanh màn hình `-1` (App Vault), Tạp chí khóa tiếng Trung, XiaoAI, thanh tìm kiếm Baidu/Sogou, Quick Apps.
- **5 Chủ đề Kính Lỏng Tiếng Việt:** *Băng Lam, Ngọc Lục Bảo, Tím Tinh Vân, Hổ Phách, Pha Lê Sáng* (lưu tự động, tối ưu font không cắt dấu tiếng Việt).
- **Fix trễ thông báo toàn diện (1 chạm hoặc chọn từng app):** Mở khóa chạy nền (Doze Whitelist + AppOps + MIUI AutoStart `10008` + Standby Bucket `active`) cho **Messenger, Facebook, Zalo, Telegram, Gmail, Instagram, Threads, Discord, WhatsApp, Shopee, TikTok, Grab, MoMo, VCB, MB Bank, Techcombank...** và tự động quét mọi app người dùng đã cài trên máy.
- **Mở khóa hiệu năng (`com.xiaomi.joyose`):** Hỗ trợ 4 tầng tắt/gỡ user 0 tương thích HyperOS Android 14/15 + đóng băng chạy nền nếu ROM khóa cứng.
- **Hạ độ phân giải `1.5K -> FHD+`:** `1080x2400` (`425dpi`) giảm tải GPU và nhiệt độ khi chơi game.
- **Ép tần số quét `120Hz` toàn cục:** Đồng bộ `min_refresh_rate`, `peak_refresh_rate`, `user_refresh_rate` và `miui_refresh_rate`.
- **Mượt hệ thống & Tiết kiệm pin:** Tăng tốc chuyển cảnh `0.5x`, tắt RAM ảo (Memory Extension bảo vệ UFS 4.0), tắt quét Wi-Fi/BLE & gửi log ngầm, ép biên dịch tối ưu ART (`bg-dexopt-job`).
- **Dọn Bloatware ROM China (23 gói):** Tự nhận diện trạng thái thực tế trên máy (*Đang bật / Đã tắt / Không có*), hỗ trợ tắt và khôi phục lại bất cứ lúc nào.
- **An toàn tuyệt đối:** Hộp thoại xác nhận Reset chuẩn hoặc khôi phục kèm toàn bộ Bloatware.

## Cách tải APK từ GitHub Actions (Không cần cài Android Studio)
1. Vào tab **Actions** trên GitHub repository này.
2. Chọn lần chạy mới nhất có dấu tích xanh (`✅`).
3. Kéo xuống cuối trang mục **Artifacts** → tải **`Turbo3Optimizer-debug-apk`** → giải nén lấy file `.apk` cài lên điện thoại.
