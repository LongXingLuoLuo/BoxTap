package com.boxtap.app.domain.model

data class PickupItem(
    val id: Long = 0L,
    val code: String,
    val brand: PickupStationBrand,
    val stationName: String,
    val courierName: String = "",
    val locationHint: String = "",
    val rawMessage: String = "",
    val status: PickupStatus = PickupStatus.PENDING,
    val source: PickupSource = PickupSource.SMS_BROADCAST,
    val createdAt: Long = System.currentTimeMillis(),
    val pickedUpAt: Long? = null,
)
