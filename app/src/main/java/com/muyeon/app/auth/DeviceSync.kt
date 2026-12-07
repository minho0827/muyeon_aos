package com.muyeon.app.auth

import android.content.Context
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.muyeon.app.ui.device_info.DeviceInfoViewModel
import com.muyeon.app.utils.TokenManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * ★ 2026-11-27 기기·푸시 토큰·알림 허용 상태를 서버(saveDeviceInfo)와 맞춘다(Koin single).
 *
 *  전에는 로그인 때 한 번만 보냈다 — 알림 허용 안내(PushPrimer)는 로그인 뒤라 서버엔 '꺼짐'이 남았다.
 *  계기: 로그인(force) · 앱이 앞으로 나옴(DeviceSyncLifecycleObserver) · 알림 허용 결과 · 새 FCM 토큰(onNewToken).
 *  (토큰·허용·앱 버전·회원)이 마지막으로 보낸 것과 같으면 건너뛴다. 로그아웃 때 기억을 지운다(SessionResets).
 *  ★ 2026-12-07 푸시는 마지막 로그인 기기에만 — 로그인([sync] login=true)만 loginYn=Y(다른 기기 토큰 삭제).
 *   앱 복귀·새 토큰(onNewToken)·알림 허용 결과는 login=false. 로그아웃 때 [releaseOnLogout] 로 이 기기 토큰을 서버에서 지운다.
 */
class DeviceSync(context: Context, store: DeviceSyncStore) {
    private val app = context.applicationContext
    private val runner = DeviceSyncRunner(store)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** @param login 로그인 직후(AuthSession) — loginYn=Y 로 보낸다(같은 상태여도 보낸다). */
    fun sync(force: Boolean = false, login: Boolean = false) {
        val userId = TokenManager.accountKey(TokenManager.getAccessToken(app)) ?: return
        DeviceInfoViewModel(app).getDeviceInfo { d ->
            val fp = DeviceFingerprint(
                token = d.deviceToken,
                allowed = NotificationManagerCompat.from(app).areNotificationsEnabled(),
                appVersion = d.appVersion,
                userId = userId,
            )
            scope.launch {
                // 기다리는 사이 계정이 바뀌었으면 보내지 않는다.
                if (TokenManager.accountKey(TokenManager.getAccessToken(app)) != userId) return@launch
                val sent = runner.run(fp, force, login) { asLogin -> DeviceRegistration.send(app, d, asLogin) }
                if (sent) Log.i(TAG, "saveDeviceInfo 보냄 allowed=${fp.allowed} force=$force login=$login")
            }
        }
    }

    fun clear() = runner.clear()

    /**
     * ★ 2026-12-07 로그아웃 — 이 기기 푸시 토큰을 서버에서 지운다(기다리지 않음, 실패는 무시).
     *  저장된 토큰이 없으면 FCM 에서 다시 구한다. 보내기와 같은 Mutex 로 차례로(바로 다시 로그인해도 새 저장을 지우지 않게).
     */
    fun releaseOnLogout(cachedToken: String?) {
        scope.launch {
            runner.exclusive {
                withTimeoutOrNull(RELEASE_TIMEOUT_MS) {
                    val token = cachedToken
                        ?: runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()
                    if (token == null || !DeviceSyncPolicy.isUsableToken(token)) return@withTimeoutOrNull
                    val ok = DeviceRegistration.clear(app, token)
                    Log.i(TAG, "clearDeviceInfo ok=$ok")
                }
            }
        }
    }

    private companion object {
        const val TAG = "DeviceSync"
        const val RELEASE_TIMEOUT_MS = 10_000L
    }
}
