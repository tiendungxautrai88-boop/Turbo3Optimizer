package com.turbo3.optimizer.data

enum class SafetyLevel {
    SAFE_TO_DISABLE,
    CAUTION,
    DO_NOT_TOUCH
}

data class BloatwareApp(
    val packageName: String,
    val label: String,
    val safetyLevel: SafetyLevel,
    val note: String,
    val defaultSelected: Boolean = false
)

object BloatwareList {

    val items: List<BloatwareApp> = listOf(
        // Nhóm an toàn: Quảng cáo, theo dõi, dịch vụ nội địa Trung Quốc
        BloatwareApp(
            packageName = "com.miui.systemAdSolution",
            label = "System Ad Solution (MSA China)",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Module đẩy quảng cáo hệ thống trên HyperOS China",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.miui.msa.global",
            label = "MSA (System Ads Global)",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Dịch vụ quảng cáo hệ thống (nếu có)",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.miui.analytics",
            label = "MIUI Analytics",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Thu thập dữ liệu ngầm & gửi log quảng cáo",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.xiaomi.mipicks",
            label = "GetApps / Mi App Store",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Kho ứng dụng nội địa hay tự cập nhật & đẩy thông báo",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.android.browser",
            label = "Mi Browser China",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Trình duyệt mặc định nhiều tin tức rác tiếng Trung",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.miui.voiceassist",
            label = "XiaoAI Voice Assist",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Trợ lý ảo XiaoAI tiếng Trung chạy nền",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.miui.voicetrigger",
            label = "XiaoAI Voice Wakeup",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Nhận diện giọng nói đánh thức XiaoAI liên tục gây hao pin",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.miui.hybrid",
            label = "Quick Apps (Ứng dụng nhanh)",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Tự mở mini-app quảng cáo khi bấm link trên ROM China",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.miui.hybrid.accessory",
            label = "Quick Apps Accessory",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Thành phần phụ trợ của Quick Apps",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.mfashiongallery.emag",
            label = "Wallpaper Carousel (Tạp chí khóa)",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Tự tải ảnh màn hình khóa tiếng Trung ngầm",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.xiaomi.gamecenter",
            label = "Xiaomi Game Center China",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Trung tâm game nội địa (không ảnh hưởng Game Turbo)",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.miui.video",
            label = "Mi Video China",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Trình xem video nội địa nhiều quảng cáo"
        ),
        BloatwareApp(
            packageName = "com.miui.player",
            label = "Mi Music China",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Trình nghe nhạc nội địa nhiều nội dung online"
        ),
        BloatwareApp(
            packageName = "com.mipay.wallet",
            label = "Mi Wallet China",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Ví thanh toán & thẻ giao thông nội địa Trung Quốc"
        ),
        BloatwareApp(
            packageName = "com.miui.yellowpage",
            label = "Yellow Pages (Danh bạ vàng)",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Tra cứu số tổng đài nội địa Trung Quốc"
        ),
        BloatwareApp(
            packageName = "com.miui.bugreport",
            label = "Mi Feedback & Bug Report",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Ghi và gửi báo cáo lỗi nền"
        ),
        BloatwareApp(
            packageName = "com.miui.personalassistant",
            label = "App Vault (Màn hình -1)",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Bảng widget bên trái màn hình chính toàn tin tiếng Trung"
        ),

        // Nhóm cân nhắc
        BloatwareApp(
            packageName = "com.xiaomi.joyose",
            label = "Joyose",
            safetyLevel = SafetyLevel.CAUTION,
            note = "Giới hạn nhiệt & FPS game (cũng hỗ trợ SMS đám mây); tắt mở khóa FPS nhưng máy ấm hơn"
        ),
        BloatwareApp(
            packageName = "com.miui.daemon",
            label = "MIUI Daemon",
            safetyLevel = SafetyLevel.CAUTION,
            note = "Thu thập thống kê tải hệ thống; tắt giảm chạy ngầm nhưng nên theo dõi độ ổn định"
        ),
        BloatwareApp(
            packageName = "com.xiaomi.ab",
            label = "Xiaomi A/B Test",
            safetyLevel = SafetyLevel.CAUTION,
            note = "Dịch vụ thử nghiệm tính năng từ xa của Xiaomi"
        ),

        // Nhóm cấm đụng
        BloatwareApp(
            packageName = "com.miui.securitycenter",
            label = "Security Center",
            safetyLevel = SafetyLevel.DO_NOT_TOUCH,
            note = "Lõi quản lý pin, quyền hạn, Game Turbo — tắt sẽ treo máy (bootloop)"
        ),
        BloatwareApp(
            packageName = "com.android.systemui",
            label = "System UI",
            safetyLevel = SafetyLevel.DO_NOT_TOUCH,
            note = "Giao diện thanh trạng thái & màn hình khóa cốt lõi"
        ),
        BloatwareApp(
            packageName = "com.miui.powerkeeper",
            label = "Battery & Performance",
            safetyLevel = SafetyLevel.DO_NOT_TOUCH,
            note = "Dịch vụ quản lý pin hệ thống; không gỡ trực tiếp để tránh lỗi tần số quét"
        )
    )

    fun safeDefaults(): List<BloatwareApp> = items.filter { it.defaultSelected }
}
