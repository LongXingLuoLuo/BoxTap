package com.boxtap.app.system

import com.boxtap.app.domain.model.AppSettings
import com.boxtap.app.domain.model.LaunchTarget
import com.boxtap.app.domain.model.LockerLink
import com.boxtap.app.domain.model.ParsedPickup
import com.boxtap.app.domain.model.PickupItem
import com.boxtap.app.domain.model.PickupSource
import com.boxtap.app.domain.model.PickupStationBrand
import com.boxtap.app.domain.repository.PickupRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PickupNotificationSyncTest {
    private val first = PickupItem(id = 1, code = "8312", brand = PickupStationBrand.JINLINBAO, stationName = "近邻宝")
    private val second = first.copy(id = 2, code = "5839")
    private val repository = TestRepository(listOf(first, second))
    private val updates = mutableListOf<Pair<Long, Int>?>()
    private val sync = PickupNotificationSync(repository, { item, count -> updates.add(item.id to count) }, { updates.add(null) })

    @Test fun dismissesWithSwitchOffOrNoPendingItems() = runBlocking {
        repository.enabled = false
        sync.refresh()
        repository.enabled = true
        sync.refresh()
        repository.pending = emptyList()
        sync.refresh()

        assertEquals(listOf(null, 1L to 2, null), updates)
    }

    @Test fun concurrentRefreshReadsPendingListOnlyAfterPreviousRefreshFinishes() = runBlocking {
        val readingSettings = CompletableDeferred<Unit>()
        val resumeRefresh = CompletableDeferred<Unit>()
        repository.beforeReadingSettings = {
            readingSettings.complete(Unit)
            resumeRefresh.await()
        }
        val firstRefresh = launch { sync.refresh() }
        readingSettings.await()

        repository.pending = listOf(second)
        val secondRefresh = launch(start = CoroutineStart.UNDISPATCHED) { sync.refresh() }
        val readsWhileFirstRefreshIsRunning = repository.pendingReads
        resumeRefresh.complete(Unit)
        firstRefresh.join()
        secondRefresh.join()

        assertEquals(1, readsWhileFirstRefreshIsRunning)
        assertEquals(listOf(1L to 2, 2L to 1), updates)
    }

    @Test fun clipboardSelectionMustStillBePending() = runBlocking {
        sync.refresh(preferredItemId = second.id)
        repository.pending = listOf(first)
        sync.refresh(preferredItemId = second.id)

        assertEquals(listOf(2L to 2, 1L to 1), updates)
    }

    private class TestRepository(var pending: List<PickupItem>) : PickupRepository {
        var enabled = true
        var pendingReads = 0
        var beforeReadingSettings: suspend () -> Unit = {}

        override suspend fun getPendingList(): List<PickupItem> {
            pendingReads++
            return pending
        }

        override suspend fun getSettings(): AppSettings {
            beforeReadingSettings()
            return AppSettings(showOngoingNotification = enabled)
        }

        override fun observePending() = flowOf(pending)
        override fun observePickedUp() = flowOf(emptyList<PickupItem>())
        override fun observeSettings() = flowOf(AppSettings(showOngoingNotification = enabled))
        override suspend fun getItemById(id: Long) = pending.find { it.id == id }
        override suspend fun getActivePending() = pending.firstOrNull()
        override suspend fun insertIfNew(parsed: ParsedPickup, source: PickupSource, createdAt: Long): Long? =
            error("Unused in these tests")
        override suspend fun insertManual(code: String, brand: PickupStationBrand, stationName: String, locationHint: String): Long =
            error("Unused in these tests")
        override suspend fun markPickedUp(id: Long): PickupItem? = error("Unused in these tests")
        override suspend fun restorePending(id: Long): Unit = error("Unused in these tests")
        override suspend fun delete(id: Long): Unit = error("Unused in these tests")
        override suspend fun clearPickedUp(): Unit = error("Unused in these tests")
        override suspend fun updateAutoLaunchTarget(target: LaunchTarget): Unit = error("Unused in these tests")
        override suspend fun updateShowOngoingNotification(enabled: Boolean): Unit = error("Unused in these tests")
        override fun observeLockerLinks() = flowOf(emptyList<LockerLink>())
        override suspend fun getLockerLinks(): List<LockerLink> = emptyList()
        override suspend fun findMatchingLockerLink(
            stationName: String,
            locationHint: String,
            rawMessage: String,
        ): LockerLink? = null
        override suspend fun saveLockerLink(keyword: String, url: String): Long = error("Unused in these tests")
        override suspend fun deleteLockerLink(id: Long): Unit = error("Unused in these tests")
    }
}
