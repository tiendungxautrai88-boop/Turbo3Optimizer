# Turbo 3 Optimizer (peridot / Shizuku)

Ứng dụng tối ưu hóa toàn diện cho **Redmi Turbo 3 (HyperOS China)** sử dụng **Shizuku** (không cần root), giao diện **Liquid Glass** kèm chuyển động mượt (Jetpack Compose).

## Tính năng chính (Phiên bản v2.7 — Tự động Dọn RAM & Xóa Bộ Nhớ Đệm, Phản hồi 0ms & Siêu Mát 4G/5G)
- **Tự động xóa bộ nhớ đệm theo chu kỳ (`AutoCacheInterval`):** Tự động quét & dọn sạch cache tạm hệ thống (`pm trim-caches`), `/data/local/tmp` và cache ngoài ứng dụng mạng xã hội/video theo lịch **Mỗi 6 giờ • Mỗi 12 giờ • Mỗi ngày** (0% hao pin chờ, không mất dữ liệu cá nhân).
- **Tự động giải phóng RAM thông minh 2 tầng (`AutoRamCleaner` + `ActivityManager`):**
  - Tầng hệ thống giới hạn tối đa 16 tiến trình đệm (thay vì 32–64 tiến trình ngốn RAM của HyperOS) để tự thu hồi RAM liên tục kể cả khi đã đóng app.
  - Trình canh ngưỡng tự động (**Tích cực >65% • Cân bằng >75% • Nhẹ nhàng >85%**) với `AlarmManager` 0% hao pin chờ + tự động khởi chạy lại sau khi reboot, bảo vệ tuyệt đối Zalo, Messenger, Ngân hàng & Game đang mở.
- **Phản hồi tức thì 0ms (`StateCache` + Optimistic Toggle):** Mở lại app hiển thị sẵn toàn bộ công tắc ngay lập tức (0ms), gạt công tắc ăn ngay không cần chờ đợi, đồng bộ Shizuku gộp 1 lệnh duy nhất (<0.25s) và triệt tiêu 100% lỗi *Quá thời gian (Timeout)*.
- **Tối ưu 4G/5G Đi Làm • Lướt Video • Chiến Game Mát Lạnh:** Hạ nhiệt Modem 5G thông minh, tắt dò quét Wi-Fi/BLE ngầm gây nóng & giật ping 200ms khi ra ngoài, chặn app rác hút băng thông di động nền.
- **Game Turbo Pro 2.0 (Công thức Vàng 90FPS & Mát Máy):**
  - Tự động nhận diện mọi tựa game đã cài (Liên Quân, PUBG, Genshin Impact, Honkai: Star Rail, Wuthering Waves, Tốc Chiến, Free Fire, CODM, FC Mobile, Roblox...).
  - 4 chế độ chuyên sâu dùng `Android GameManager` & `game_overlay`: **Mượt Mát 90FPS (Render 85% — mát hơn 120FPS tới 5–6°C)**, **120FPS Mát Cân Bằng**, **Bung Max 120FPS Esports**, **Siêu Mát 60FPS** + ổn định Ping 4G/5G + chặn thông báo & nút **Vào Game**.
- **Bộ 3 Làm mát chuyên sâu khi dùng hàng ngày:**
  - **Hạ nhiệt ngay 1 chạm** + **Chế độ Sài Máy Mát Mẻ** (`Cached Apps Freezer` 0% CPU nền + Quét động 60–120Hz).
  - **Hạ nhiệt Màn hình & GPU** (tắt làm mờ kính đa lớp nặng GPU của HyperOS khi xem video/lướt mạng xã hội).
  - **Bảo vệ Mát Máy Khi Vừa Sạc Vừa Sài** (chặn đồng bộ Cloud/tự cập nhật ngầm gây nóng ran lúc cắm sạc).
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
