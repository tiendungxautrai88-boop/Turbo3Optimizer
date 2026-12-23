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
    onRequestPermission: () -> Unit,
    onRefreshState: () -> Unit,
    onStatusMessage: (String) -> Unit,
    onOpenBloatware: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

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
                onSuccess = {
                    onStatusMessage("$label thành công")
                    onRefreshState()
                },
                onFailure = { err ->
                    onStatusMessage("$label lỗi: ${err.message ?: "không rõ"}")
                }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TurboBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(TurboAccent.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * (0.2f + 0.5f * shift), size.height * 0.18f),
                    radius = size.width * 0.75f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(TurboWarm.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * (0.85f - 0.45f * shift), size.height * 0.78f),
                    radius = size.width * 0.7f
                )
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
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
                        Column(Modifier.weight(1f)) {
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

            item {
                TweakSwitchCard(
                    title = "Mở khóa hiệu năng (Tắt Joyose)",
                    subtitle = "Bypass giới hạn nhiệt & FPS trên ROM nội địa",
                    checked = tweakState?.isJoyoseDisabled == true,
                    enabled = !busy,
                    onToggle = { checked ->
                        runAction("Tắt/bật Joyose") { TurboCommands.setJoyoseDisabled(checked) }
                    }
                )
            }

            item {
                TweakSwitchCard(
                    title = "Hạ độ phân giải (1.5K → FHD+)",
                    subtitle = tweakState?.wmSizeRaw?.ifBlank { "1080x2400 khi bật" } ?: "1080x2400 khi bật",
                    checked = tweakState?.isFhdPlusActive == true,
                    enabled = !busy,
                    onToggle = { checked ->
                        runAction("Đổi độ phân giải") { TurboCommands.setFhdPlusMode(checked) }
                    }
                )
            }

            item {
                TweakSwitchCard(
                    title = "Ép tần số quét 120Hz",
                    subtitle = "Đặt min/user refresh rate quanh 120Hz",
                    checked = tweakState?.isForce120HzActive == true,
                    enabled = !busy,
                    onToggle = { checked ->
                        runAction("Ép 120Hz") { TurboCommands.force120Hz(checked) }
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
                            runAction("Whitelist Zalo") {
                                TurboCommands.whitelistNotificationApp("com.zing.zalo")
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Fix trễ Zalo")
                    }
                    OutlinedButton(
                        onClick = onOpenBloatware,
                        enabled = !busy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Bloatware")
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { runAction("Khôi phục mặc định") { ResetManager.resetAll() } },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reset toàn bộ về mặc định")
                }
            }
        }
    }
}

@Composable
private fun GlassCard(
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
