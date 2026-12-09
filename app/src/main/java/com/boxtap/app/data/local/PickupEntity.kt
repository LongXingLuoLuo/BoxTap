package com.boxtap.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.boxtap.app.domain.model.PickupItem
import com.boxtap.app.domain.model.PickupSource
import com.boxtap.app.domain.model.PickupStationBrand
import com.boxtap.app.domain.model.PickupStatus

@Entity(
    tableName = "pickups",
    indices = [
        Index(value = ["status", "createdAt"]),
        Index(value = ["status", "pickedUpAt", "createdAt"]),
        Index(value = ["code", "createdAt"]),
    ],
)
data class PickupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val brand: PickupStationBrand,
    val stationName: String,
    val courierName: String = "",
    val locationHint: String = "",
    val rawMessage: String = "",
    val status: PickupStatus = PickupStatus.PENDING,
    val source: PickupSource,
    val createdAt: Long,
    val pickedUpAt: Long? = null,
    @ColumnInfo(defaultValue = "0") val isHidden: Boolean = false,
) {
    fun toDomain() = PickupItem(
        id = id,
        code = code,
        brand = brand,
        stationName = stationName,
        courierName = courierName,
        locationHint = locationHint,
        rawMessage = rawMessage,
        status = status,
        source = source,
        createdAt = createdAt,
        pickedUpAt = pickedUpAt,
    )
}
