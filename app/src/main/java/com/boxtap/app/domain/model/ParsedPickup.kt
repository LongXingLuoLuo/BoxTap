package com.boxtap.app.domain.model

data class ParsedPickup(
    val code: String,
    val brand: PickupStationBrand,
    val stationName: String,
    val courierName: String = "",
    val locationHint: String = "",
    val rawMessage: String = "",
)
