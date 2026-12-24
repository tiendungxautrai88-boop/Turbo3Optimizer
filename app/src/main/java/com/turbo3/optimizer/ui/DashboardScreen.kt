package com.turbo3.optimizer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.turbo3.optimizer.InstalledAppItem
import com.turbo3.optimizer.core.ResetManager
import com.turbo3.optimizer.core.ShizukuHelper
import com.turbo3.optimizer.core.TurboCommands
import com.turbo3.optimizer.data.DeviceTweakState
import com.turbo3.optimizer.data.GameAppsList
import com.turbo3.optimizer.data.GameProfileMode
import com.turbo3.optimizer.data.NotificationAppsList
import com.turbo3.optimizer.data.SystemSnapshot
import com.turbo3.optimizer.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun DashboardScreen(
    shizukuConnected: Boolean,
    shizukuGranted: Boolean,
    snapshot: SystemSnapshot?,
    tweakState: DeviceTweakState?,
    installedLocalPackages: Set<String>,
    installedGames: List<InstalledAppItem>,
    currentTheme: AppThemeStyle,
    onSelectTheme: (AppThemeStyle) -> Unit,
    onRequestPermission: () -> Unit,
    onRefreshState: () -> Unit,
    onStatusMessage: (String) -> Unit,
    onOpenDevOptions: () -> Unit,
    onOpenGameTurbo: () -> Unit,
    onOpenVietnamize: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBloatware: () -> Unit
) {
    val colors = TurboColors
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "liquidBg")
    val shift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shift"
    )

    fun runAction(label: String, block: () -> Result<String>) {
        if (!ShizukuHelper.hasPermission()) {
            onRequestPermission()
            return
        }
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) { block() }
            busy = false
            result.fold(
                onSuccess = { detail ->
                    val msg = if (detail.isNotBlank() && detail.length < 90 && !detail.startsWith("OK")) {
                        "$label: $detail"
                    } else {
                        "$label thành công"
                    }
                    onStatusMessage(msg)
                    onRefreshState()
                },
                onFailure = { err ->
                    onStatusMessage("$label lỗi: ${err.message ?: "không rõ"}")
                    onRefreshState()
                }
            )
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { if (!busy) showResetConfirm = false },
            title = { Text("Khôi phục mặc định?") },
            text = {
                Text("Đưa Joyose, độ phân giải 1.5K, tần số quét và tốc độ hiệu ứng về mặc định của HyperOS.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        runAction("Khôi phục mặc định") { ResetManager.resetAll(restoreBloatware = false) }
                    }
                ) {
                    Text("Reset chuẩn")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            showResetConfirm = false
                            runAction("Khôi phục toàn bộ + Bloatware") { ResetManager.resetAll(restoreBloatware = true) }
                        }
                    ) {
                        Text("Bật lại cả Bloatware")
                    }
                    TextButton(onClick = { showResetConfirm = false }) {
                        Text("Hủy")
                    }
                }
            }
        )
    }

    LiquidBackground(shift = shift) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "TỐI ƯU HÓA TURBO 3 • v2.4",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.text
                        )
                        Text(
                            text = if (snapshot != null) {
                                "Máy: ${snapshot.deviceCodename} • RAM trống: ${snapshot.availableRamMb}/${snapshot.totalRamMb} MB"
                            } else {
                                "Đang đọc thông tin thiết bị..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.subtext
                        )
                    }
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = colors.accent
                        )
                    }
                }
            }

            // Thanh chọn Chủ đề Kính Lỏng Tiếng Việt
            item {
                GlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Giao diện Kính Lỏng: ${currentTheme.titleVi}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppThemeStyle.entries.forEach { style ->
                                val p = paletteFor(style)
                                val isSelected = style == currentTheme
                                Surface(
                                    color = if (isSelected) p.accent.copy(alpha = 0.22f) else Color.Transparent,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) p.accent else colors.glassBorder
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { onSelectTheme(style) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(p.accent)
                                        )
                                        Text(
                                            text = style.titleVi,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = colors.text
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Thẻ trạng thái Shizuku + Nhiệt độ Pin/SoC
            item {
                val borderColor by animateColorAsState(
                    targetValue = if (shizukuGranted) colors.accent.copy(alpha = 0.65f) else colors.warm.copy(alpha = 0.65f),
                    animationSpec = tween(400),
                    label = "statusBorder"
                )
                GlassCard(borderColor = borderColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = when {
                                    shizukuGranted -> "Shizuku: Đã cấp quyền"
                                    shizukuConnected -> "Shizuku: Đã chạy, cần quyền"
                                    else -> "Shizuku: Chưa kết nối"
                                },
                                fontWeight = FontWeight.SemiBold,
                                color = colors.text
                            )
                            val batTemp = snapshot?.batteryTempC?.let { "${it}°C" } ?: "--"
                            val maxZone = snapshot?.maxThermalZoneTempC?.let {
                                " • SoC: ${String.format(Locale.US, "%.1f°C", it)}"
                            }.orEmpty()
                            val chargeText = snapshot?.chargeWatts?.let {
                                String.format(Locale.US, "%.1fW", it)
                            } ?: "Không sạc"
                            Text(
                                text = "Pin: ${snapshot?.batteryLevel ?: "--"}% • $batTemp$maxZone • Sạc: $chargeText",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.subtext
                            )
                        }
                        if (!shizukuGranted) {
                            Button(onClick = onRequestPermission, enabled = !busy) {
                                Text("Cấp quyền")
                            }
                        } else {
                            OutlinedButton(onClick = onRefreshState, enabled = !busy) {
                                Text("Đồng bộ")
                            }
                        }
                    }
                }
            }

            // Cảnh báo bật Gỡ lỗi USB (Cài đặt bảo mật) trên Xiaomi để không bị chặn lệnh hệ thống
            if (shizukuGranted && tweakState != null && !tweakState.isUsbSecurityEnabled) {
                item {
                    GlassCard(borderColor = colors.warm.copy(alpha = 0.8f)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "⚠️ Cần bật: Gỡ lỗi USB (Cài đặt bảo mật)",
                                fontWeight = FontWeight.Bold,
                                color = colors.warm
                            )
                            Text(
                                text = "HyperOS chặn đổi độ phân giải, tắt Joyose/App rác & cấp quyền nền khi công tắc 'USB debugging (Security settings)' đang tắt.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.text
                            )
                            OutlinedButton(
                                onClick = onOpenDevOptions,
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Mở Tùy chọn nhà phát triển để bật ngay")
                            }
                        }
                    }
                }
            }

            // Khối Việt hóa ROM HyperOS China (Ngôn ngữ vi-VN, Múi giờ VN, Google/Gboard, Dọn chữ Trung)
            item {
                val isViActive = tweakState?.isVietnameseLocaleActive == true
                val isTzActive = tweakState?.isVietnamTimezoneActive == true
                val locInfo = tweakState?.systemLocales ?: "Chưa đồng bộ"

                GlassCard(borderColor = if (isViActive) colors.accent.copy(alpha = 0.6f) else colors.warm.copy(alpha = 0.5f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "Việt hóa điện thoại (ROM HyperOS China)",
                                fontWeight = FontWeight.Bold,
                                color = colors.text
                            )
                            val statusLine = buildString {
                                append("Ngôn ngữ: ")
                                append(if (isViActive) "Tiếng Việt ($locInfo)" else locInfo)
                                append(" • Giờ VN: ")
                                append(if (isTzActive) "GMT+7 Chuẩn" else (tweakState?.timezone ?: "--"))
                            }
                            Text(statusLine, style = MaterialTheme.typography.bodySmall, color = colors.subtext)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val knownPkgs = tweakState?.installedUserAndSystemPackages?.takeIf { it.isNotEmpty() }
                                        ?: installedLocalPackages
                                    runAction("Việt hóa toàn máy") {
                                        TurboCommands.applyVietnamTimezone()
                                        TurboCommands.enableGoogleBasicServices()
                                        TurboCommands.applySystemVietnameseLocale(knownPkgs)
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Việt hóa 1 chạm")
                            }
                            OutlinedButton(
                                onClick = onOpenVietnamize,
                                enabled = !busy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Trung tâm Việt hóa")
                            }
                        }
                    }
                }
            }

            // Khối nổi bật: Fix trễ thông báo Messenger, Zalo, FB, Telegram, Bank...
            item {
                val knownPkgs = tweakState?.installedUserAndSystemPackages?.takeIf { it.isNotEmpty() }
                    ?: installedLocalPackages
                val installedNotifApps = NotificationAppsList.items.filter { knownPkgs.contains(it.packageName) }
                val whitelistedCount = installedNotifApps.count {
                    tweakState?.whitelistedPackages?.contains(it.packageName) == true
                }

                GlassCard(borderColor = colors.accent.copy(alpha = 0.45f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "Fix trễ thông báo HyperOS China",
                                fontWeight = FontWeight.Bold,
                                color = colors.text
                            )
                            val sub = if (installedNotifApps.isNotEmpty()) {
                                "Phát hiện ${installedNotifApps.size} app (Messenger, Zalo, FB, Ngân hàng...) • Đã mở khóa: $whitelistedCount/${installedNotifApps.size}"
                            } else {
                                "Mở khóa chạy nền, Tự khởi chạy & Ngủ đông cho Messenger, Zalo, FB, Telegram, Gmail, Ngân hàng..."
                            }
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = colors.subtext)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val targets = if (installedNotifApps.isNotEmpty()) {
                                        installedNotifApps.map { it.packageName }
                                    } else {
                                        listOf(
                                            "com.facebook.orca",
                                            "com.facebook.katana",
                                            "com.zing.zalo",
                                            "org.telegram.messenger",
                                            "com.google.android.gm",
                                            "com.instagram.android"
                                        )
                                    }
                                    runAction("Fix nhanh thông báo") {
                                        TurboCommands.whitelistMultipleApps(targets).map { count ->
                                            "Đã mở khóa $count ứng dụng"
                                        }
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Fix tất cả ngay")
                            }
                            OutlinedButton(
                                onClick = onOpenNotifications,
                                enabled = !busy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Chọn từng App")
                            }
                        }
                    }
                }
            }

            item {
                SectionLabel("GAME TURBO PRO & HẠ NHIỆT LÀM MÁT")
            }

            // Khối nổi bật: GAME TURBO PRO (Mượt & Mát máy)
            item {
                val knownPkgs = tweakState?.installedUserAndSystemPackages?.takeIf { it.isNotEmpty() }
                    ?: installedLocalPackages
                val presetMatches = GameAppsList.presets.filter { knownPkgs.contains(it.packageName) }
                val activeGameLabels = if (installedGames.isNotEmpty()) {
                    installedGames.map { it.label }
                } else {
                    presetMatches.map { it.label }
                }
                val activeGamePkgs = if (installedGames.isNotEmpty()) {
                    installedGames.map { it.packageName }
                } else {
                    presetMatches.map { it.packageName }
                }

                GlassCard(borderColor = colors.accent.copy(alpha = 0.65f)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "🎮 Game Turbo Pro (Mượt 120FPS & Mát Máy)",
                                fontWeight = FontWeight.Bold,
                                color = colors.text
                            )
                            val gameSub = if (activeGameLabels.isNotEmpty()) {
                                "Đã nhận diện ${activeGameLabels.size} game (${activeGameLabels.take(3).joinToString()}) • Tối ưu Render GPU, RAM & Nhiệt độ"
                            } else {
                                "3 chế độ: Mượt & Mát (-3~5°C) • Bung Max FPS 120Hz • Siêu Mát Tiết Kiệm Pin"
                            }
                            Text(gameSub, style = MaterialTheme.typography.bodySmall, color = colors.subtext)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (activeGamePkgs.isEmpty()) {
                                        onOpenGameTurbo()
                                    } else {
                                        runAction("Game Turbo Mượt & Mát") {
                                            TurboCommands.applyGameTurboProfile(
                                                packages = activeGamePkgs,
                                                mode = GameProfileMode.COOL_SMOOTH,
                                                enableDnd = false
                                            )
                                        }
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Kích hoạt Mượt & Mát")
                            }
                            OutlinedButton(
                                onClick = onOpenGameTurbo,
                                enabled = !busy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Mở Game Turbo Pro")
                            }
                        }
                    }
                }
            }

            // Khối Hạ nhiệt & Làm mát máy tức thì
            item {
                val batTemp = snapshot?.batteryTempC
                val socTemp = snapshot?.maxThermalZoneTempC
                val isHot = (batTemp != null && batTemp >= 39f) || (socTemp != null && socTemp >= 58f)
                GlassCard(borderColor = if (isHot) colors.warm.copy(alpha = 0.75f) else colors.glassBorder) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = if (isHot) "❄️ Máy đang ấm/nóng — Cần hạ nhiệt" else "❄️ Làm mát & Giảm nhiệt độ máy",
                                    fontWeight = FontWeight.Bold,
                                    color = if (isHot) colors.warm else colors.text
                                )
                                Text(
                                    text = "Pin: ${batTemp?.let { "${it}°C" } ?: "--"} • SoC: ${socTemp?.let { String.format(Locale.US, "%.1f°C", it) } ?: "--"} • Cắt tiến trình ăn ngầm & hạ xung nhiệt",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.subtext
                                )
                            }
                            Button(
                                onClick = {
                                    runAction("Hạ nhiệt máy") { TurboCommands.coolDownDeviceNow() }
                                },
                                enabled = !busy
                            ) {
                                Text("Hạ nhiệt ngay")
                            }
                        }
                    }
                }
            }

            item {
                TweakSwitchCard(
                    title = "Chế độ Sài Máy Mát Mẻ (Cool Daily)",
                    subtitle = "Đóng băng CPU app nền (Freezer) + Chặn tự ép xung ngầm + Quét động 60-120Hz",
                    checked = tweakState?.isCoolDailyModeActive == true,
                    enabled = !busy,
                    onToggle = { checked ->
                        runAction("Chế độ Sài Máy Mát") { TurboCommands.setCoolDailyMode(checked) }
                    }
                )
            }

            item {
                SectionLabel("HIỆU NĂNG & MÀN HÌNH")
            }

            item {
                val joyoseSub = tweakState?.joyoseModeLabel?.let {
                    "Trạng thái: $it • Bypass giới hạn nhiệt & FPS game ROM nội địa"
                } ?: "Gỡ hoặc đóng băng sâu Joyose vượt khóa bảo vệ HyperOS"
                TweakSwitchCard(
                    title = "Mở khóa hiệu năng (Tắt Joyose)",
                    subtitle = joyoseSub,
                    checked = tweakState?.isJoyoseDisabled == true,
                    enabled = !busy,
                    onToggle = { checked ->
                        runAction("Joyose") { TurboCommands.setJoyoseDisabled(checked) }
                    }
                )
            }

            item {
                TweakSwitchCard(
                    title = "Hạ độ phân giải (1.5K → FHD+)",
                    subtitle = tweakState?.wmSizeRaw?.replace("\n", " • ")?.ifBlank { "1080x2400 (425dpi) giảm tải GPU" }
                        ?: "1080x2400 (425dpi) giảm tải GPU",
                    checked = tweakState?.isFhdPlusActive == true,
                    enabled = !busy,
                    onToggle = { checked ->
                        runAction("Đổi độ phân giải") { TurboCommands.setFhdPlusMode(checked) }
                    }
                )
            }

            item {
                TweakSwitchCard(
                    title = "Ép tần số quét 120Hz toàn cục",
                    subtitle = "Khóa min/peak/MIUI refresh rate ở 120Hz mượt mọi app",
                    checked = tweakState?.isForce120HzActive == true,
                    enabled = !busy,
                    onToggle = { checked ->
                        runAction("Ép 120Hz") { TurboCommands.force120Hz(checked) }
                    }
                )
            }

            item {
                SectionLabel("TỐI ƯU ROM, BỘ NHỚ ĐỆM & TIẾT KIỆM PIN")
            }

            item {
                TweakSwitchCard(
                    title = "Siêu Tiết Kiệm Pin Ngầm (Deep Battery)",
                    subtitle = "Ngắt 4G/5G chạy ngầm khi có Wi-Fi + Tắt quét Wi-Fi/BLE/Log + Adaptive Battery",
                    checked = tweakState?.isDeepBatterySaverActive == true,
                    enabled = !busy,
                    onToggle = { checked ->
                        runAction("Tiết kiệm pin sâu") { TurboCommands.setDeepBatterySaverMode(checked) }
                    }
                )
            }

            item {
                TweakSwitchCard(
                    title = "Tăng tốc chuyển cảnh (Animation 0.5x)",
                    subtitle = "Giảm một nửa độ trễ mở/đóng app trên HyperOS",
                    checked = tweakState?.isFastAnimationActive == true,
                    enabled = !busy,
                    onToggle = { checked ->
                        runAction("Tốc độ chuyển cảnh") { TurboCommands.setFastAnimations(checked) }
                    }
                )
            }

            item {
                TweakSwitchCard(
                    title = "Tắt RAM ảo (Memory Extension)",
                    subtitle = "Bảo vệ chip nhớ UFS 4.0 và giảm khựng đa nhiệm",
                    checked = tweakState?.isVirtualRamDisabled == true,
                    enabled = !busy,
                    onToggle = { checked ->
                        runAction("RAM ảo") { TurboCommands.setVirtualRamDisabled(checked) }
                    }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            runAction("Xóa bộ nhớ đệm") {
                                TurboCommands.cleanSystemCacheAndRam()
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Xóa bộ nhớ đệm")
                    }
                    OutlinedButton(
                        onClick = {
                            onStatusMessage("Đang tối ưu ROM, TRIM UFS 4.0 & ART (20–60 giây)...")
                            runAction("Tối ưu ROM sâu") {
                                TurboCommands.optimizeRomDeep()
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Tối ưu ROM & ART")
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenBloatware,
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Dọn Bloatware China")
                    }
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reset mặc định")
                    }
                }
            }
        }
    }
}

@Composable
fun LiquidBackground(
    shift: Float,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = TurboColors
    val bgColor by animateColorAsState(targetValue = colors.bg, animationSpec = tween(450), label = "bgAnim")
    val accentGlow by animateColorAsState(targetValue = colors.accent, animationSpec = tween(450), label = "accentAnim")
    val warmGlow by animateColorAsState(targetValue = colors.warm, animationSpec = tween(450), label = "warmAnim")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val alpha1 = if (colors.isLight) 0.16f else 0.23f
            val alpha2 = if (colors.isLight) 0.12f else 0.17f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentGlow.copy(alpha = alpha1), Color.Transparent),
                    center = Offset(size.width * (0.18f + 0.52f * shift), size.height * 0.16f),
                    radius = size.width * 0.78f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(warmGlow.copy(alpha = alpha2), Color.Transparent),
                    center = Offset(size.width * (0.85f - 0.45f * shift), size.height * 0.80f),
                    radius = size.width * 0.72f
                )
            )
        }
        content()
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = TurboColors.accent,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
fun GlassCard(
    borderColor: Color? = null,
    content: @Composable () -> Unit
) {
    val colors = TurboColors
    val actualBorder = borderColor ?: colors.glassBorder
    val sheen = if (colors.isLight) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.06f)
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(actualBorder, sheen)
            )
        ),
        modifier = Modifier.clip(RoundedCornerShape(18.dp)),
        content = content
    )
}

@Composable
private fun TweakSwitchCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val colors = TurboColors
    val activeBorder by animateColorAsState(
        targetValue = if (checked) colors.accent.copy(alpha = 0.55f) else colors.glassBorder,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cardBorder"
    )
    GlassCard(borderColor = activeBorder) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, color = colors.text)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.subtext)
            }
            Switch(checked = checked, onCheckedChange = onToggle, enabled = enabled)
        }
    }
}
