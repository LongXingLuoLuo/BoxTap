package com.boxtap.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.boxtap.app.domain.model.LockerLink

@Entity(tableName = "locker_links")
data class LockerLinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val keyword: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toDomain() = LockerLink(id = id, keyword = keyword, url = url, createdAt = createdAt)
}
