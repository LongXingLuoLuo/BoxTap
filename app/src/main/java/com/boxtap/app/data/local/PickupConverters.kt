package com.boxtap.app.data.local

import androidx.room.TypeConverter
import com.boxtap.app.domain.model.PickupSource
import com.boxtap.app.domain.model.PickupStationBrand
import com.boxtap.app.domain.model.PickupStatus

class PickupConverters {
    @TypeConverter fun encodeBrand(value: PickupStationBrand): String = value.name
    @TypeConverter fun decodeBrand(value: String): PickupStationBrand = PickupStationBrand.valueOf(value)

    @TypeConverter fun encodeSource(value: PickupSource): String = value.name
    @TypeConverter fun decodeSource(value: String): PickupSource = PickupSource.valueOf(value)

    @TypeConverter fun encodeStatus(value: PickupStatus): String = value.name
    @TypeConverter fun decodeStatus(value: String): PickupStatus = PickupStatus.valueOf(value)
}
