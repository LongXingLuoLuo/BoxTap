package com.boxtap.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boxtap.app.di.BoxTapAppGraph
import com.boxtap.app.di.BoxTapGraphProvider
import com.boxtap.app.ui.main.MainScreen
import com.boxtap.app.ui.main.MainViewModel
import com.boxtap.app.ui.theme.BoxTapTheme

class MainActivity : ComponentActivity() {

    private val appGraph: BoxTapAppGraph
        get() = (application as BoxTapGraphProvider).appGraph

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.factory(
            repository = appGraph.repository,
            systemActions = appGraph.systemActions,
        )
    }

    private var missingSmsPermission by mutableStateOf(false)
    private var missingNotificationPermission by mutableStateOf(false)
    private var isNotificationListenerEnabled by mutableStateOf(false)
    private var isIgnoringBatteryOptimizations by mutableStateOf(false)

    private var hadReadSmsBeforeRequest = false
    private var pendingExplicitScan = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshSystemStatus()
        val hasReadSmsNow = hasPermission(Manifest.permission.READ_SMS)
        if (hasReadSmsNow && (!hadReadSmsBeforeRequest || pendingExplicitScan)) {
            viewModel.scanRecentSms(silentIfEmpty = !pendingExplicitScan)
        }
        pendingExplicitScan = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshSystemStatus()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            BoxTapTheme {
                MainScreen(
                    uiState = uiState,
                    events = viewModel.events,
                    missingSmsPermission = missingSmsPermission,
                    missingNotificationPermission = missingNotificationPermission,
                    isNotificationListenerEnabled = isNotificationListenerEnabled,
                    isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                    onSelectTab = viewModel::selectTab,
                    onRequestPermissions = { requestMissingRuntimePermissions(triggerScanAfterGrant = false) },
                    onScanSms = ::handleScanSmsClick,
                    onOpenAddSheet = viewModel::openAddSheet,
                    onDismissAddSheet = viewModel::dismissAddSheet,
                    onOpenSettingsSheet = {
                        refreshSystemStatus()
                        viewModel.openSettingsSheet()
                    },
                    onDismissSettingsSheet = viewModel::dismissSettingsSheet,
                    onCopyCode = viewModel::copyPickupCode,
                    onMarkPickedUp = viewModel::markPickedUp,
                    onRestorePending = viewModel::restorePending,
                    onDeleteItem = viewModel::deleteItem,
                    onClearPickedUp = viewModel::clearPickedUp,
                    onSaveParsedPickup = viewModel::saveParsedPickup,
                    onSaveManualPickup = viewModel::saveManualPickup,
                    onUpdateAutoLaunchTarget = viewModel::updateAutoLaunchTarget,
                    onUpdateShowOngoingNotification = viewModel::updateShowOngoingNotification,
                    onSaveLockerLink = viewModel::saveLockerLink,
                    onDeleteLockerLink = viewModel::deleteLockerLink,
                    onTestLockerLink = viewModel::testOpenLockerLink,
                    onRequestPinWidget = viewModel::requestPinWidget,
                    onOpenNotificationListenerSettings = ::openNotificationListenerSettings,
                    onOpenBatteryOptimizationSettings = ::openBatteryOptimizationSettings,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSystemStatus()
    }

    private fun handleScanSmsClick() {
        if (hasPermission(Manifest.permission.READ_SMS)) {
            viewModel.scanRecentSms()
        } else {
            requestMissingRuntimePermissions(triggerScanAfterGrant = true)
        }
    }

    private fun requestMissingRuntimePermissions(triggerScanAfterGrant: Boolean) {
        hadReadSmsBeforeRequest = hasPermission(Manifest.permission.READ_SMS)
        pendingExplicitScan = triggerScanAfterGrant

        val missing = buildList {
            if (!hasPermission(Manifest.permission.RECEIVE_SMS)) {
                add(Manifest.permission.RECEIVE_SMS)
            }
            if (!hasPermission(Manifest.permission.READ_SMS)) {
                add(Manifest.permission.READ_SMS)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !hasPermission(Manifest.permission.POST_NOTIFICATIONS)
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (missing.isEmpty()) {
            refreshSystemStatus()
            if (triggerScanAfterGrant) {
                viewModel.scanRecentSms()
                pendingExplicitScan = false
            }
            return
        }

        permissionLauncher.launch(missing.toTypedArray())
    }

    private fun refreshSystemStatus() {
        missingSmsPermission = !hasPermission(Manifest.permission.RECEIVE_SMS) ||
            !hasPermission(Manifest.permission.READ_SMS)
        missingNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            viewModel.updateNotificationPermission(granted = !missingNotificationPermission)
        }
        isNotificationListenerEnabled = runCatching {
            appGraph.systemActions.isNotificationListenerEnabled()
        }.getOrDefault(false)
        isIgnoringBatteryOptimizations = checkIgnoringBatteryOptimizations()
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun checkIgnoringBatteryOptimizations(): Boolean {
        val powerManager = getSystemService(PowerManager::class.java) ?: return false
        return runCatching {
            powerManager.isIgnoringBatteryOptimizations(packageName)
        }.getOrDefault(false)
    }

    private fun openNotificationListenerSettings() {
        val opened = runCatching {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            true
        }.getOrDefault(false)
        if (!opened) {
            openAppDetailsSettings()
        }
    }

    @SuppressLint("BatteryLife")
    private fun openBatteryOptimizationSettings() {
        val openedDirect = runCatching {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName"),
            )
            startActivity(intent)
            true
        }.getOrDefault(false)
        if (openedDirect) return

        val openedList = runCatching {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            true
        }.getOrDefault(false)
        if (!openedList) {
            openAppDetailsSettings()
        }
    }

    private fun openAppDetailsSettings() {
        runCatching {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName"),
            )
            startActivity(intent)
        }
    }
}
