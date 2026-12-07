package com.muyeon.app.auth

import android.content.Context
import com.muyeon.app.domain.models.device_info.DeviceInfo
import com.muyeon.app.ui.common.NativeHttp
import org.json.JSONObject

/**
 * 기기·푸시 토큰을 서버에 회원으로 묶어 저장 — 웹 AuthContext.syncNativeAfterAuth →
 *   common/deviceService.setDeviceInfoSvc(POST /user/account/saveDeviceInfo)와 같은 값.
 *   ★ 2026-11-27 언제 보낼지는 DeviceSync 가 정한다(로그인·앞으로 나옴·알림 허용 결과·새 토큰).
 *   ★ 2026-12-07 푸시는 마지막으로 로그인한 기기에만 — 로그인 때만 loginYn=Y(서버가 이 회원의 다른 기기 토큰을 지운다).
 *    앱 복귀·새 토큰 등 평소 동기화는 loginYn 을 싣지 않는다(실으면 두 기기가 번갈아 서로의 토큰을 지운다).
 *    로그아웃 때는 [clear] 로 이 기기 토큰을 서버에서 지운다(clearDeviceInfo — 인증 불필요).
 */
object DeviceRegistration {
    fun body(d: DeviceInfo, login: Boolean = false): JSONObject = JSONObject()
        .put("deviceOsCd", d.systemName)
        .put("deviceId", d.deviceId)
        .put("deviceBrand", d.deviceModel)
        .put("deviceSystemVer", d.systemVersion)
        .put("deviceUniqId", "")
        .put("deviceAppVer", d.appVersion)
        .put("deviceToken", d.deviceToken)
        .put("osType", "Android")
        .put("notiPermissionYn", if (d.pushNotificationStatus == com.muyeon.app.utils.Constants.AUTHORIZED) "Y" else "N")
        .apply { if (login) put("loginYn", "Y") }

    /** ★ 2026-12-07 로그아웃 — 서버에서 이 기기 푸시 토큰을 지운다(clearDeviceInfo 요청 본문). */
    fun clearBody(deviceToken: String): JSONObject = JSONObject().put("deviceToken", deviceToken)

    /** @return 서버가 2xx 로 받았으면 true. */
    suspend fun send(context: Context, d: DeviceInfo, login: Boolean = false): Boolean =
        NativeHttp(context.applicationContext).call(PATH, "POST", body(d, login)).isSuccess

    /** ★ 2026-12-07 @return 서버가 2xx 로 받았으면 true. 실패는 무시해도 된다(다음 로그인 기기가 loginYn 으로 지운다). */
    suspend fun clear(context: Context, deviceToken: String): Boolean =
        NativeHttp(context.applicationContext).call(CLEAR_PATH, "POST", clearBody(deviceToken)).isSuccess

    private const val PATH = "/user/account/saveDeviceInfo"
    private const val CLEAR_PATH = "/user/account/clearDeviceInfo"
}
