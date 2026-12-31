package com.chiyin.carmusic.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceModeTest {
    @Test
    fun fromIdParsesAllSupportedModes() {
        assertEquals(DeviceMode.PHONE, DeviceMode.fromId("phone"))
        assertEquals(DeviceMode.TABLET, DeviceMode.fromId("tablet"))
        assertEquals(DeviceMode.CAR, DeviceMode.fromId("car"))
    }

    @Test
    fun fromIdReturnsNullForMissingOrUnknownValue() {
        assertNull(DeviceMode.fromId(null))
        assertNull(DeviceMode.fromId(""))
        assertNull(DeviceMode.fromId("steering_wheel"))
    }

    @Test
    fun idsAreUniqueAndStable() {
        assertEquals(listOf("phone", "tablet", "car"), DeviceMode.entries.map { it.id })
    }
}
