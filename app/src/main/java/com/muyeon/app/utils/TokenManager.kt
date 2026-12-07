package com.muyeon.app.utils

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import com.muyeon.app.data.api_endpoint.TokenAPI
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import androidx.core.content.edit

object TokenManager {
    private const val PREF_NAME = "secure_prefs_v2"
    private const val KEY_STORE_ALIAS = "token_key_alias"

    private const val KEY_ACCESS_TOKEN = "access_token"
    private const val KEY_REFRESH_TOKEN = "refresh_token"
    private const val KEY_ACCESS_TOKEN_IV = "access_token_iv"
    private const val KEY_REFRESH_TOKEN_IV = "refresh_token_iv"

    // Define a constant for the cipher algorithm
    private const val AES_GCM_NO_PADDING_ALGORITHM = "AES/GCM/NoPadding"

    // Use regular SharedPreferences since we're handling the encryption
    private fun getRegularPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    private fun getSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)

        if (!keyStore.containsAlias(KEY_STORE_ALIAS)) {
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore"
            )
            val keyGenParameterSpec = KeyGenParameterSpec.Builder(
                KEY_STORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()

            keyGenerator.init(keyGenParameterSpec)
            return keyGenerator.generateKey()
        }
        return keyStore.getKey(KEY_STORE_ALIAS, null) as SecretKey
    }

    fun saveTokens(context: Context, accessToken: String, refreshToken: String) {
        val key = getSecretKey()
        val cipher = Cipher.getInstance(AES_GCM_NO_PADDING_ALGORITHM)

        // Encrypt Access Token
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val encryptedAccessToken = cipher.doFinal(accessToken.toByteArray(Charsets.UTF_8))
        val accessTokenIV = cipher.iv

        // Encrypt Refresh Token
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val encryptedRefreshToken = cipher.doFinal(refreshToken.toByteArray(Charsets.UTF_8))
        val refreshTokenIV = cipher.iv

        // Save encrypted data and IVs to SharedPreferences
        getRegularPrefs(context).edit {
            putString(KEY_ACCESS_TOKEN, Base64.encodeToString(encryptedAccessToken, Base64.DEFAULT))
            putString(KEY_ACCESS_TOKEN_IV, Base64.encodeToString(accessTokenIV, Base64.DEFAULT))
            putString(
                KEY_REFRESH_TOKEN,
                Base64.encodeToString(encryptedRefreshToken, Base64.DEFAULT)
            )
            putString(KEY_REFRESH_TOKEN_IV, Base64.encodeToString(refreshTokenIV, Base64.DEFAULT))
        }
        // ★ 2026-11-09 다른 계정이면(비회원 → 회원 포함) 앞 계정 기억값을 지우고 화면이 다시 읽게 알린다. 같은 회원 토큰 갱신은 그대로.
        com.muyeon.domain.common.SessionEvents.onAccount(accountKey(accessToken))
        notifyFloatingAuthChanged()
    }

    /** 계정 구분값 — JWT sub(회원 번호). 못 읽으면 토큰 자체(그래도 로그인은 로그인). */
    fun accountKey(token: String?): String? {
        val t = token?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val json = String(Base64.decode(t.split(".")[1], Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP))
            org.json.JSONObject(json).opt("sub")?.toString()?.takeIf { it.isNotBlank() }
        }.getOrNull() ?: "t:${t.hashCode()}"
    }

    fun getAccessToken(context: Context): String? {
        // 네이티브 API 가 X-Active-Type 헤더를 붙일 수 있게 앱 컨텍스트를 묶어 둔다(모든 API 가 토큰부터 읽음).
        com.muyeon.app.webview.ActiveRole.bind(context)
        val encryptedToken = getRegularPrefs(context).getString(KEY_ACCESS_TOKEN, null)
        val iv = getRegularPrefs(context).getString(KEY_ACCESS_TOKEN_IV, null)

        return if (encryptedToken != null && iv != null) {
            try {
                val key = getSecretKey()
                val cipher = Cipher.getInstance(AES_GCM_NO_PADDING_ALGORITHM)
                val ivSpec = GCMParameterSpec(128, Base64.decode(iv, Base64.DEFAULT))
                cipher.init(Cipher.DECRYPT_MODE, key, ivSpec)
                val decryptedBytes = cipher.doFinal(Base64.decode(encryptedToken, Base64.DEFAULT))
                String(decryptedBytes, Charsets.UTF_8)
            } catch (e: Exception) {
                Log.e("TokenManager", "Decryption failed for access token", e)
                null
            }
        } else {
            null
        }
    }

    fun getRefreshToken(context: Context): String? {
        val encryptedToken = getRegularPrefs(context).getString(KEY_REFRESH_TOKEN, null)
        val iv = getRegularPrefs(context).getString(KEY_REFRESH_TOKEN_IV, null)

        return if (encryptedToken != null && iv != null) {
            try {
                val key = getSecretKey()
                val cipher = Cipher.getInstance(AES_GCM_NO_PADDING_ALGORITHM)
                val ivSpec = GCMParameterSpec(128, Base64.decode(iv, Base64.DEFAULT))
                cipher.init(Cipher.DECRYPT_MODE, key, ivSpec)
                val decryptedBytes = cipher.doFinal(Base64.decode(encryptedToken, Base64.DEFAULT))
                String(decryptedBytes, Charsets.UTF_8)
            } catch (e: Exception) {
                Log.e("TokenManager", "Decryption failed for refresh token", e)
                null
            }
        } else {
            null
        }
    }

    fun clearTokens(context: Context) {
        // ★ 2026-12-07 로컬 토큰을 지우기 전에 이 기기 푸시 토큰을 서버에서 지우는 요청을 건다(기다리지 않음 · 실패해도 로그아웃 진행).
        //  모든 로그아웃 길이 여기를 지난다 — 로그아웃한 폰에 그 계정 푸시가 계속 오던 문제(LogoutPushRelease).
        val prefs = getRegularPrefs(context)
        com.muyeon.app.auth.LogoutPushRelease.run(
            loggedIn = prefs.getString(KEY_ACCESS_TOKEN, null) != null,
            // FCM 토큰은 토큰 저장소가 아니라 fcm_prefs 에 있다(MyFirebaseMessagingService·DeviceInfoViewModel 이 저장).
            cachedFcmToken = context.getSharedPreferences(com.muyeon.app.utils.Constants.PREFS_NAME, Context.MODE_PRIVATE)
                .getString(com.muyeon.app.utils.Constants.KEY_FCM_TOKEN, null),
            release = { token ->
                org.koin.java.KoinJavaComponent.get<com.muyeon.app.auth.DeviceSync>(com.muyeon.app.auth.DeviceSync::class.java)
                    .releaseOnLogout(token)
            },
        ) { clearLocalTokens(context) }
    }

    private fun clearLocalTokens(context: Context) {
        getRegularPrefs(context).edit {
            remove(KEY_ACCESS_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .remove(KEY_ACCESS_TOKEN_IV)
                .remove(KEY_REFRESH_TOKEN_IV)
                .remove(com.muyeon.app.utils.Constants.KEY_FCM_TOKEN)
        }
        // 다음 계정이 앞 계정의 활성유형을 X-Active-Type 으로 물려받지 않게
        com.muyeon.app.webview.ActiveRole.clear(context)
        // ★ 2026-11-09 로그아웃 한 곳 — 모든 로그아웃 길이 여기를 지난다(SessionResets · 화면 onAccountChanged).
        com.muyeon.domain.common.SessionEvents.onAccount(null)
        notifyFloatingAuthChanged()
    }

    private fun notifyFloatingAuthChanged() {
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            com.muyeon.app.ui.floating.FloatingState.requestRefresh()
        }
    }

    suspend fun checkToken(context: Context): WebMessageStatus? {
        val accessToken =
            getAccessToken(context)
        val refreshToken =
            getRefreshToken(context)

        if (accessToken.isNullOrEmpty() || refreshToken.isNullOrEmpty()) {
            return WebMessageStatus.NOT_AUTHENTICATED
        }
        return TokenAPI.refreshToken(context, accessToken, refreshToken)
    }
}