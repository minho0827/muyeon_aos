package com.muyeon.app.auth

import com.muyeon.app.domain.models.device_info.DeviceInfo
import com.muyeon.app.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** ★ 2026-12-07 loginYn=Y 는 로그인 동기화에만 — 평소 동기화에 실으면 두 기기가 서로의 토큰을 지운다. */
class DeviceRegistrationTest {
    private val d = DeviceInfo(
        deviceId = "id", deviceName = "n", deviceModel = "m", systemName = "Android", systemVersion = "15",
        appVersion = "1.1.63", deviceToken = "tok", cameraStatus = "", galleryStatus = "", locationStatus = "",
        pushNotificationStatus = Constants.AUTHORIZED,
    )

    @Test fun normalSync_hasNoLoginYn() {
        assertFalse(DeviceRegistration.body(d).has("loginYn"))
        assertFalse(DeviceRegistration.body(d, login = false).has("loginYn"))
    }

    @Test fun loginSync_hasLoginYnY() {
        val b = DeviceRegistration.body(d, login = true)
        assertEquals("Y", b.getString("loginYn"))
        assertEquals("tok", b.getString("deviceToken"))
        assertEquals("Y", b.getString("notiPermissionYn"))
    }

    @Test fun clearBody_hasDeviceTokenOnly() {
        val b = DeviceRegistration.clearBody("tok")
        assertEquals("tok", b.getString("deviceToken"))
        assertEquals(1, b.length())
    }
}
