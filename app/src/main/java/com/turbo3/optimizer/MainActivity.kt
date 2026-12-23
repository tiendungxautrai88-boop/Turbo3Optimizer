package com.turbo3.optimizer

import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.turbo3.optimizer.core.ShizukuHelper
import com.turbo3.optimizer.core.TurboCommands
import com.turbo3.optimizer.data.*
import com.turbo3.optimizer.ui.DashboardScreen
import com.turbo3.optimizer.ui.theme.Turbo3Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    private val shizukuConnectedState = mutableStateOf(false)
    private val shizukuGrantedState = mutableStateOf(false)
    private val tweakState = mutableStateOf<DeviceTweakState?>(null)
    private val snapshotState = mutableStateOf<SystemSnapshot?>(null)

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread { syncShizukuFlags() }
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

        setContent {
            Turbo3Theme {
                var showBloatware by remember { mutableStateOf(false) }
                val connected by shizukuConnectedState
                val granted by shizukuGrantedState
                val state by tweakState
                val snapshot by snapshotState

                LaunchedEffect(granted) {
                    refreshAll()
                }

                Surface(modifier = Modifier.fillMaxSize()) {
                    if (showBloatware) {
                        BloatwareSheet(
                            onBack = { showBloatware = false },
                            onDone = { msg ->
                                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                                refreshAll()
                            }
                        )
                    } else {
                        DashboardScreen(
                            shizukuConnected = connected,
                            shizukuGranted = granted,
                            snapshot = snapshot,
                            tweakState = state,
                            onRequestPermission = {
                                if (!ShizukuHelper.isAvailable()) {
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Mở Shizuku và bật Wireless Debugging trước",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    ShizukuHelper.requestPermission()
                                }
                            },
                            onRefreshState = { refreshAll() },
                            onStatusMessage = { msg ->
                                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                            },
                            onOpenBloatware = { showBloatware = true }
                        )
                    }
                }
            }
        }
    }

    private fun syncShizukuFlags() {
        shizukuConnectedState.value = ShizukuHelper.isAvailable()
        shizukuGrantedState.value = ShizukuHelper.hasPermission()
    }

    private fun refreshAll() {
        syncShizukuFlags()
        lifecycleScope.launch {
            snapshotState.value = withContext(Dispatchers.IO) {
                SystemMonitor.readSnapshot(this@MainActivity)
            }
            if (!ShizukuHelper.hasPermission()) return@launch
            val res = withContext(Dispatchers.IO) { StateChecker.checkState() }
            res.fold(
                onSuccess = { tweakState.value = it },
                onFailure = { err ->
                    Toast.makeText(
                        this@MainActivity,
                        "Lỗi đồng bộ trạng thái: ${err.message}",
                        Toast.LENGTH_SHORT
                    ).show()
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
private fun BloatwareSheet(
    onBack: () -> Unit,
    onDone: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val selected = remember {
        mutableStateMapOf<String, Boolean>().apply {
            BloatwareList.items.forEach { app ->
                put(app.packageName, app.defaultSelected && app.safetyLevel == SafetyLevel.SAFE_TO_DISABLE)
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Bloatware ROM China", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = onBack, enabled = !busy) { Text("Đóng") }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(BloatwareList.items, key = { it.packageName }) { app ->
                val isLocked = app.safetyLevel == SafetyLevel.DO_NOT_TOUCH
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = selected[app.packageName] == true,
                        enabled = !isLocked && !busy,
                        onCheckedChange = { selected[app.packageName] = it }
                    )
                    Column(Modifier.weight(1f)) {
                        Text("${app.label} (${app.safetyLevel.name})")
                        Text(app.note, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Button(
            enabled = !busy,
            onClick = {
                val targets = BloatwareList.items
                    .filter { it.safetyLevel != SafetyLevel.DO_NOT_TOUCH && selected[it.packageName] == true }
                if (targets.isEmpty()) {
                    onDone("Chưa chọn gói nào")
                    return@Button
                }
                scope.launch {
                    busy = true
                    var disabledCount = 0
                    val failed = withContext(Dispatchers.IO) {
                        targets.mapNotNull { app ->
                            val state = StateChecker.getPackageState(app.packageName).getOrNull()
                            if (state == PackageState.UNINSTALLED_OR_MISSING || state == PackageState.DISABLED) {
                                null
                            } else {
                                val r = TurboCommands.setPackageEnabled(app.packageName, enabled = false)
                                if (r.isSuccess) {
                                    disabledCount++
                                    null
                                } else {
                                    app.packageName
                                }
                            }
                        }
                    }
                    busy = false
                    onDone(
                        if (failed.isEmpty()) "Đã tắt $disabledCount gói (bỏ qua gói không có/đã tắt)"
                        else "Đã tắt $disabledCount gói; lỗi ở: ${failed.joinToString()}"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) {
            Text(if (busy) "Đang xử lý..." else "Tắt các gói đã chọn")
        }
    }
}
