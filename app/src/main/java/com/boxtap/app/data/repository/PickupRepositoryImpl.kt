package com.boxtap.app.data.repository

import com.boxtap.app.data.local.LockerLinkDao
import com.boxtap.app.data.local.LockerLinkEntity
import com.boxtap.app.data.local.PickupDao
import com.boxtap.app.data.local.PickupEntity
import com.boxtap.app.data.preferences.AppPreferences
import com.boxtap.app.domain.model.LaunchTarget
import com.boxtap.app.domain.model.LockerLink
import com.boxtap.app.domain.model.ParsedPickup
import com.boxtap.app.domain.model.PickupSource
import com.boxtap.app.domain.model.PickupStationBrand
import com.boxtap.app.domain.repository.PickupRepository
import kotlinx.coroutines.flow.map

class PickupRepositoryImpl(
    private val dao: PickupDao,
    private val preferences: AppPreferences,
    private val lockerLinkDao: LockerLinkDao,
) : PickupRepository {
    override fun observePending() = dao.observePending().map { items -> items.map(PickupEntity::toDomain) }

    override fun observePickedUp() = dao.observePickedUp().map { items -> items.map(PickupEntity::toDomain) }

    override fun observeSettings() = preferences.settings

    override suspend fun getPendingList() = dao.getPendingList().map(PickupEntity::toDomain)

    override suspend fun getItemById(id: Long) = dao.getItemById(id)?.toDomain()

    override suspend fun getActivePending() = dao.getActivePending()?.toDomain()

    override suspend fun insertIfNew(parsed: ParsedPickup, source: PickupSource, createdAt: Long): Long? {
        val item = PickupEntity(
            code = parsed.code,
            brand = parsed.brand,
            stationName = parsed.stationName,
            courierName = parsed.courierName,
            locationHint = parsed.locationHint,
            rawMessage = parsed.rawMessage,
            source = source,
            createdAt = createdAt,
        )
        val earliest = createdAt.coerceAtLeast(Long.MIN_VALUE + DEDUP_WINDOW_MS) - DEDUP_WINDOW_MS
        val latest = createdAt.coerceAtMost(Long.MAX_VALUE - DEDUP_WINDOW_MS) + DEDUP_WINDOW_MS
        return dao.insertIfNew(item, earliest, latest)
    }

    override suspend fun insertManual(
        code: String,
        brand: PickupStationBrand,
        stationName: String,
        locationHint: String,
    ): Long = dao.insert(
        PickupEntity(
            code = code.trim(),
            brand = brand,
            stationName = stationName,
            locationHint = locationHint,
            source = PickupSource.MANUAL,
            createdAt = System.currentTimeMillis(),
        ),
    )

    override suspend fun markPickedUp(id: Long) = dao.markPickedUp(id, System.currentTimeMillis())?.toDomain()

    override suspend fun restorePending(id: Long) = dao.restorePending(id)

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun clearPickedUp() =
        dao.clearPickedUp(System.currentTimeMillis() - HIDDEN_RETENTION_MS)

    override suspend fun updateAutoLaunchTarget(target: LaunchTarget) = preferences.updateAutoLaunchTarget(target)

    override suspend fun updateShowOngoingNotification(enabled: Boolean) =
        preferences.updateShowOngoingNotification(enabled)

    override suspend fun getSettings() = preferences.settings.value

    override fun observeLockerLinks() = lockerLinkDao.observeLockerLinks().map { links ->
        links.map(LockerLinkEntity::toDomain)
    }

    override suspend fun getLockerLinks() = lockerLinkDao.getLockerLinks().map(LockerLinkEntity::toDomain)

    override suspend fun findMatchingLockerLink(
        stationName: String,
        locationHint: String,
        rawMessage: String,
    ): LockerLink? = lockerLinkDao.getLockerLinks().firstOrNull { link ->
        val keyword = link.keyword
        locationHint.contains(keyword, ignoreCase = true) ||
            stationName.contains(keyword, ignoreCase = true) ||
            rawMessage.contains(keyword, ignoreCase = true)
    }?.toDomain()

    override suspend fun saveLockerLink(keyword: String, url: String) = lockerLinkDao.saveLockerLink(keyword, url)

    override suspend fun deleteLockerLink(id: Long) = lockerLinkDao.deleteLockerLink(id)

    private companion object {
        const val HIDDEN_RETENTION_MS = 30 * 24 * 60 * 60 * 1000L
        const val DEDUP_WINDOW_MS = 24 * 60 * 60 * 1000L
    }
}
