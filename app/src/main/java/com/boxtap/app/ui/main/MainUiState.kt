package com.boxtap.app.ui.main

import com.boxtap.app.domain.model.AppSettings
import com.boxtap.app.domain.model.LockerLink
import com.boxtap.app.domain.model.PickupItem

enum class MainTab {
    PENDING,
    PICKED_UP,
}

data class MainUiState(
    val selectedTab: MainTab = MainTab.PENDING,
    val pendingItems: List<PickupItem> = emptyList(),
    val pickedUpItems: List<PickupItem> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val lockerLinks: List<LockerLink> = emptyList(),
    val isScanningSms: Boolean = false,
    val isLoading: Boolean = true,
    val showAddSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
)

sealed interface MainUiEvent {
    data class ShowMessage(
        val message: String,
        val undoItemId: Long? = null,
    ) : MainUiEvent
}
