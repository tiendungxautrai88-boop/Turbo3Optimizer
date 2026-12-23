package com.turbo3.optimizer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.turbo3.optimizer.core.ResetManager
import com.turbo3.optimizer.core.ShizukuHelper
import com.turbo3.optimizer.core.TurboCommands
import com.turbo3.optimizer.data.DeviceTweakState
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
    onRequestPermission: () -> Unit,
    onRefreshState: () -> Unit,
    onStatusMessage: (String) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBloatware: () -> Unit
) {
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
                            text = "TURBO 3 OPTIMIZER",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = TurboText
                        )
                        Text(
                            text = if (snapshot != null) {
                                "Device: ${snapshot.deviceCodename} • RAM trống: ${snapshot.availableRamMb}/${snapshot.totalRamMb} MB"
                            } else {
                                "Đang đọc thông tin thiết bị..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TurboSubtext
                        )
                    }
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = TurboAccent
                        )
                    }
                }
            }

            // Thẻ trạng thái Shizuku + Nhiệt độ Pin/SoC
            item {
                val borderColor by animateColorAsState(
                    targetValue = if (shizukuGranted) TurboAccent.copy(alpha = 0.65f) else TurboWarm.copy(alpha = 0.65f),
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
                                color = TurboText
                            )
                            val batTemp = snapshot?.batteryTempC?.let { "${it}°C" } ?: "--"
                            val maxZone = snapshot?.maxThermalZoneTempC?.let {
                                " • SoC: ${String.format(Locale.US, "%.1f°C", it)}"
                            }.orEmpty()
                            val chargeText = snapshot?.chargeWatts?.let {
                                String.format(Locale.US, "%.1fW", it)
                            } ?: "Off"
                            Text(
                                text = "Pin: ${snapshot?.batteryLevel ?: "--"}% • $batTemp$maxZone • Sạc: $chargeText",
                                style = MaterialTheme.typography.bodySmall,
                                color = TurboSubtext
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

            // Khối nổi bật: Fix trễ thông báo Messenger, Zalo, FB, Telegram, Bank...
            item {
                val knownPkgs = tweakState?.installedUserAndSystemPackages?.takeIf { it.isNotEmpty() }
                    ?: installedLocalPackages
                val installedNotifApps = NotificationAppsList.items.filter { knownPkgs.contains(it.packageName) }
                val whitelistedCount = installedNotifApps.count {
                    tweakState?.whitelistedPackages?.contains(it.packageName) == true
                }

                GlassCard(borderColor = TurboAccent.copy(alpha = 0.45f)) {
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
                                color = TurboText
                            )
                            val sub = if (installedNotifApps.isNotEmpty()) {
                                "Phát hiện ${installedNotifApps.size} app (Messenger, Zalo, FB, Bank...) • Đã whitelist: $whitelistedCount/${installedNotifApps.size}"
                            } else {
                                "Mở khóa chạy nền, AutoStart & Doze cho Messenger, Zalo, FB, Telegram, Gmail, Ngân hàng..."
                            }
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = TurboSubtext)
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
                SectionLabel("HIỆU NĂNG & MÀN HÌNH")
            }

            item {
                TweakSwitchCard(
                    title = "Mở khóa hiệu năng (Tắt Joyose)",
                    subtitle = "Gỡ/tắt giới hạn nhiệt & FPS game trên ROM nội địa (4 tầng fallback)",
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
                SectionLabel("MƯỢT HỆ THỐNG & TIẾT KIỆM PIN")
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
                    OutlinedButton(
                        onClick = {
                            runAction("Tối ưu pin & mạng ngầm") {
                                TurboCommands.applyHyperOsBatteryNetworkTune()
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Tắt quét & Log ngầm")
                    }
                    OutlinedButton(
                        onClick = {
                            onStatusMessage("Đang tối ưu ART (có thể mất 20–60 giây)...")
                            runAction("Biên dịch tối ưu ART") {
                                TurboCommands.runArtDexOptimization()
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Tối ưu ART (Mượt)")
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TurboBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(TurboAccent.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * (0.18f + 0.52f * shift), size.height * 0.16f),
                    radius = size.width * 0.78f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(TurboWarm.copy(alpha = 0.16f), Color.Transparent),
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
        color = TurboAccent,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
fun GlassCard(
    borderColor: Color = TurboGlassBorder,
    content: @Composable () -> Unit
) {
    Surface(
        color = TurboCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(borderColor, Color.White.copy(alpha = 0.06f))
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
    val activeBorder by animateColorAsState(
        targetValue = if (checked) TurboAccent.copy(alpha = 0.55f) else TurboGlassBorder,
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
                Text(title, fontWeight = FontWeight.SemiBold, color = TurboText)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TurboSubtext)
            }
            Switch(checked = checked, onCheckedChange = onToggle, enabled = enabled)
        }
    }
}
