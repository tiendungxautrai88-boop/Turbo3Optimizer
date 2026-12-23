# Turbo 3 Optimizer (peridot / Shizuku)

Ứng dụng tối ưu hóa cho **Redmi Turbo 3 (HyperOS China)** sử dụng **Shizuku** (không cần root), giao diện **Liquid Glass** (Jetpack Compose).

## Tính năng
- Mở khóa hiệu năng (Tắt/bật `com.xiaomi.joyose`)
- Hạ độ phân giải `1.5K -> FHD+` (`1080x2400`, `425dpi`)
- Ép tần số quét `120Hz`
- Whitelist thông báo Zalo (`dumpsys deviceidle` + `appops`)
- Quản lý & tắt Bloatware ROM China (có phân loại an toàn)
- Theo dõi pin, nhiệt độ SoC/Pin, RAM trống
- Reset toàn bộ về mặc định

## Yêu cầu & Cách dùng
1. Cài **Shizuku** và bật **Wireless Debugging** trên Redmi Turbo 3.
2. Bật **Autostart** và chọn **No restrictions** cho Turbo 3 Optimizer trong App info.
3. Mở project bằng **Android Studio**, bấm **Sync Now** → **Build** (hoặc `./gradlew assembleRelease`).
