package com.boxtap.app.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.boxtap.app.domain.model.LaunchTarget
import com.boxtap.app.domain.model.ParsedPickup
import com.boxtap.app.domain.model.PickupItem
import com.boxtap.app.domain.model.PickupSource
import com.boxtap.app.domain.model.PickupStationBrand
import com.boxtap.app.domain.repository.PickupRepository
import com.boxtap.app.domain.system.SystemActions
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: PickupRepository,
    private val systemActions: SystemActions,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(MainTab.PENDING)
    private val isScanningSms = MutableStateFlow(false)
    private val showAddSheet = MutableStateFlow(false)
    private val showSettingsSheet = MutableStateFlow(false)
    private val notificationPermission = NotificationPermissionState()

    private val _events = MutableSharedFlow<MainUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<MainUiEvent> = _events.asSharedFlow()

    private val localUiState = combine(
        selectedTab,
        isScanningSms,
        showAddSheet,
        showSettingsSheet,
    ) { tab, scanning, addSheet, settingsSheet ->
        LocalControls(
            selectedTab = tab,
            isScanningSms = scanning,
            showAddSheet = addSheet,
            showSettingsSheet = settingsSheet,
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        repository.observePending(),
        repository.observePickedUp(),
        repository.observeSettings(),
        repository.observeLockerLinks(),
        localUiState,
    ) { pending, pickedUp, settings, lockerLinks, local ->
        MainUiState(
            selectedTab = local.selectedTab,
            pendingItems = pending,
            pickedUpItems = pickedUp,
            settings = settings,
            lockerLinks = lockerLinks,
            isScanningSms = local.isScanningSms,
            isLoading = false,
            showAddSheet = local.showAddSheet,
            showSettingsSheet = local.showSettingsSheet,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(),
    )

    init {
        viewModelScope.launch {
            syncSystemState()
        }
    }

    fun selectTab(tab: MainTab) {
        selectedTab.value = tab
    }

    fun openAddSheet() {
        showAddSheet.value = true
    }

    fun dismissAddSheet() {
        showAddSheet.value = false
    }

    fun openSettingsSheet() {
        showSettingsSheet.value = true
    }

    fun dismissSettingsSheet() {
        showSettingsSheet.value = false
    }

    fun copyPickupCode(item: PickupItem) {
        val currentState = uiState.value
        val pendingCount = currentState.pendingItems.size
        val shouldAutoLaunch = currentState.settings.autoLaunchTarget != LaunchTarget.NONE
        systemActions.copyCodeAndFeedback(
            code = item.code,
            stationName = item.stationName,
            pendingCount = pendingCount,
            activeItem = item,
            autoLaunch = shouldAutoLaunch,
        )
    }

    fun markPickedUp(item: PickupItem) {
        viewModelScope.launch {
            repository.markPickedUp(item.id)
            syncSystemState()
            _events.emit(
                MainUiEvent.ShowMessage(
                    message = "已将 ${item.code} 标为已取",
                    undoItemId = item.id,
                ),
            )
        }
    }

    fun restorePending(id: Long) {
        viewModelScope.launch {
            repository.restorePending(id)
            syncSystemState()
            _events.emit(MainUiEvent.ShowMessage("已恢复为待取"))
        }
    }

    fun deleteItem(id: Long) {
        viewModelScope.launch {
            repository.delete(id)
            syncSystemState()
        }
    }

    fun clearPickedUp() {
        viewModelScope.launch {
            repository.clearPickedUp()
            syncSystemState()
            _events.emit(MainUiEvent.ShowMessage("已清空已取记录"))
        }
    }

    fun scanRecentSms(days: Int = 7, silentIfEmpty: Boolean = false) {
        if (isScanningSms.value) return
        viewModelScope.launch {
            isScanningSms.value = true
            try {
                val addedCount = systemActions.scanRecentSms(days)
                syncSystemState()
                when {
                    addedCount > 0 -> _events.emit(
                        MainUiEvent.ShowMessage("扫描完成，新增 $addedCount 条取件码"),
                    )
                    !silentIfEmpty -> _events.emit(
                        MainUiEvent.ShowMessage("最近 $days 天未发现新的取件短信"),
                    )
                }
            } catch (_: SecurityException) {
                _events.emit(MainUiEvent.ShowMessage("缺少读取短信权限，请先授权"))
            } catch (_: Exception) {
                _events.emit(MainUiEvent.ShowMessage("扫描短信失败，请稍后重试"))
            } finally {
                isScanningSms.value = false
            }
        }
    }

    fun saveParsedPickup(parsed: ParsedPickup) {
        viewModelScope.launch {
            val insertedId = repository.insertIfNew(
                parsed = parsed,
                source = PickupSource.MANUAL,
            )
            syncSystemState()
            showAddSheet.value = false
            selectedTab.value = MainTab.PENDING
            if (insertedId != null) {
                _events.emit(MainUiEvent.ShowMessage("已添加取件码 ${parsed.code}"))
            } else {
                _events.emit(MainUiEvent.ShowMessage("取件码 ${parsed.code} 已在列表中"))
            }
        }
    }

    fun saveManualPickup(
        code: String,
        brand: PickupStationBrand,
        locationHint: String,
    ) {
        val cleanCode = code.trim()
        if (cleanCode.isEmpty()) return
        viewModelScope.launch {
            repository.insertManual(
                code = cleanCode,
                brand = brand,
                stationName = brand.displayName,
                locationHint = locationHint.trim(),
            )
            syncSystemState()
            showAddSheet.value = false
            selectedTab.value = MainTab.PENDING
            _events.emit(MainUiEvent.ShowMessage("已添加取件码 $cleanCode"))
        }
    }

    fun updateAutoLaunchTarget(target: LaunchTarget) {
        viewModelScope.launch {
            repository.updateAutoLaunchTarget(target)
        }
    }

    fun saveLockerLink(keyword: String, url: String) {
        val cleanKeyword = keyword.trim()
        val cleanUrl = url.trim()
        if (cleanKeyword.isEmpty() || cleanUrl.isEmpty()) return
        viewModelScope.launch {
            repository.saveLockerLink(cleanKeyword, cleanUrl)
            _events.emit(MainUiEvent.ShowMessage("已保存柜点链接"))
        }
    }

    fun deleteLockerLink(id: Long) {
        viewModelScope.launch {
            repository.deleteLockerLink(id)
        }
    }

    fun testOpenLockerLink(url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return
        val currentTarget = uiState.value.settings.autoLaunchTarget
        val testTarget = when (currentTarget) {
            LaunchTarget.NONE, LaunchTarget.WECHAT -> LaunchTarget.ALIPAY_LOCKER
            else -> currentTarget
        }
        systemActions.testOpenLockerLink(cleanUrl, testTarget)
    }

    fun updateShowOngoingNotification(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateShowOngoingNotification(enabled)
            syncSystemState()
        }
    }

    fun updateNotificationPermission(granted: Boolean) {
        if (notificationPermission.update(granted)) {
            viewModelScope.launch { systemActions.syncNotification() }
        }
    }

    fun requestPinWidget() {
        val requested = systemActions.requestPinWidget()
        if (!requested) {
            viewModelScope.launch {
                _events.emit(
                    MainUiEvent.ShowMessage("当前桌面不支持一键添加，请在桌面长按添加 BoxTap 小组件"),
                )
            }
        }
    }

    private suspend fun syncSystemState() {
        systemActions.refreshWidget()
        systemActions.syncNotification()
    }

    private data class LocalControls(
        val selectedTab: MainTab,
        val isScanningSms: Boolean,
        val showAddSheet: Boolean,
        val showSettingsSheet: Boolean,
    )

    companion object {
        fun factory(
            repository: PickupRepository,
            systemActions: SystemActions,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
                    return MainViewModel(repository, systemActions) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}

internal class NotificationPermissionState {
    private var current: Boolean? = null

    fun update(granted: Boolean): Boolean {
        val wasDenied = current == false
        current = granted
        return wasDenied && granted
    }
}
