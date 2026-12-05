package com.muyeon.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.muyeon.app.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import androidx.core.content.edit
import com.muyeon.app.webview.WebViewActivity

class MyFirebaseMessagingService : FirebaseMessagingService() {
    private val tag = "FCMService"
    private lateinit var prefs: SharedPreferences
    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(com.muyeon.app.utils.Constants.PREFS_NAME, Context.MODE_PRIVATE)
        createNotificationChannel()
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
            if (permission != PackageManager.PERMISSION_GRANTED) {
                Log.w(tag, "Notification permission not granted, skipping notification")
                return
            }
        }

        var title: String? = null
        var body: String? = null
        var notificationType: String? = null
        var notificationUrl: String? = null
        val customData = mutableMapOf<String, String>()

        if (remoteMessage.data.isNotEmpty()) {
            val data = remoteMessage.data

            title = data["title"]
            body = data["body"]
            // ⚠️ 키 계약은 muyeon-backend 의 buildDeeplinkData(notifications.service.ts) 가 정한다.
            //    거기서 보내는 건 "type" / "url" 이다. notification_type / notification_url 은
            //    후니드 시절 키라 서버가 한 번도 보낸 적이 없다 → 늘 null 이 되어
            //    모든 url 딥링크가 홈으로 떨어졌다(채팅 roomId 경로만 우연히 살아 있었음).
            //    구 키는 하위호환으로 남겨 두고 신 키를 우선한다.
            notificationType = data["type"] ?: data["notification_type"]
            notificationUrl = data["url"] ?: data["notification_url"]

            // ⚠️ "type"/"url" 은 일부러 standardFields 에 넣지 않는다 — customData 로도 흘려보내야
            //    아래 showNotification 의 채팅 분기(customData["type"] == "chat_message")와
            //    네이티브 딥링크용 부가키(roomId/lessonId 등)가 그대로 동작한다.
            val standardFields = setOf("title", "body", "notification_type", "notification_url", "notification_id")
            data.forEach { (key, value) ->
                if (key !in standardFields) {
                    customData[key] = value
                }
            }
        }

        remoteMessage.notification?.let { n ->
            if (title.isNullOrEmpty()) title = n.title
            if (body.isNullOrEmpty()) body = n.body
        }

        val finalTitle = title.orDefault { getString(R.string.app_name) }
        val finalBody = body.orDefault { getString(R.string.notification) }
        val finalType = notificationType ?: "unknown"
        val finalUrl = notificationUrl
        
        when (finalType) {
            "booking_success" -> {
                Log.d(tag, "✅ Handling booking_success notification")
                showNotification(finalTitle, finalBody, finalUrl, customData)
            }
            else -> {
                showNotification(finalTitle, finalBody, finalUrl, customData)
            }
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(tag, "🔑 FCM 새 토큰 발급: $token")
        // commit — 바로 아래 동기화가 이 캐시에서 새 토큰을 읽는다.
        prefs.edit(commit = true) { putString(com.muyeon.app.utils.Constants.KEY_FCM_TOKEN, token) }
        // ★ 2026-11-27 새 토큰을 서버에(비로그인이면 DeviceSync 가 건너뛴다 — 다음 로그인 때 보낸다).
        runCatching { org.koin.java.KoinJavaComponent.get<com.muyeon.app.auth.DeviceSync>(com.muyeon.app.auth.DeviceSync::class.java).sync() }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                com.muyeon.app.utils.Constants.CHANNEL_ID,
                com.muyeon.app.utils.Constants.CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = com.muyeon.app.utils.Constants.CHANNEL_DESCRIPTION
                enableVibration(true)
                setShowBadge(true)
            }

            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun showNotification(
        title: String,
        body: String,
        url: String?,
        customData: Map<String, String> = emptyMap()
    ) {
        // 채팅 푸시는 웹뷰가 아니라 네이티브 채팅방으로 직행한다(iOS routePushPayload 와 같은 분기).
        //  · survey_response(설문 응답·수정) → 방 진입 후 dispatchId 의 설문 카드로 스크롤
        //  · 채팅 계열 type(화이트리스트) → 방 진입. proposalId 가 있으면 그 약속 제안 카드로 스크롤
        //  · type 이 없으면(구버전 서버) roomId 만으로 방을 연다(iOS 하위호환과 같다)
        //  그 외는 기존 웹뷰 경로 유지.
        val chatRoomId = customData["roomId"]?.toIntOrNull()?.takeIf { it > 0 }
        val pushType = customData["type"]
        // AI 작성 완료 — 그 흐름 화면을 앞에서 보고 있으면 화면이 이미 결과로 바뀌므로 알림을 띄우지 않는다.
        if (pushType == com.muyeon.app.ui.assistant.AssistantOverlay.PUSH_DRAFT_READY && com.muyeon.app.ui.assistant.AssistantOverlay.isWatchingFlow) return
        val isSurveyResponse = pushType == "survey_response"
        val opensChat = chatRoomId != null &&
            (isSurveyResponse || pushType == null || pushType in CHAT_PUSH_TYPES)
        // ★ 2026-12-05 채팅 푸시 — 앱 쓰는 중이면 위 배너(TopBanner), 보고 있는 방이면 아무것도, 뒤에 있으면 방마다 묶은 채팅 알림.
        val isChat = !isSurveyResponse && com.muyeon.app.service.ChatNotifier.isChatPush(pushType, chatRoomId)
        val route = com.muyeon.app.ui.common.banner.TopBannerRules.routeChatPush(
            foreground = com.muyeon.app.ui.common.banner.TopBannerCenter.appForeground,
            isChat = isChat, roomId = chatRoomId,
            viewingRoomId = com.muyeon.app.ui.common.banner.TopBannerCenter.viewingRoomId,
        )
        when (route) {
            com.muyeon.app.ui.common.banner.TopBannerRules.PushRoute.SKIP -> return
            com.muyeon.app.ui.common.banner.TopBannerRules.PushRoute.BANNER -> {
                // ★ 12-06 브랜드 간판 — 서버는 이미 제목을 브랜드 이름으로 보낸다. 데이터에 senderBrand(JSON)가 실려 오면 이름·로고를 그걸로.
                val pushBrand = customData["senderBrand"]?.let { raw -> runCatching { com.muyeon.app.ui.chat.ChatBrand.from(org.json.JSONObject(raw)) }.getOrNull() }
                val item = com.muyeon.app.ui.common.banner.TopBannerItem(
                    image = if (pushBrand != null) pushBrand.logo else customData["senderImage"] ?: customData["image"],
                    name = pushBrand?.name ?: title, title = pushBrand?.name ?: title, body = body,
                    actionLabel = getString(R.string.shopdm_banner_view),
                    roomId = chatRoomId, roomTitle = if (pushType == "chat_message") title else null,
                )
                android.os.Handler(android.os.Looper.getMainLooper()).post { com.muyeon.app.ui.common.banner.TopBannerCenter.show(item) }
                return
            }
            com.muyeon.app.ui.common.banner.TopBannerRules.PushRoute.SYSTEM -> Unit
        }
        val intent = if (opensChat && chatRoomId != null) {
            com.muyeon.app.ui.chat.ChatActivity.roomIntent(
                this, chatRoomId,
                // 푸시 제목은 채팅 메시지일 때만 상대 이름이다 — 그 외에는 방 상세에서 이름을 채운다.
                title = if (pushType == "chat_message") title else null,
                dispatchId = if (isSurveyResponse) customData["dispatchId"]?.toIntOrNull() else null,
                proposalId = if (isSurveyResponse) null else customData["proposalId"]?.toIntOrNull(),
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        } else {
            // ★ 2026-11-07 푸시 목적지는 앱 루트(탭 셸)가 받는다 — 앱 탭 주소면 탭, 아니면 웹 창.
            Intent(this, com.muyeon.app.ui.main.MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                if (!url.isNullOrEmpty()) putExtra("notification_url", url)
                customData.forEach { (k, v) -> putExtra(k, v) }
            }
        }

        val notificationId = System.currentTimeMillis().toInt()
        val pendingIntent = PendingIntent.getActivity(
            this,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (isChat && chatRoomId != null) {
            com.muyeon.app.service.ChatNotifier.notify(this, chatRoomId, title, body, pendingIntent)
            return
        }

        val notification = NotificationCompat.Builder(this, com.muyeon.app.utils.Constants.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(notificationId, notification)
    }

    private fun String?.orDefault(default: () -> String) = if (this.isNullOrBlank()) default() else this

    private companion object {
        /** 네이티브 채팅방으로 여는 푸시 type — iOS CustomAppDelegate chatPushTypes 와 같은 목록. */
        val CHAT_PUSH_TYPES = setOf(
            "chat_message", "chat_request", "QUOTE_NEW", "QUOTE_REQUEST", "quote_request", "new_message",
            "QUOTE_ACCEPTED", "LESSON_CONFIRM_NUDGE",
            "LESSON_PROPOSAL", "LESSON_PROPOSAL_DECLINED",
            "LESSON_COMPLETE_CANCELED",
        )
    }
}