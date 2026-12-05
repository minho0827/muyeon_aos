package com.muyeon.app.ui.style.realtime

import android.util.Log
import com.muyeon.app.BuildConfig
import com.muyeon.domain.common.TokenStore
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

/** ★ 2026-12-05 3차 스타일 실시간 이벤트 — 서버 `/style` 네임스페이스. */
sealed interface StyleRealtimeEvent {
    /** style:new — 새 글이 VISIBLE 로 저장됨. */
    data class New(val postId: Long, val authorId: Long?, val categories: List<String>, val brands: List<String>) : StyleRealtimeEvent

    /** style:removed — 글이 지워지거나 숨겨짐. */
    data class Removed(val postId: Long) : StyleRealtimeEvent

    companion object {
        /** 서버 몸(JSON) → 이벤트. postId 가 없으면 null(버린다). 단위 시험이 부른다. */
        fun parseNew(json: JSONObject?): New? {
            val id = json?.optLong("postId", 0L)?.takeIf { it > 0 } ?: return null
            return New(
                postId = id,
                authorId = json.optLong("authorId", 0L).takeIf { it > 0 },
                categories = json.optJSONArray("categories").strings(),
                brands = json.optJSONArray("brands").strings(),
            )
        }

        fun parseRemoved(json: JSONObject?): Removed? = json?.optLong("postId", 0L)?.takeIf { it > 0 }?.let { Removed(it) }

        private fun JSONArray?.strings(): List<String> =
            if (this == null) emptyList() else (0 until length()).mapNotNull { i -> optString(i).trim().takeIf { it.isNotEmpty() && it != "null" } }
    }
}

/** 스타일 탭이 쓰는 실시간 창구 — 시험에서는 가짜로 바꾼다. */
interface StyleRealtimeSource {
    val events: SharedFlow<StyleRealtimeEvent>
    /** 연결(이미 연결돼 있으면 아무 일 없음). 실패는 조용히 넘어간다. */
    fun start()
    /** 끊기(화면이 안 보이거나 앱이 백그라운드). */
    fun stop()
}

/**
 * ★ 12-05 3차 `/style` 소켓 — 로그인 없이도 연결된다(토큰이 있으면 같이 보낸다).
 *   채팅 소켓(ChatSocketManager)과 같은 함정 회피: 인터셉터 없는 따로 된 OkHttp · readTimeout 0 · 새로 만들기 전 off()+disconnect().
 *   서버가 아직 이 네임스페이스를 안 열었으면 connect_error 만 나고 화면은 그대로다(로그만, 세션 확인·알림 없음).
 *   다시 연결은 소켓이 스스로(2초 간격, 최대 [MAX_RECONNECT] 번) — 탭이 안 보이면 [stop] 으로 멈춘다.
 */
class StyleSocket(private val tokens: TokenStore) : StyleRealtimeSource {
    private val _events = MutableSharedFlow<StyleRealtimeEvent>(extraBufferCapacity = 32)
    override val events: SharedFlow<StyleRealtimeEvent> = _events.asSharedFlow()

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    @Volatile private var socket: Socket? = null

    @Synchronized
    override fun start() {
        if (socket != null) return
        val s = runCatching { IO.socket(URI.create(BuildConfig.API_BASE_URL.trimEnd('/') + NAMESPACE), options()) }
            .onFailure { Log.w(TAG, "만들기 실패 — ${it.message}") }
            .getOrNull() ?: return
        socket = s
        s.on(Socket.EVENT_CONNECT) { Log.i(TAG, "연결됨") }
        s.on(Socket.EVENT_CONNECT_ERROR) { a -> Log.w(TAG, "연결 실패(조용히 넘어감) — ${a.firstOrNull()}") }
        s.on(EV_NEW) { a -> StyleRealtimeEvent.parseNew(a.firstOrNull() as? JSONObject)?.let { _events.tryEmit(it) } }
        s.on(EV_REMOVED) { a -> StyleRealtimeEvent.parseRemoved(a.firstOrNull() as? JSONObject)?.let { _events.tryEmit(it) } }
        runCatching { s.connect() }.onFailure { Log.w(TAG, "connect 실패 — ${it.message}") }
    }

    @Synchronized
    override fun stop() {
        socket?.also { runCatching { it.off(); it.disconnect() } }
        socket = null
    }

    private fun options(): IO.Options {
        val b = IO.Options.builder()
            .setPath("/socket.io/")
            .setForceNew(true)
            .setReconnection(true)
            .setReconnectionDelay(2_000L)
            .setReconnectionAttempts(MAX_RECONNECT)
        tokens.accessToken()?.let { b.setAuth(mapOf("token" to it)) }
        val o = b.build()
        o.callFactory = http
        o.webSocketFactory = http
        return o
    }

    private companion object {
        const val TAG = "StyleSocket"
        const val NAMESPACE = "/style"
        const val EV_NEW = "style:new"
        const val EV_REMOVED = "style:removed"
        /** 서버가 아직 없을 때 끝없이 두드리지 않게. 탭을 다시 보면 [start] 로 새로 시작한다. */
        const val MAX_RECONNECT = 10
    }
}
