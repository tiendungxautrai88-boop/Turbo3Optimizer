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
        BloatwareApp(
            packageName = "com.miui.msa.global",
            label = "MSA (System Ads)",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Dịch vụ quảng cáo hệ thống",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.miui.systemAdSolution",
            label = "System Ad Solution",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Module đẩy quảng cáo HyperOS",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.miui.analytics",
            label = "Analytics",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Thu thập dữ liệu nền",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.xiaomi.mipicks",
            label = "GetApps China",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Kho ứng dụng nội địa",
            defaultSelected = true
        ),
        BloatwareApp(
            packageName = "com.android.browser",
            label = "Mi Browser",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Trình duyệt mặc định hay đẩy tin"
        ),
        BloatwareApp(
            packageName = "com.miui.voiceassist",
            label = "XiaoAI Voice Assist",
            safetyLevel = SafetyLevel.SAFE_TO_DISABLE,
            note = "Trợ lý giọng nói tiếng Trung"
        ),
        BloatwareApp(
            packageName = "com.xiaomi.joyose",
            label = "Joyose",
            safetyLevel = SafetyLevel.CAUTION,
            note = "Quản lý nhiệt & giới hạn FPS game; tắt có thể làm nóng máy"
        ),
        BloatwareApp(
            packageName = "com.miui.daemon",
            label = "MIUI Daemon",
            safetyLevel = SafetyLevel.CAUTION,
            note = "Telemetry hệ thống; nên test kỹ trước khi tắt"
        ),
        BloatwareApp(
            packageName = "com.miui.securitycenter",
            label = "Security Center",
            safetyLevel = SafetyLevel.DO_NOT_TOUCH,
            note = "Liên kết sâu với pin, quyền hạn và HyperOS"
        ),
        BloatwareApp(
            packageName = "com.android.systemui",
            label = "System UI",
            safetyLevel = SafetyLevel.DO_NOT_TOUCH,
            note = "Giao diện hệ thống cốt lõi"
        )
    )

    fun safeDefaults(): List<BloatwareApp> = items.filter { it.defaultSelected }
}
