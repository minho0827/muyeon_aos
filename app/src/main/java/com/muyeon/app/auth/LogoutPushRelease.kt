package com.muyeon.app.auth

/**
 * ★ 2026-12-07 로그아웃할 때 이 기기 푸시 토큰을 서버에서 지운다(POST /user/account/clearDeviceInfo).
 *
 *  전에는 로그아웃이 로컬 토큰만 지워, 로그아웃한 폰에도 그 계정 푸시가 계속 왔다.
 *  모든 로그아웃 길(설정·MY 로그아웃 · 약관 거절·소셜 가입 그만두기 · 인증 차단 화면 로그아웃 · 웹 로그아웃·탈퇴(deleteToken) ·
 *  강제 로그아웃(다른 기기 로그인·정지·토큰 만료))이 TokenManager.clearTokens 를 지나므로 거기서 [run] 한 번.
 *
 *  순서: ① 서버 지우기 요청을 걸어 둔다(기다리지 않음 — 비동기) ② 로컬 토큰을 지운다.
 *   지우기 요청을 거는 데 실패해도(예외) 로그아웃은 그대로 진행한다. 네트워크 실패는 DeviceSync 가 삼킨다.
 */
object LogoutPushRelease {
    /**
     * @param loggedIn 지금 로그인 상태인지 — 비로그인(이미 로그아웃)이면 서버에 묻지 않는다.
     * @param cachedFcmToken 저장해 둔 FCM 토큰(Constants.KEY_FCM_TOKEN). 없으면 null 로 넘겨 release 가 다시 구한다.
     * @param release 서버 지우기 요청(비동기로 걸기만 한다).
     * @param clearLocal 로컬 토큰 지우기 — 늘 실행한다.
     */
    fun run(
        loggedIn: Boolean,
        cachedFcmToken: String?,
        release: (token: String?) -> Unit,
        clearLocal: () -> Unit,
    ) {
        if (loggedIn) {
            val token = cachedFcmToken?.trim()?.takeIf { DeviceSyncPolicy.isUsableToken(it) }
            runCatching { release(token) }
        }
        clearLocal()
    }
}
