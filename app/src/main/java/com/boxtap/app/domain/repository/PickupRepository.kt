package com.boxtap.app.domain.repository

import com.boxtap.app.domain.model.AppSettings
import com.boxtap.app.domain.model.LaunchTarget
import com.boxtap.app.domain.model.LockerLink
import com.boxtap.app.domain.model.ParsedPickup
import com.boxtap.app.domain.model.PickupItem
import com.boxtap.app.domain.model.PickupSource
import com.boxtap.app.domain.model.PickupStationBrand
import kotlinx.coroutines.flow.Flow

interface PickupRepository {
    fun observePending(): Flow<List<PickupItem>>
    fun observePickedUp(): Flow<List<PickupItem>>
    fun observeSettings(): Flow<AppSettings>
    suspend fun getPendingList(): List<PickupItem>
    suspend fun getItemById(id: Long): PickupItem?
    suspend fun getActivePending(): PickupItem?

    suspend fun insertIfNew(
        parsed: ParsedPickup,
        source: PickupSource,
        createdAt: Long = System.currentTimeMillis(),
    ): Long?

    suspend fun insertManual(
        code: String,
        brand: PickupStationBrand,
        stationName: String,
        locationHint: String = "",
    ): Long

    suspend fun markPickedUp(id: Long): PickupItem?
    suspend fun restorePending(id: Long)
    suspend fun delete(id: Long)
    suspend fun clearPickedUp()
    suspend fun updateAutoLaunchTarget(target: LaunchTarget)
    suspend fun updateShowOngoingNotification(enabled: Boolean)
    suspend fun getSettings(): AppSettings

    fun observeLockerLinks(): Flow<List<LockerLink>>
    suspend fun getLockerLinks(): List<LockerLink>
    suspend fun findMatchingLockerLink(
        stationName: String,
        locationHint: String = "",
        rawMessage: String = "",
    ): LockerLink?
    suspend fun saveLockerLink(keyword: String, url: String): Long
    suspend fun deleteLockerLink(id: Long)
}
