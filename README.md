# Turbo 3 Optimizer (peridot / Shizuku)

Ứng dụng tối ưu hóa toàn diện cho **Redmi Turbo 3 (HyperOS China)** sử dụng **Shizuku** (không cần root), giao diện **Liquid Glass** kèm chuyển động mượt (Jetpack Compose).

## Tính năng chính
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
