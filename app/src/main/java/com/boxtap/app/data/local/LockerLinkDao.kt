package com.boxtap.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class LockerLinkDao {
    @Query("SELECT * FROM locker_links ORDER BY LENGTH(keyword) DESC, id ASC")
    abstract fun observeLockerLinks(): Flow<List<LockerLinkEntity>>

    @Query("SELECT * FROM locker_links ORDER BY LENGTH(keyword) DESC, id ASC")
    abstract suspend fun getLockerLinks(): List<LockerLinkEntity>

    @Insert
    protected abstract suspend fun insert(link: LockerLinkEntity): Long

    @Query("UPDATE locker_links SET url = :url WHERE id = :id")
    protected abstract suspend fun updateUrl(id: Long, url: String)

    @Transaction
    open suspend fun saveLockerLink(keyword: String, url: String): Long {
        val trimmedKeyword = keyword.trim()
        require(trimmedKeyword.isNotEmpty()) { "Locker link keyword must not be blank" }
        val trimmedUrl = url.trim()
        val existing = getLockerLinks().firstOrNull { it.keyword.equals(trimmedKeyword, ignoreCase = true) }
            ?: return insert(LockerLinkEntity(keyword = trimmedKeyword, url = trimmedUrl))
        updateUrl(existing.id, trimmedUrl)
        return existing.id
    }

    @Query("DELETE FROM locker_links WHERE id = :id")
    abstract suspend fun deleteLockerLink(id: Long)
}
