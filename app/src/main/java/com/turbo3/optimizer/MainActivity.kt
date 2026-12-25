package com.turbo3.optimizer

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.turbo3.optimizer.core.AutoRamCleaner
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
    GAME_TURBO,
    VIETNAMIZE,
    NOTIFICATIONS,
    BLOATWARE
}

data class InstalledAppItem(
    val packageName: String,
    val label: String,
    val category: String,
    val isPreset: Boolean,
    val isGame: Boolean = false
)

class MainActivity : ComponentActivity() {

    private val shizukuConnectedState = mutableStateOf(false)
    private val shizukuGrantedState = mutableStateOf(false)
    private val tweakState = mutableStateOf<DeviceTweakState?>(null)
    private val snapshotState = mutableStateOf<SystemSnapshot?>(null)
    private val localPackagesState = mutableStateOf<Set<String>>(emptySet())
    private val userAppsState = mutableStateOf<List<InstalledAppItem>>(emptyList())
    private var refreshJob: kotlinx.coroutines.Job? = null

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
        // Nạp trạng thái đã lưu ngay lập tức (0ms) để mở lại app không bao giờ phải chờ công tắc bật
        StateCache.load(this)?.let { cached ->
            tweakState.value = cached
        }
        syncShizukuFlags()

        // Khởi động lại lịch canh ngưỡng RAM tự động nếu người dùng đã bật từ trước
        if (AutoRamCleaner.getStatus(this).enabled) {
            AutoRamCleaner.schedulePeriodicCheck(this)
        }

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

                LaunchedEffect(granted, currentScreen) {
                    refreshAll(deepScanBloatware = currentScreen == ActiveScreen.BLOATWARE)
                }

                BackHandler(enabled = currentScreen != ActiveScreen.DASHBOARD) {
                    screenName = ActiveScreen.DASHBOARD.name
                }

                Surface(modifier = Modifier.fillMaxSize(), color = colors.bg) {
                    Crossfade(targetState = currentScreen, label = "screenTransition") { screen ->
                        when (screen) {
                            ActiveScreen.GAME_TURBO -> GameTurboProSheet(
                                snapshot = snapshot,
                                userApps = userApps,
                                tweakState = state,
                                onBack = { screenName = ActiveScreen.DASHBOARD.name },
                                onRequestPermission = ::promptShizukuOrToast,
                                onLaunchGame = ::launchInstalledPackage,
                                onDone = { msg ->
                                    showToast(msg, long = true)
                                    refreshAll()
                                }
                            )

                            ActiveScreen.VIETNAMIZE -> VietnamizeRomSheet(
                                tweakState = state,
                                userApps = userApps,
                                localPackages = localPackages,
                                onBack = { screenName = ActiveScreen.DASHBOARD.name },
                                onRequestPermission = ::promptShizukuOrToast,
                                onOpenKeyboardPicker = ::openInputMethodPicker,
                                onOpenKeyboardSettings = { openSystemAction(Settings.ACTION_INPUT_METHOD_SETTINGS) },
                                onOpenPlayStoreGboard = { openMarketOrWeb("com.google.android.inputmethod.latin") },
                                onOpenMiThemes = ::openXiaomiThemesApp,
                                onDone = { msg ->
                                    showToast(msg, long = true)
                                    refreshAll()
                                }
                            )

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
                                onOpenDevOptions = { openSystemAction(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) },
                                onDone = { msg ->
                                    showToast(msg, long = true)
                                    refreshAll(deepScanBloatware = true)
                                }
                            )

                            ActiveScreen.DASHBOARD -> DashboardScreen(
                                shizukuConnected = connected,
                                shizukuGranted = granted,
                                snapshot = snapshot,
                                tweakState = state,
                                installedLocalPackages = localPackages,
                                installedGames = userApps.filter { it.isGame },
                                currentTheme = currentTheme,
                                onSelectTheme = { style ->
                                    themeName = style.name
                                    prefs.edit().putString("theme_style", style.name).apply()
                                },
                                onRequestPermission = ::promptShizukuOrToast,
                                onRefreshState = { refreshAll() },
                                onOptimisticUpdate = ::applyOptimisticTweakState,
                                onStatusMessage = ::showToast,
                                onOpenDevOptions = { openSystemAction(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) },
                                onOpenGameTurbo = { screenName = ActiveScreen.GAME_TURBO.name },
                                onOpenVietnamize = { screenName = ActiveScreen.VIETNAMIZE.name },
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
        if (isFinishing || isDestroyed) return
        Toast.makeText(
            this,
            msg,
            if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        ).show()
    }

    private fun openInputMethodPicker() {
        runCatching {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }.onFailure {
            openSystemAction(Settings.ACTION_INPUT_METHOD_SETTINGS)
        }
    }

    private fun openSystemAction(action: String) {
        runCatching {
            startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            showToast("Không mở được trang cài đặt hệ thống này")
        }
    }

    private fun openMarketOrWeb(targetPkg: String) {
        runCatching {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$targetPkg"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            runCatching {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=$targetPkg")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.onFailure {
                showToast("Hãy bật Google Basic Services & cài CH Play trước")
            }
        }
    }

    private fun openXiaomiThemesApp() {
        val launch = packageManager.getLaunchIntentForPackage("com.android.thememanager")
        if (launch != null) {
            runCatching { startActivity(launch) }
                .onFailure { showToast("Không mở được ứng dụng Chủ đề Xiaomi") }
        } else {
            showToast("Máy không có sẵn ứng dụng Chủ đề (com.android.thememanager)")
        }
    }

    private fun launchInstalledPackage(targetPkg: String) {
        val launch = packageManager.getLaunchIntentForPackage(targetPkg)
        if (launch != null) {
            runCatching { startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { showToast("Không mở được $targetPkg") }
        } else {
            showToast("Chưa cài đặt $targetPkg trên máy")
        }
    }

    private fun syncShizukuFlags() {
        shizukuConnectedState.value = ShizukuHelper.isAvailable()
        shizukuGrantedState.value = ShizukuHelper.hasPermission()
    }

    @Suppress("DEPRECATION")
    private fun loadLocalInstalledApps(): Pair<Set<String>, List<InstalledAppItem>> {
        val pm = packageManager
        val apps = runCatching {
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
        }.getOrDefault(emptyList())

        val pkgSet = apps.map { it.packageName }.toSet()
        val presetMap = NotificationAppsList.items.associateBy { it.packageName }
        val gamePresetMap = GameAppsList.presets.associateBy { it.packageName }

        val merged = mutableListOf<InstalledAppItem>()
        // 1. Đưa toàn bộ app trong danh sách gợi ý đang có trên máy lên đầu
        for (preset in NotificationAppsList.items) {
            if (pkgSet.contains(preset.packageName)) {
                merged += InstalledAppItem(
                    packageName = preset.packageName,
                    label = preset.label,
                    category = preset.category,
                    isPreset = true,
                    isGame = false
                )
            }
        }
        // 2. Bổ sung mọi ứng dụng & tựa game người dùng tự cài trên máy
        for (info in apps) {
            val pkg = info.packageName
            if (pkg == packageName || presetMap.containsKey(pkg)) continue
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            if (!isSystem) {
                val gamePreset = gamePresetMap[pkg]
                val detectedGame = gamePreset != null ||
                    info.category == ApplicationInfo.CATEGORY_GAME ||
                    (info.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                val appLabel = gamePreset?.label
                    ?: runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(pkg)
                merged += InstalledAppItem(
                    packageName = pkg,
                    label = appLabel,
                    category = gamePreset?.genre ?: if (detectedGame) "Game đã cài" else "Ứng dụng đã cài khác",
                    isPreset = false,
                    isGame = detectedGame
                )
            }
        }
        return pkgSet to merged
    }

    private fun applyOptimisticTweakState(transform: (DeviceTweakState) -> DeviceTweakState) {
        val base = tweakState.value ?: DeviceTweakState()
        val updated = transform(base)
        tweakState.value = updated
        StateCache.save(this, updated)
    }

    private fun refreshAll(deepScanBloatware: Boolean = false) {
        syncShizukuFlags()
        refreshJob?.cancel()
        refreshJob = lifecycleScope.launch {
            if (userAppsState.value.isEmpty()) {
                val (localPkgs, mergedApps) = withContext(Dispatchers.IO) {
                    loadLocalInstalledApps()
                }
                localPackagesState.value = localPkgs
                userAppsState.value = mergedApps
            }

            snapshotState.value = withContext(Dispatchers.IO) {
                SystemMonitor.readSnapshot(this@MainActivity)
            }
            if (!ShizukuHelper.hasPermission()) return@launch
            val res = withContext(Dispatchers.IO) {
                StateChecker.checkState(deepScanBloatware = deepScanBloatware)
            }
            res.fold(
                onSuccess = { fresh ->
                    // Giữ lại frozenPackages đã quét sâu trước đó nếu lần đồng bộ nhanh chỉ quét Joyose
                    val mergedFrozen = if (deepScanBloatware) {
                        fresh.frozenPackages
                    } else {
                        val prev = tweakState.value?.frozenPackages.orEmpty() - "com.xiaomi.joyose"
                        prev + fresh.frozenPackages
                    }
                    val finalState = fresh.copy(frozenPackages = mergedFrozen)
                    tweakState.value = finalState
                    StateCache.save(this@MainActivity, finalState)
                },
                onFailure = { err ->
                    showToast("Đồng bộ chậm: ${err.message}")
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        val autoRam = AutoRamCleaner.getStatus(this)
        if (autoRam.enabled && ShizukuHelper.hasPermission()) {
            AutoRamCleaner.checkAndCleanIfNeeded(
                context = applicationContext,
                thresholdPercent = autoRam.threshold.percent,
                forceClean = false
            ) { freedMsg ->
                if (freedMsg != null) {
                    runOnUiThread {
                        lifecycleScope.launch {
                            snapshotState.value = withContext(Dispatchers.IO) {
                                SystemMonitor.readSnapshot(this@MainActivity)
                            }
                        }
                    }
                }
            }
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
    onOpenDevOptions: () -> Unit,
    onDone: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    val knownInstalled = tweakState?.installedUserAndSystemPackages?.takeIf { it.isNotEmpty() }
        ?: localPackages
    val disabledSet = tweakState?.disabledPackages.orEmpty()
    val frozenSet = tweakState?.frozenPackages.orEmpty()
    val needUsbSec = tweakState != null && !tweakState.isUsbSecurityEnabled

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

            if (needUsbSec) {
                GlassCard(borderColor = colors.warm.copy(alpha = 0.8f)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "⚠️ Chưa bật: Gỡ lỗi USB (Cài đặt bảo mật)",
                            fontWeight = FontWeight.Bold,
                            color = colors.warm
                        )
                        Text(
                            "Xiaomi chặn gỡ hẳn icon app rác khi mục 'USB debugging (Security settings)' đang tắt. Hãy bấm nút dưới để bật (cần lắp SIM & đăng nhập Mi Account).",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.text
                        )
                        OutlinedButton(
                            onClick = onOpenDevOptions,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Mở Tùy chọn nhà phát triển để bật")
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(BloatwareList.items, key = { it.packageName }) { app ->
                    val isLocked = app.safetyLevel == SafetyLevel.DO_NOT_TOUCH
                    val isPresent = knownInstalled.isEmpty() || knownInstalled.contains(app.packageName)
                    val isFrozen = frozenSet.contains(app.packageName)
                    val isInactive = disabledSet.contains(app.packageName) ||
                        isFrozen ||
                        (knownInstalled.isNotEmpty() && !isPresent)

                    val statusBadge = when {
                        isLocked -> "CẤM ĐỤNG"
                        disabledSet.contains(app.packageName) -> "Đã tắt"
                        knownInstalled.isNotEmpty() && !isPresent -> "Đã gỡ khỏi máy"
                        isFrozen -> "Đã đóng băng (Tắt ngầm & TB)"
                        else -> "Đang bật"
                    }

                    val borderColor = when {
                        isLocked -> colors.warm.copy(alpha = 0.45f)
                        !isInactive -> colors.accent.copy(alpha = 0.35f)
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
                            var firstReason: String? = null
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
                                            if (firstReason == null) firstReason = r.exceptionOrNull()?.message
                                            app.label
                                        }
                                    }
                                }
                            }
                            busy = false
                            onDone(
                                if (failed.isEmpty()) {
                                    "Đã xử lý $disabledCount gói (bỏ qua $skippedCount gói đã gỡ/tắt)"
                                } else {
                                    "Đã tắt $disabledCount gói. Lỗi (${failed.size} gói): ${firstReason ?: failed.joinToString()}"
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

@Composable
private fun VietnamizeRomSheet(
    tweakState: DeviceTweakState?,
    userApps: List<InstalledAppItem>,
    localPackages: Set<String>,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenKeyboardPicker: () -> Unit,
    onOpenKeyboardSettings: () -> Unit,
    onOpenPlayStoreGboard: () -> Unit,
    onOpenMiThemes: () -> Unit,
    onDone: (String) -> Unit
) {
    val colors = TurboColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            if (!ShizukuHelper.hasPermission()) {
                onRequestPermission()
            } else {
                scope.launch {
                    busy = true
                    val res = withContext(Dispatchers.IO) {
                        TurboCommands.installSystemVietnameseApk(context, uri)
                    }
                    busy = false
                    res.fold(
                        onSuccess = { onDone(it) },
                        onFailure = { err -> onDone("Cài APK Việt hóa lỗi: ${err.message}") }
                    )
                }
            }
        }
    }

    val knownPkgs = remember(tweakState, localPackages, userApps) {
        val base = tweakState?.installedUserAndSystemPackages?.takeIf { it.isNotEmpty() } ?: localPackages
        if (base.isNotEmpty()) base else userApps.map { it.packageName }.toSet()
    }

    val isVi = tweakState?.isVietnameseLocaleActive == true
    val isVnTz = tweakState?.isVietnamTimezoneActive == true
    val hasGboard = knownPkgs.contains("com.google.android.inputmethod.latin")
    val hasLabankey = knownPkgs.contains("com.vng.inputmethod.labankey")
    val hasPlayStore = knownPkgs.contains("com.android.vending")

    fun runStep(label: String, action: () -> Result<String>) {
        if (!ShizukuHelper.hasPermission()) {
            onRequestPermission()
            return
        }
        scope.launch {
            busy = true
            val res = withContext(Dispatchers.IO) { action() }
            busy = false
            res.fold(
                onSuccess = { msg -> onDone(msg.ifBlank { "$label thành công" }) },
                onFailure = { err -> onDone("$label lỗi: ${err.message}") }
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "vnBg")
    val shift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000), RepeatMode.Reverse),
        label = "vnShift"
    )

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
                        "Trung tâm Việt hóa ROM China",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.text
                    )
                    Text(
                        "Việt hóa ứng dụng, múi giờ, bộ gõ & dọn giao diện tiếng Trung",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.subtext
                    )
                }
                TextButton(onClick = onBack, enabled = !busy) { Text("Đóng") }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Ngôn ngữ Tiếng Việt hệ thống & per-app
                item {
                    GlassCard(borderColor = if (isVi) colors.accent.copy(alpha = 0.6f) else colors.glassBorder) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "1. Ngôn ngữ Tiếng Việt (vi-VN) toàn máy",
                                fontWeight = FontWeight.Bold,
                                color = colors.text
                            )
                            Text(
                                text = "Trạng thái hiện tại: ${tweakState?.systemLocales ?: "Chưa đọc"} • Ép toàn bộ ứng dụng (Google, Facebook, Zalo, Ngân hàng, Game...) sang Tiếng Việt chuẩn và giữ en-US dự phòng an toàn cho Cài đặt Xiaomi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.subtext
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !busy,
                                    onClick = {
                                        runStep("Ép Tiếng Việt") {
                                            TurboCommands.applySystemVietnameseLocale(knownPkgs)
                                        }
                                    },
                                    modifier = Modifier.weight(1.2f)
                                ) {
                                    Text(if (isVi) "Áp dụng lại Tiếng Việt" else "Bật Tiếng Việt ngay")
                                }
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = {
                                        runStep("Khôi phục en-US") {
                                            TurboCommands.restoreDefaultEnglishLocale(knownPkgs)
                                        }
                                    },
                                    modifier = Modifier.weight(0.8f)
                                ) {
                                    Text("Về tiếng Anh")
                                }
                            }
                        }
                    }
                }

                // 2. Múi giờ chuẩn Việt Nam (GMT+7)
                item {
                    GlassCard(borderColor = if (isVnTz) colors.accent.copy(alpha = 0.6f) else colors.glassBorder) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "2. Múi giờ Việt Nam (GMT+7 Hồ Chí Minh)",
                                fontWeight = FontWeight.Bold,
                                color = colors.text
                            )
                            Text(
                                text = "Hiện tại: ${tweakState?.timezone ?: "--"} • Sửa lỗi ROM China mặc định giờ Bắc Kinh (+8) làm lệch 1 tiếng tin nhắn & ngân hàng.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.subtext
                            )
                            Button(
                                enabled = !busy,
                                onClick = {
                                    runStep("Đổi múi giờ VN") { TurboCommands.applyVietnamTimezone() }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isVnTz) "Đã chuẩn GMT+7 (Đồng bộ lại)" else "Đặt múi giờ Việt Nam (GMT+7)")
                            }
                        }
                    }
                }

                // 3. Google Services + Bàn phím Tiếng Việt (Gboard / Laban Key)
                item {
                    val kbStatus = when {
                        hasGboard -> "Đã cài Gboard"
                        hasLabankey -> "Đã cài Laban Key"
                        else -> "Chưa cài Gboard/Laban Key (đang dùng phím Sogou/Baidu Trung)"
                    }
                    GlassCard(borderColor = if (hasGboard || hasLabankey) colors.accent.copy(alpha = 0.55f) else colors.warm.copy(alpha = 0.5f)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "3. Google Services & Bàn phím Tiếng Việt",
                                fontWeight = FontWeight.Bold,
                                color = colors.text
                            )
                            Text(
                                text = "$kbStatus • CH Play: ${if (hasPlayStore) "Đã có" else "Chưa bật"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.subtext
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !busy,
                                    onClick = {
                                        runStep("Bật dịch vụ Google") { TurboCommands.enableGoogleBasicServices() }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Bật Google Core")
                                }
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = onOpenPlayStoreGboard,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Tải Gboard")
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = onOpenKeyboardSettings,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Bật bàn phím")
                                }
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = onOpenKeyboardPicker,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Đổi bàn phím")
                                }
                            }
                        }
                    }
                }

                // 4. Việt hóa Menu, Cài đặt (Settings), Thanh trạng thái & Ứng dụng hệ thống (.mtz / Overlay APK)
                item {
                    val isLocked = tweakState?.isThemeAntiResetLocked == true
                    val osVer = tweakState?.hyperOsVersion ?: "HyperOS China"
                    GlassCard(borderColor = colors.accent.copy(alpha = 0.6f)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "4. Việt hóa Menu, Cài đặt & Hệ thống ($osVer)",
                                fontWeight = FontWeight.Bold,
                                color = colors.text
                            )
                            Text(
                                text = "ROM China cắt bỏ chuỗi Tiếng Việt trong Settings/Control Center gốc. Hãy: (1) Tải gói .mtz + HyperTheme đúng bản $osVer, (2) Cài APK Việt hóa qua Shizuku dưới đây để vượt chặn Xiaomi, áp dụng gói .mtz Tiếng Việt rồi bật 'Khóa chống nhả Theme'.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.subtext
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !busy,
                                    onClick = { apkPickerLauncher.launch("application/vnd.android.package-archive") },
                                    modifier = Modifier.weight(1.1f)
                                ) {
                                    Text("Cài APK Việt hóa")
                                }
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/caotu2k5/hypervh"))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(0.9f)
                                ) {
                                    Text("Tải gói .mtz VN")
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !busy,
                                    onClick = {
                                        runStep("Chống nhả Theme Việt hóa") {
                                            TurboCommands.setThemeAntiResetLock(!isLocked)
                                        }
                                    },
                                    modifier = Modifier.weight(1.1f)
                                ) {
                                    Text(if (isLocked) "Mở lại app Chủ đề" else "Khóa chống nhả .mtz")
                                }
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = onOpenMiThemes,
                                    modifier = Modifier.weight(0.9f)
                                ) {
                                    Text("Mở Chủ đề gốc")
                                }
                            }
                            OutlinedButton(
                                enabled = !busy,
                                onClick = {
                                    runStep("Dọn giao diện tiếng Trung") { TurboCommands.cleanChineseUiElements() }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Xóa sạch Màn hình -1, XiaoAI & Widget chữ Trung")
                            }
                        }
                    }
                }
            }

            Button(
                enabled = !busy,
                onClick = {
                    runStep("Việt hóa toàn diện") {
                        TurboCommands.applyVietnamTimezone()
                        TurboCommands.enableGoogleBasicServices()
                        TurboCommands.cleanChineseUiElements()
                        TurboCommands.applySystemVietnameseLocale(knownPkgs)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (busy) "Đang Việt hóa điện thoại..." else "Chạy Combo Việt Hóa Toàn Diện (4 trong 1)")
            }
        }
    }
}

@Composable
private fun GameTurboProSheet(
    snapshot: SystemSnapshot?,
    userApps: List<InstalledAppItem>,
    tweakState: DeviceTweakState?,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onLaunchGame: (String) -> Unit,
    onDone: (String) -> Unit
) {
    val colors = TurboColors
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var selectedMode by rememberSaveable { mutableStateOf(GameProfileMode.GOLDEN_90_COOL.name) }
    var blockNotifDnd by rememberSaveable { mutableStateOf(false) }
    var optimize4g5gPing by rememberSaveable { mutableStateOf(true) }
    var showAllUserApps by rememberSaveable { mutableStateOf(false) }

    val currentMode = runCatching { GameProfileMode.valueOf(selectedMode) }
        .getOrDefault(GameProfileMode.GOLDEN_90_COOL)

    val gameCandidates = remember(userApps, showAllUserApps) {
        val installedGames = userApps.filter { it.isGame }
        when {
            showAllUserApps && userApps.isNotEmpty() -> userApps.sortedByDescending { it.isGame }
            installedGames.isNotEmpty() -> installedGames
            else -> GameAppsList.presets.map {
                InstalledAppItem(it.packageName, it.label, it.genre, isPreset = false, isGame = true)
            }
        }
    }

    val selected = remember(gameCandidates) {
        mutableStateMapOf<String, Boolean>().apply {
            gameCandidates.forEach { g -> put(g.packageName, g.isGame) }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "gameBg")
    val shift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000), RepeatMode.Reverse),
        label = "gameShift"
    )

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
                        "🎮 Game Turbo Pro",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.text
                    )
                    val bat = snapshot?.batteryTempC?.let { "${it}°C" } ?: "--"
                    val soc = snapshot?.maxThermalZoneTempC?.let { "${it}°C" } ?: "--"
                    val ram = snapshot?.let { "${it.availableRamMb}MB trống" } ?: "--"
                    Text(
                        "Pin: $bat • SoC: $soc • RAM: $ram",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accent
                    )
                }
                TextButton(onClick = onBack, enabled = !busy) { Text("Đóng") }
            }

            // Chọn 1 trong 3 chế độ chơi game
            GameProfileMode.entries.forEach { mode ->
                val isSel = mode == currentMode
                GlassCard(borderColor = if (isSel) colors.accent else colors.glassBorder) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSel,
                            enabled = !busy,
                            onClick = { selectedMode = mode.name }
                        )
                        Column(Modifier.weight(1f)) {
                            Text(mode.titleVi, fontWeight = FontWeight.Bold, color = colors.text)
                            Text(mode.subtitleVi, style = MaterialTheme.typography.bodySmall, color = colors.subtext)
                        }
                    }
                }
            }

            // Tùy chọn phụ: Ổn định 4G/5G + Chống làm phiền + Lọc mọi app + Hạ nhiệt
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = optimize4g5gPing,
                    onClick = { optimize4g5gPing = !optimize4g5gPing },
                    label = { Text("Ping 4G/5G Mát") }
                )
                FilterChip(
                    selected = blockNotifDnd,
                    onClick = { blockNotifDnd = !blockNotifDnd },
                    label = { Text("Chặn TB") }
                )
                FilterChip(
                    selected = showAllUserApps,
                    onClick = { showAllUserApps = !showAllUserApps },
                    label = { Text(if (showAllUserApps) "Mọi App" else "Chỉ Game") }
                )
                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        if (!ShizukuHelper.hasPermission()) {
                            onRequestPermission()
                            return@OutlinedButton
                        }
                        scope.launch {
                            busy = true
                            val r = withContext(Dispatchers.IO) { TurboCommands.coolDownDeviceNow() }
                            busy = false
                            onDone(r.getOrElse { "Lỗi hạ nhiệt: ${it.message}" })
                        }
                    }
                ) {
                    Text("❄️ Hạ nhiệt")
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(gameCandidates, key = { it.packageName }) { game ->
                    val isInstalled = tweakState?.installedUserAndSystemPackages?.contains(game.packageName) != false
                    GlassCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selected[game.packageName] == true,
                                enabled = !busy,
                                onCheckedChange = { selected[game.packageName] = it }
                            )
                            Column(Modifier.weight(1f).padding(end = 6.dp)) {
                                Text(game.label, fontWeight = FontWeight.SemiBold, color = colors.text)
                                Text(
                                    "${game.category} • ${game.packageName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.subtext
                                )
                            }
                            if (isInstalled) {
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = {
                                        if (!ShizukuHelper.hasPermission()) {
                                            onRequestPermission()
                                            return@OutlinedButton
                                        }
                                        scope.launch {
                                            busy = true
                                            val r = withContext(Dispatchers.IO) {
                                                TurboCommands.applyGameTurboProfile(
                                                    packages = listOf(game.packageName),
                                                    mode = currentMode,
                                                    enableDnd = blockNotifDnd,
                                                    optimize4g5gPing = optimize4g5gPing
                                                )
                                            }
                                            busy = false
                                            r.fold(
                                                onSuccess = {
                                                    onDone("Đã tối ưu ${game.label} (${currentMode.titleVi})")
                                                    onLaunchGame(game.packageName)
                                                },
                                                onFailure = { err -> onDone("Lỗi: ${err.message}") }
                                            )
                                        }
                                    }
                                ) {
                                    Text("Vào Game")
                                }
                            }
                        }
                    }
                }
            }

            val chosen = gameCandidates.filter { selected[it.packageName] == true }.map { it.packageName }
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
                        if (chosen.isEmpty()) {
                            onDone("Chưa chọn tựa game nào")
                            return@Button
                        }
                        scope.launch {
                            busy = true
                            val r = withContext(Dispatchers.IO) {
                                TurboCommands.applyGameTurboProfile(
                                    packages = chosen,
                                    mode = currentMode,
                                    enableDnd = blockNotifDnd,
                                    optimize4g5gPing = optimize4g5gPing
                                )
                            }
                            busy = false
                            r.fold(
                                onSuccess = { onDone(it) },
                                onFailure = { err -> onDone("Lỗi Game Turbo: ${err.message}") }
                            )
                        }
                    },
                    modifier = Modifier.weight(1.3f)
                ) {
                    Text(if (busy) "Đang tăng tốc..." else "Áp dụng (${chosen.size} game)")
                }
                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        if (!ShizukuHelper.hasPermission()) {
                            onRequestPermission()
                            return@OutlinedButton
                        }
                        scope.launch {
                            busy = true
                            val r = withContext(Dispatchers.IO) {
                                TurboCommands.resetGameTurboProfiles(gameCandidates.map { it.packageName })
                            }
                            busy = false
                            onDone(r.getOrElse { "Lỗi khôi phục: ${it.message}" })
                        }
                    },
                    modifier = Modifier.weight(0.7f)
                ) {
                    Text("Mặc định")
                }
            }
        }
    }
}
