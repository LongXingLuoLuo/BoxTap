package com.boxtap.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.boxtap.app.domain.model.PickupStationBrand
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PickupDao {
    @Query("SELECT * FROM pickups WHERE status = 'PENDING' ORDER BY createdAt DESC, id DESC")
    abstract fun observePending(): Flow<List<PickupEntity>>

    @Query("SELECT * FROM pickups WHERE status = 'PICKED_UP' AND isHidden = 0 ORDER BY pickedUpAt DESC, createdAt DESC, id DESC")
    abstract fun observePickedUp(): Flow<List<PickupEntity>>

    @Query("SELECT * FROM pickups WHERE status = 'PENDING' ORDER BY createdAt DESC, id DESC")
    abstract suspend fun getPendingList(): List<PickupEntity>

    @Query("SELECT * FROM pickups WHERE status = 'PENDING' ORDER BY createdAt DESC, id DESC LIMIT 1")
    abstract suspend fun getActivePending(): PickupEntity?

    @Query("SELECT * FROM pickups WHERE id = :id")
    abstract suspend fun getItemById(id: Long): PickupEntity?

    @Insert
    abstract suspend fun insert(item: PickupEntity): Long

    @Query("SELECT * FROM pickups WHERE code = :code AND brand = :brand AND createdAt BETWEEN :earliest AND :latest")
    protected abstract suspend fun findDuplicateCandidates(
        code: String,
        brand: PickupStationBrand,
        earliest: Long,
        latest: Long,
    ): List<PickupEntity>

    @Transaction
    open suspend fun insertIfNew(item: PickupEntity, earliest: Long, latest: Long): Long? {
        val location = normalizeLocation(item.locationHint)
        val duplicate = findDuplicateCandidates(item.code, item.brand, earliest, latest).any { candidate ->
            val candidateLocation = normalizeLocation(candidate.locationHint)
            (item.rawMessage.isNotBlank() && candidate.rawMessage == item.rawMessage) ||
                location.isEmpty() || candidateLocation.isEmpty() || location == candidateLocation
        }
        if (duplicate) return null
        return insert(item)
    }

    @Query("UPDATE pickups SET status = 'PICKED_UP', pickedUpAt = :pickedUpAt WHERE id = :id AND status = 'PENDING'")
    protected abstract suspend fun markPendingAsPickedUp(id: Long, pickedUpAt: Long)

    @Transaction
    open suspend fun markPickedUp(id: Long, pickedUpAt: Long): PickupEntity? {
        markPendingAsPickedUp(id, pickedUpAt)
        return getActivePending()
    }

    @Query("UPDATE pickups SET status = 'PENDING', pickedUpAt = NULL, isHidden = 0 WHERE id = :id")
    abstract suspend fun restorePending(id: Long)

    @Query("DELETE FROM pickups WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("UPDATE pickups SET isHidden = 1 WHERE status = 'PICKED_UP'")
    protected abstract suspend fun hidePickedUp()

    @Query("DELETE FROM pickups WHERE status = 'PICKED_UP' AND isHidden = 1 AND pickedUpAt < :cutoff")
    protected abstract suspend fun deleteOldHiddenPickups(cutoff: Long)

    @Transaction
    open suspend fun clearPickedUp(cutoff: Long) {
        hidePickedUp()
        deleteOldHiddenPickups(cutoff)
    }

    private fun normalizeLocation(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC)
            .filterNot(Char::isWhitespace)
            .lowercase(Locale.ROOT)
}
