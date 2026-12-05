package com.muyeon.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import com.muyeon.app.R

/**
 * ★ 2026-12-05 채팅 알림 정리 — 채팅 전용 채널 · 방마다 한 알림으로 묶기(MessagingStyle) · 보고 있는 방은 알림 안 띄움.
 *   알림 번호는 방 번호로 정해 같은 방 메시지가 한 알림에 쌓인다. 방을 열면 그 방 알림을 지운다.
 */
object ChatNotifier {
    const val CHANNEL_ID = "muyeon_chat"
    private const val GROUP = "muyeon_chat_group"
    private const val ID_BASE = 0x4D590000 // 다른 알림(시각 기반 번호)과 겹치지 않게

    /** 방 → 알림 번호(순수 함수, 단위 시험). */
    fun notificationId(roomId: Int): Int = ID_BASE + (roomId and 0xFFFF)

    /** 이 type 이면 채팅 알림(방마다 묶음)·앱 쓰는 중 위 배너로 다룬다. */
    val CHAT_TYPES = setOf("chat_message", "chat_request", "new_message")

    fun isChatPush(type: String?, roomId: Int?): Boolean = roomId != null && roomId > 0 && (type == null || type in CHAT_TYPES)

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.shopdm_chat_channel_name), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.shopdm_chat_channel_desc)
                enableVibration(true)
                setShowBadge(true)
            },
        )
    }

    /** 방 알림에 한 줄 더 — 이미 떠 있는 같은 방 알림의 대화를 이어 붙인다. */
    fun notify(context: Context, roomId: Int, sender: String, body: String, contentIntent: PendingIntent) {
        ensureChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val id = notificationId(roomId)
        val me = Person.Builder().setName(context.getString(R.string.shopdm_chat_me)).build()
        val existing = runCatching {
            nm.activeNotifications.firstOrNull { it.id == id }?.notification?.let {
                NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(it)
            }
        }.getOrNull()
        val style = existing ?: NotificationCompat.MessagingStyle(me)
        style.addMessage(body, System.currentTimeMillis(), Person.Builder().setName(sender).setKey("room-$roomId").build())
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ic_launcher_foreground)
            .setStyle(style)
            .setContentTitle(sender)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(GROUP)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setContentIntent(contentIntent)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()
        nm.notify(id, n)
    }

    /** 그 방을 열었다 — 쌓인 알림을 지운다. */
    fun cancelRoom(context: Context, roomId: Int) {
        runCatching { (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(notificationId(roomId)) }
    }
}
