package com.boxtap.app.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.boxtap.app.domain.model.LaunchTarget
import com.boxtap.app.domain.model.ParsedPickup
import com.boxtap.app.domain.model.PickupItem
import com.boxtap.app.domain.model.PickupStationBrand
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    uiState: MainUiState,
    events: SharedFlow<MainUiEvent>,
    missingSmsPermission: Boolean,
    missingNotificationPermission: Boolean,
    isNotificationListenerEnabled: Boolean,
    isIgnoringBatteryOptimizations: Boolean,
    onSelectTab: (MainTab) -> Unit,
    onRequestPermissions: () -> Unit,
    onScanSms: () -> Unit,
    onOpenAddSheet: () -> Unit,
    onDismissAddSheet: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    onDismissSettingsSheet: () -> Unit,
    onCopyCode: (PickupItem) -> Unit,
    onMarkPickedUp: (PickupItem) -> Unit,
    onRestorePending: (Long) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearPickedUp: () -> Unit,
    onSaveParsedPickup: (ParsedPickup) -> Unit,
    onSaveManualPickup: (String, PickupStationBrand, String) -> Unit,
    onUpdateAutoLaunchTarget: (LaunchTarget) -> Unit,
    onUpdateShowOngoingNotification: (Boolean) -> Unit,
    onSaveLockerLink: (String, String) -> Unit = { _, _ -> },
    onDeleteLockerLink: (Long) -> Unit = {},
    onTestLockerLink: (String) -> Unit = {},
    onRequestPinWidget: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenBatteryOptimizationSettings: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is MainUiEvent.ShowMessage -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = if (event.undoItemId != null) "撤销" else null,
                        duration = if (event.undoItemId != null) {
                            SnackbarDuration.Long
                        } else {
                            SnackbarDuration.Short
                        },
                    )
                    if (result == SnackbarResult.ActionPerformed && event.undoItemId != null) {
                        onRestorePending(event.undoItemId)
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "BoxTap",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                },
                actions = {
                    IconButton(
                        onClick = onScanSms,
                        enabled = !uiState.isScanningSms,
                    ) {
                        if (uiState.isScanningSms) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "扫描短信",
                            )
                        }
                    }

                    IconButton(onClick = onOpenAddSheet) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "添加或粘贴短信",
                        )
                    }

                    IconButton(onClick = onOpenSettingsSheet) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "设置",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            if (missingSmsPermission || missingNotificationPermission) {
                PermissionGuideCard(
                    missingSmsPermission = missingSmsPermission,
                    missingNotificationPermission = missingNotificationPermission,
                    onRequestPermissions = onRequestPermissions,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth(),
            ) {
                val tabs = listOf(
                    MainTab.PENDING to "待取 (${uiState.pendingItems.size})",
                    MainTab.PICKED_UP to "已取 (${uiState.pickedUpItems.size})",
                )
                tabs.forEachIndexed { index, (tab, label) ->
                    SegmentedButton(
                        selected = uiState.selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = tabs.size,
                        ),
                        icon = {},
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val displayedItems = when (uiState.selectedTab) {
                MainTab.PENDING -> uiState.pendingItems
                MainTab.PICKED_UP -> uiState.pickedUpItems
            }

            if (uiState.selectedTab == MainTab.PICKED_UP && displayedItems.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { showClearConfirmDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "清空已取",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!uiState.isLoading && displayedItems.isEmpty()) {
                EmptyStateView(
                    tab = uiState.selectedTab,
                    isScanningSms = uiState.isScanningSms,
                    onScanSms = onScanSms,
                    onOpenAddSheet = onOpenAddSheet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
                ) {
                    items(
                        items = displayedItems,
                        key = { it.id },
                    ) { item ->
                        PickupCard(
                            item = item,
                            onCopy = onCopyCode,
                            onMarkPickedUp = onMarkPickedUp,
                            onRestore = { onRestorePending(it.id) },
                            onDelete = { onDeleteItem(it.id) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }

    if (uiState.showAddSheet) {
        AddPickupSheet(
            onDismiss = onDismissAddSheet,
            onSaveParsed = onSaveParsedPickup,
            onSaveManual = onSaveManualPickup,
        )
    }

    if (uiState.showSettingsSheet) {
        val suggestedKeywords = remember(uiState.pendingItems, uiState.lockerLinks) {
            val existingKeywords = uiState.lockerLinks.map { it.keyword.trim() }.toSet()
            val candidates = uiState.pendingItems
                .mapNotNull { item ->
                    val hint = item.locationHint.trim()
                    val station = item.stationName.trim()
                    when {
                        hint.isNotEmpty() -> hint
                        station.isNotEmpty() && station != item.brand.displayName -> station
                        else -> null
                    }
                }
                .distinct()
            val unbound = candidates.filterNot { it in existingKeywords }
            (unbound.ifEmpty { candidates }).take(3)
        }
        SettingsSheet(
            settings = uiState.settings,
            lockerLinks = uiState.lockerLinks,
            suggestedKeywords = suggestedKeywords,
            isNotificationListenerEnabled = isNotificationListenerEnabled,
            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
            onDismiss = onDismissSettingsSheet,
            onUpdateAutoLaunchTarget = onUpdateAutoLaunchTarget,
            onUpdateShowOngoingNotification = onUpdateShowOngoingNotification,
            onSaveLockerLink = onSaveLockerLink,
            onDeleteLockerLink = onDeleteLockerLink,
            onTestLockerLink = onTestLockerLink,
            onRequestPinWidget = onRequestPinWidget,
            onOpenNotificationListenerSettings = onOpenNotificationListenerSettings,
            onOpenBatteryOptimizationSettings = onOpenBatteryOptimizationSettings,
        )
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text("清空已取记录") },
            text = { Text("确定删除全部已取包裹记录吗？此操作无法撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirmDialog = false
                        onClearPickedUp()
                    },
                ) {
                    Text("清空")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun EmptyStateView(
    tab: MainTab,
    isScanningSms: Boolean,
    onScanSms: () -> Unit,
    onOpenAddSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = if (tab == MainTab.PENDING) {
                    Icons.Rounded.Inventory2
                } else {
                    Icons.Rounded.TaskAlt
                },
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = if (tab == MainTab.PENDING) "暂无待取包裹" else "暂无已取记录",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            if (tab == MainTab.PENDING) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "收到取件短信时会自动识别，也可主动扫描或粘贴识别",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = onScanSms,
                        enabled = !isScanningSms,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isScanningSms) "扫描中..." else "扫描近期短信",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenAddSheet,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "粘贴短信试一试",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
