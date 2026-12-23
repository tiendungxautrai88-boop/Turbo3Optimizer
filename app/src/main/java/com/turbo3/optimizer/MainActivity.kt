package com.turbo3.optimizer

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.turbo3.optimizer.core.ShizukuHelper
import com.turbo3.optimizer.core.TurboCommands
import com.turbo3.optimizer.data.*
import com.turbo3.optimizer.ui.DashboardScreen
import com.turbo3.optimizer.ui.GlassCard
import com.turbo3.optimizer.ui.LiquidBackground
import com.turbo3.optimizer.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private enum class ActiveScreen {
    DASHBOARD,
    NOTIFICATIONS,
    BLOATWARE
}

data class InstalledAppItem(
    val packageName: String,
    val label: String,
    val category: String,
    val isPreset: Boolean
)

class MainActivity : ComponentActivity() {

    private val shizukuConnectedState = mutableStateOf(false)
    private val shizukuGrantedState = mutableStateOf(false)
    private val tweakState = mutableStateOf<DeviceTweakState?>(null)
    private val snapshotState = mutableStateOf<SystemSnapshot?>(null)
    private val localPackagesState = mutableStateOf<Set<String>>(emptySet())
    private val userAppsState = mutableStateOf<List<InstalledAppItem>>(emptyList())

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread {
            syncShizukuFlags()
            if (ShizukuHelper.hasPermission()) refreshAll()
        }
    }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread {
            shizukuConnectedState.value = false
            shizukuGrantedState.value = false
            tweakState.value = null
        }
    }
    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { code, res ->
        if (code == ShizukuHelper.REQUEST_CODE) {
            runOnUiThread {
                val granted = res == PackageManager.PERMISSION_GRANTED
                shizukuGrantedState.value = granted
                if (granted) refreshAll()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)

        val prefs = getSharedPreferences("turbo3_prefs", MODE_PRIVATE)

        setContent {
            var themeName by rememberSaveable {
                mutableStateOf(
                    prefs.getString("theme_style", AppThemeStyle.BANG_LAM.name)
                        ?: AppThemeStyle.BANG_LAM.name
                )
            }
            val currentTheme = runCatching { AppThemeStyle.valueOf(themeName) }
                .getOrDefault(AppThemeStyle.BANG_LAM)

            Turbo3Theme(themeStyle = currentTheme) {
                val colors = TurboColors
                var screenName by rememberSaveable { mutableStateOf(ActiveScreen.DASHBOARD.name) }
                val currentScreen = runCatching { ActiveScreen.valueOf(screenName) }
                    .getOrDefault(ActiveScreen.DASHBOARD)

                val connected by shizukuConnectedState
                val granted by shizukuGrantedState
                val state by tweakState
                val snapshot by snapshotState
                val localPackages by localPackagesState
                val userApps by userAppsState

                LaunchedEffect(granted) {
                    refreshAll()
                }

                BackHandler(enabled = currentScreen != ActiveScreen.DASHBOARD) {
                    screenName = ActiveScreen.DASHBOARD.name
                }

                Surface(modifier = Modifier.fillMaxSize(), color = colors.bg) {
                    Crossfade(targetState = currentScreen, label = "screenTransition") { screen ->
                        when (screen) {
                            ActiveScreen.NOTIFICATIONS -> NotificationFixSheet(
                                userApps = userApps,
                                tweakState = state,
                                onBack = { screenName = ActiveScreen.DASHBOARD.name },
                                onRequestPermission = ::promptShizukuOrToast,
                                onDone = { msg ->
                                    showToast(msg)
                                    refreshAll()
                                }
                            )

                            ActiveScreen.BLOATWARE -> BloatwareSheet(
                                tweakState = state,
                                localPackages = localPackages,
                                onBack = { screenName = ActiveScreen.DASHBOARD.name },
                                onRequestPermission = ::promptShizukuOrToast,
                                onDone = { msg ->
                                    showToast(msg)
                                    refreshAll()
                                }
                            )

                            ActiveScreen.DASHBOARD -> DashboardScreen(
                                shizukuConnected = connected,
                                shizukuGranted = granted,
                                snapshot = snapshot,
                                tweakState = state,
                                installedLocalPackages = localPackages,
                                currentTheme = currentTheme,
                                onSelectTheme = { style ->
                                    themeName = style.name
                                    prefs.edit().putString("theme_style", style.name).apply()
                                },
                                onRequestPermission = ::promptShizukuOrToast,
                                onRefreshState = { refreshAll() },
                                onStatusMessage = ::showToast,
                                onOpenNotifications = { screenName = ActiveScreen.NOTIFICATIONS.name },
                                onOpenBloatware = { screenName = ActiveScreen.BLOATWARE.name }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun promptShizukuOrToast() {
        if (!ShizukuHelper.isAvailable()) {
            showToast("Mở Shizuku và bật Wireless Debugging trước", long = true)
        } else {
            ShizukuHelper.requestPermission()
        }
    }

    private fun showToast(msg: String, long: Boolean = false) {
        Toast.makeText(
            this,
            msg,
            if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        ).show()
    }

    private fun syncShizukuFlags() {
        shizukuConnectedState.value = ShizukuHelper.isAvailable()
        shizukuGrantedState.value = ShizukuHelper.hasPermission()
    }

    private fun loadLocalInstalledApps(): Pair<Set<String>, List<InstalledAppItem>> {
        val pm = packageManager
        val apps = runCatching {
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
        }.getOrDefault(emptyList())

        val pkgSet = apps.map { it.packageName }.toSet()
        val presetMap = NotificationAppsList.items.associateBy { it.packageName }

        val merged = mutableListOf<InstalledAppItem>()
        // 1. Đưa toàn bộ app trong danh sách gợi ý đang có trên máy lên đầu
        for (preset in NotificationAppsList.items) {
            if (pkgSet.contains(preset.packageName)) {
                merged += InstalledAppItem(
                    packageName = preset.packageName,
                    label = preset.label,
                    category = preset.category,
                    isPreset = true
                )
            }
        }
        // 2. Bổ sung mọi ứng dụng người dùng tự cài khác trên máy để không sót bất kỳ app nào
        for (info in apps) {
            val pkg = info.packageName
            if (pkg == packageName || presetMap.containsKey(pkg)) continue
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            if (!isSystem) {
                val appLabel = runCatching { pm.getApplicationLabel(info).toString() }
                    .getOrDefault(pkg)
                merged += InstalledAppItem(
                    packageName = pkg,
                    label = appLabel,
                    category = "Ứng dụng đã cài khác",
                    isPreset = false
                )
            }
        }
        return pkgSet to merged
    }

    private fun refreshAll() {
        syncShizukuFlags()
        lifecycleScope.launch {
            val (localPkgs, mergedApps) = withContext(Dispatchers.IO) {
                loadLocalInstalledApps()
            }
            localPackagesState.value = localPkgs
            userAppsState.value = mergedApps

            snapshotState.value = withContext(Dispatchers.IO) {
                SystemMonitor.readSnapshot(this@MainActivity)
            }
            if (!ShizukuHelper.hasPermission()) return@launch
            val res = withContext(Dispatchers.IO) { StateChecker.checkState() }
            res.fold(
                onSuccess = { tweakState.value = it },
                onFailure = { err ->
                    showToast("Lỗi đồng bộ trạng thái: ${err.message}")
                }
            )
        }
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        super.onDestroy()
    }
}

@Composable
private fun NotificationFixSheet(
    userApps: List<InstalledAppItem>,
    tweakState: DeviceTweakState?,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onDone: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showAllInstalled by rememberSaveable { mutableStateOf(true) }

    // Nếu máy chưa quét được app nào qua PackageManager thì hiển thị toàn bộ danh sách mẫu
    val displaySource = remember(userApps, showAllInstalled) {
        if (userApps.isEmpty()) {
            NotificationAppsList.items.map {
                InstalledAppItem(it.packageName, it.label, it.category, isPreset = true)
            }
        } else if (showAllInstalled) {
            userApps
        } else {
            userApps.filter { it.isPreset }
        }
    }

    val filteredApps = remember(displaySource, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) displaySource
        else displaySource.filter {
            it.label.lowercase().contains(q) ||
                it.packageName.lowercase().contains(q) ||
                it.category.lowercase().contains(q)
        }
    }

    val selected = remember(displaySource) {
        mutableStateMapOf<String, Boolean>().apply {
            val presetDefaults = NotificationAppsList.items.associate { it.packageName to it.defaultSelected }
            displaySource.forEach { app ->
                put(app.packageName, presetDefaults[app.packageName] ?: app.isPreset)
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "notifBg")
    val shift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000), RepeatMode.Reverse),
        label = "notifShift"
    )

    val colors = TurboColors
    LiquidBackground(shift = shift) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Fix trễ thông báo toàn diện",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.text
                    )
                    Text(
                        "Chống ngủ đông + Tự khởi chạy + Ưu tiên chạy nền",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.subtext
                    )
                }
                TextButton(onClick = onBack, enabled = !busy) { Text("Đóng") }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Tìm Messenger, Zalo, Facebook, Ngân hàng...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        filteredApps.forEach { selected[it.packageName] = true }
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Chọn tất cả")
                }
                OutlinedButton(
                    onClick = {
                        filteredApps.forEach { selected[it.packageName] = false }
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Bỏ chọn")
                }
                FilterChip(
                    selected = showAllInstalled,
                    onClick = { showAllInstalled = !showAllInstalled },
                    label = { Text(if (showAllInstalled) "Mọi app" else "Gợi ý") }
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    val isWhitelisted = tweakState?.whitelistedPackages?.contains(app.packageName) == true
                    GlassCard(
                        borderColor = if (isWhitelisted) colors.accent.copy(alpha = 0.55f) else colors.glassBorder
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selected[app.packageName] == true,
                                enabled = !busy,
                                onCheckedChange = { selected[app.packageName] = it }
                            )
                            Column(Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(app.label, fontWeight = FontWeight.SemiBold, color = colors.text)
                                    if (isWhitelisted) {
                                        Text(
                                            "• Đã tối ưu",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.accent
                                        )
                                    }
                                }
                                Text(
                                    "${app.category} • ${app.packageName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.subtext
                                )
                            }
                        }
                    }
                }
            }

            val selectedTargets = displaySource.filter { selected[it.packageName] == true }
            Button(
                enabled = !busy,
                onClick = {
                    if (!ShizukuHelper.hasPermission()) {
                        onRequestPermission()
                        return@Button
                    }
                    if (selectedTargets.isEmpty()) {
                        onDone("Chưa chọn ứng dụng nào")
                        return@Button
                    }
                    scope.launch {
                        busy = true
                        val res = withContext(Dispatchers.IO) {
                            TurboCommands.whitelistMultipleApps(selectedTargets.map { it.packageName })
                        }
                        busy = false
                        res.fold(
                            onSuccess = { count -> onDone("Đã mở khóa thông báo cho $count ứng dụng") },
                            onFailure = { err -> onDone("Lỗi: ${err.message}") }
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (busy) "Đang mở khóa chạy nền..."
                    else "Mở khóa ${selectedTargets.size} ứng dụng đã chọn"
                )
            }
        }
    }
}

@Composable
private fun BloatwareSheet(
    tweakState: DeviceTweakState?,
    localPackages: Set<String>,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onDone: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    val knownInstalled = tweakState?.installedUserAndSystemPackages?.takeIf { it.isNotEmpty() }
        ?: localPackages
    val disabledSet = tweakState?.disabledPackages.orEmpty()

    val selected = remember {
        mutableStateMapOf<String, Boolean>().apply {
            BloatwareList.items.forEach { app ->
                put(app.packageName, app.defaultSelected && app.safetyLevel == SafetyLevel.SAFE_TO_DISABLE)
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "bloatBg")
    val shift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000), RepeatMode.Reverse),
        label = "bloatShift"
    )

    val colors = TurboColors
    LiquidBackground(shift = shift) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Ứng dụng rác ROM nội địa",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.text
                    )
                    Text(
                        "Tự động bỏ qua gói không có trên máy • Hỗ trợ khôi phục lại",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.subtext
                    )
                }
                TextButton(onClick = onBack, enabled = !busy) { Text("Đóng") }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(BloatwareList.items, key = { it.packageName }) { app ->
                    val isLocked = app.safetyLevel == SafetyLevel.DO_NOT_TOUCH
                    val isPresent = knownInstalled.isEmpty() || knownInstalled.contains(app.packageName)
                    val isDisabled = disabledSet.contains(app.packageName) ||
                        (knownInstalled.isNotEmpty() && !isPresent)

                    val statusBadge = when {
                        isLocked -> "CẤM ĐỤNG"
                        disabledSet.contains(app.packageName) -> "Đã tắt"
                        knownInstalled.isNotEmpty() && !isPresent -> "Đã gỡ / Không có"
                        else -> "Đang bật"
                    }

                    val borderColor = when {
                        isLocked -> colors.warm.copy(alpha = 0.45f)
                        !isDisabled -> colors.accent.copy(alpha = 0.35f)
                        else -> colors.glassBorder
                    }

                    GlassCard(borderColor = borderColor) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selected[app.packageName] == true,
                                enabled = !isLocked && !busy,
                                onCheckedChange = { selected[app.packageName] = it }
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${app.label} • $statusBadge",
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isLocked) colors.warm else colors.text
                                )
                                Text(
                                    "${app.note} (${app.packageName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.subtext
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    enabled = !busy,
                    onClick = {
                        if (!ShizukuHelper.hasPermission()) {
                            onRequestPermission()
                            return@Button
                        }
                        val targets = BloatwareList.items
                            .filter { it.safetyLevel != SafetyLevel.DO_NOT_TOUCH && selected[it.packageName] == true }
                        if (targets.isEmpty()) {
                            onDone("Chưa chọn gói nào")
                            return@Button
                        }
                        scope.launch {
                            busy = true
                            var disabledCount = 0
                            var skippedCount = 0
                            val failed = withContext(Dispatchers.IO) {
                                targets.mapNotNull { app ->
                                    val state = StateChecker.getPackageState(app.packageName).getOrNull()
                                    if (state == PackageState.UNINSTALLED_OR_MISSING || state == PackageState.DISABLED) {
                                        skippedCount++
                                        null
                                    } else {
                                        val r = TurboCommands.setPackageEnabled(app.packageName, enabled = false)
                                        if (r.isSuccess) {
                                            disabledCount++
                                            null
                                        } else {
                                            app.label
                                        }
                                    }
                                }
                            }
                            busy = false
                            onDone(
                                if (failed.isEmpty()) {
                                    "Đã tắt $disabledCount gói (bỏ qua $skippedCount gói không có/đã tắt)"
                                } else {
                                    "Đã tắt $disabledCount gói; ROM chặn: ${failed.joinToString()}"
                                }
                            )
                        }
                    },
                    modifier = Modifier.weight(1.2f)
                ) {
                    Text(if (busy) "Đang xử lý..." else "Tắt gói đã chọn")
                }

                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        if (!ShizukuHelper.hasPermission()) {
                            onRequestPermission()
                            return@OutlinedButton
                        }
                        val targets = BloatwareList.items
                            .filter { it.safetyLevel != SafetyLevel.DO_NOT_TOUCH && selected[it.packageName] == true }
                        if (targets.isEmpty()) {
                            onDone("Chưa chọn gói nào để bật lại")
                            return@OutlinedButton
                        }
                        scope.launch {
                            busy = true
                            var restoredCount = 0
                            withContext(Dispatchers.IO) {
                                targets.forEach { app ->
                                    if (TurboCommands.setPackageEnabled(app.packageName, enabled = true).isSuccess) {
                                        restoredCount++
                                    }
                                }
                            }
                            busy = false
                            onDone("Đã bật lại $restoredCount/${targets.size} gói")
                        }
                    },
                    modifier = Modifier.weight(0.8f)
                ) {
                    Text("Bật lại")
                }
            }
        }
    }
}
