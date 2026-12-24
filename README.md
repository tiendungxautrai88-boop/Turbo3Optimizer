# Turbo 3 Optimizer (peridot / Shizuku)

Ứng dụng tối ưu hóa toàn diện cho **Redmi Turbo 3 (HyperOS China)** sử dụng **Shizuku** (không cần root), giao diện **Liquid Glass** kèm chuyển động mượt (Jetpack Compose).

## Tính năng chính
- **Game Turbo Pro (Mượt 120FPS & Mát Máy):**
  - Tự động nhận diện mọi tựa game đã cài (Liên Quân, PUBG, Genshin Impact, Honkai: Star Rail, Wuthering Waves, Tốc Chiến, Free Fire, CODM, FC Mobile, Roblox...).
  - 3 chế độ chuyên sâu dùng `Android GameManager` & `game_overlay`: **Mượt & Mát** (hạ tải điểm ảnh GPU `0.85` giữ 120FPS & mát hơn 3–5°C), **Bung Max FPS 120Hz Esports**, **Siêu Mát & Tiết Kiệm Pin** + chặn thông báo khi chơi & nút **Vào Game** trực tiếp.
- **Hạ nhiệt & Làm mát máy khi dùng hàng ngày:**
  - Nút **Hạ nhiệt ngay 1 chạm** (tắt ép xung ngầm, cắt tiến trình ăn CPU nền, xả wakelock) + công tắc **Chế độ Sài Máy Mát Mẻ** (`Cached Apps Freezer` đưa CPU app nền về 0%, tần số quét động 60–120Hz).
- **Tối ưu ROM, Xóa bộ nhớ đệm & Siêu tiết kiệm pin:**
  - **Xóa bộ nhớ đệm & Giải phóng RAM** (`pm trim-caches`, dọn cache rác `/sdcard/Android/data/*/cache` & `/data/local/tmp` không mất dữ liệu) + **Tối ưu ROM sâu** (`sm fstrim` cho UFS 4.0 + biên dịch ART).
  - Công tắc **Siêu Tiết Kiệm Pin Ngầm** (tắt giữ 4G/5G chạy song song khi có Wi-Fi, tắt quét Wi-Fi/BLE/Log ngầm, bật Adaptive Battery).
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
