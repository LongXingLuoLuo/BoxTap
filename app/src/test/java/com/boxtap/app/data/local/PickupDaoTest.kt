package com.boxtap.app.data.local

import com.boxtap.app.domain.model.PickupSource
import com.boxtap.app.domain.model.PickupStationBrand
import com.boxtap.app.domain.model.PickupStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PickupDaoTest {
    private val dao = InMemoryPickupDao()
    private val pickup = PickupEntity(
        code = "8312",
        brand = PickupStationBrand.JINLINBAO,
        stationName = "近邻宝",
        locationHint = "3号柜",
        rawMessage = "近邻宝包裹已到 3号柜，取件码 8312。",
        source = PickupSource.SMS_BROADCAST,
        createdAt = 10 * DAY,
    )

    @Test fun allowsSameCodeAtDifferentLockersOrBrands() = runBlocking {
        dao.insert(pickup)
        assertNotNull(dao.insertRecent(pickup.copy(locationHint = "8号柜", rawMessage = "8号柜取件码 8312")))
        assertNotNull(dao.insertRecent(pickup.copy(brand = PickupStationBrand.HIVEBOX)))
    }

    @Test fun matchesRawMessageNormalizedLocationAndMissingLocation() = runBlocking {
        dao.insert(pickup)
        assertNull(dao.insertRecent(pickup.copy(locationHint = "8号柜")))
        assertNull(dao.insertRecent(pickup.copy(locationHint = "　３ 号柜 ", rawMessage = "另一条消息")))
        assertNull(dao.insertRecent(pickup.copy(locationHint = " ", rawMessage = "通知栏简略内容")))
    }

    @Test fun matchesWhenStoredLocationIsMissing() = runBlocking {
        dao.insert(pickup.copy(locationHint = "", rawMessage = "通知栏简略内容"))
        assertNull(dao.insertRecent(pickup))
    }

    @Test fun permitsReusedCodeAfterTwentyFourHours() = runBlocking {
        dao.insert(pickup)
        assertNull(dao.insertRecent(pickup.copy(createdAt = pickup.createdAt + DAY)))
        assertNotNull(dao.insertRecent(pickup.copy(createdAt = pickup.createdAt + DAY + 1)))
    }

    @Test fun clearingHistoryKeepsRecentSmsDedupAndPurgesOldRecords() = runBlocking {
        val recent = dao.insert(pickup.copy(status = PickupStatus.PICKED_UP, pickedUpAt = 11 * DAY))
        val old = dao.insert(pickup.copy(
            code = "5839", status = PickupStatus.PICKED_UP, pickedUpAt = DAY, isHidden = true,
        ))
        val pending = dao.insert(pickup.copy(code = "1234"))
        dao.clearPickedUp(cutoff = 2 * DAY)

        assertTrue(dao.observePickedUp().first().isEmpty())
        assertTrue(dao.getItemById(recent)?.isHidden == true)
        assertNull(dao.getItemById(old))
        assertNotNull(dao.getItemById(pending))
        assertNull(dao.insertRecent(pickup.copy(source = PickupSource.SMS_INBOX_SCAN)))
    }

    private suspend fun PickupDao.insertRecent(item: PickupEntity) =
        insertIfNew(item, item.createdAt - DAY, item.createdAt + DAY)

    private class InMemoryPickupDao : PickupDao() {
        private val rows = linkedMapOf<Long, PickupEntity>()
        private var nextId = 1L

        override fun observePending() = flowOf(rows.values.filter { it.status == PickupStatus.PENDING })
        override fun observePickedUp() = flowOf(rows.values.filter { it.status == PickupStatus.PICKED_UP && !it.isHidden })
        override suspend fun getPendingList() = observePending().first()
        override suspend fun getActivePending() = getPendingList().firstOrNull()
        override suspend fun getItemById(id: Long) = rows[id]
        override suspend fun insert(item: PickupEntity): Long {
            val id = nextId++
            rows[id] = item.copy(id = id)
            return id
        }

        override suspend fun findDuplicateCandidates(
            code: String,
            brand: PickupStationBrand,
            earliest: Long,
            latest: Long,
        ) = rows.values.filter { it.code == code && it.brand == brand && it.createdAt in earliest..latest }

        override suspend fun markPendingAsPickedUp(id: Long, pickedUpAt: Long) {
            error("Unused in these tests")
        }

        override suspend fun restorePending(id: Long) {
            error("Unused in these tests")
        }

        override suspend fun delete(id: Long) {
            rows.remove(id)
        }

        override suspend fun hidePickedUp() {
            rows.replaceAll { _, item ->
                if (item.status == PickupStatus.PICKED_UP) item.copy(isHidden = true) else item
            }
        }

        override suspend fun deleteOldHiddenPickups(cutoff: Long) {
            rows.values.removeAll {
                it.status == PickupStatus.PICKED_UP && it.isHidden && (it.pickedUpAt ?: Long.MAX_VALUE) < cutoff
            }
        }
    }

    private companion object {
        const val DAY = 86_400_000L
    }
}
