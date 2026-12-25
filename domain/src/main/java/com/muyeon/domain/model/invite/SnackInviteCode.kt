package com.muyeon.domain.model.invite

import com.muyeon.domain.common.KeyValueStore

// ★ 2026-12-26 간식 친구 초대 — 받은 간식 초대 코드 보관·가입 때 전송(서버 POST /auth/register · PATCH /auth/me/social-complete 의 snackInviteCode·snackInviteSource).
//   1,000P 친구 초대([InviteCodeRules])와 코드 · 링크 · 보관 칸을 하나도 같이 쓰지 않는다.

/** 코드를 받은 경로 — 서버 snackInviteSource 값과 같은 이름(WEB_LINK 는 웹 전용이라 앱에는 없음). */
enum class SnackInviteSource { APP_LINK, AOS_REFERRER }

/** 기기에 보관한 간식 초대 코드. [savedAt] = 보관 시각(ms). */
data class PendingSnackInvite(val code: String, val source: SnackInviteSource, val savedAt: Long)

/**
 * 간식 초대 코드 규칙(순수 로직) — 서버 snack-invites 모듈과 같은 모양.
 *  · 대문자·숫자 6자리, 글자 집합 [CHARSET](0·O·1·I·L 없음)
 *  · 보관 기간 30일([TTL_MS])
 */
object SnackInviteCodeRules {
    const val CHARSET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    const val LENGTH = 6
    const val TTL_MS = 30L * 24 * 60 * 60 * 1000

    private val SHAPE = Regex("^[$CHARSET]{$LENGTH}$")
    /** 앱 링크 경로 /snack/<코드> (앱 실행용 /app/snack/<코드> 포함). */
    private val PATH = Regex("^(?:/app)?/snack/([^/?#]+)/?$")

    /** 앞뒤 공백 제거·대문자로 맞춘 뒤 모양이 맞으면 코드, 아니면 null. */
    fun normalize(raw: String?): String? = raw?.trim()?.uppercase()?.takeIf { SHAPE.matches(it) }

    fun isValid(raw: String?): Boolean = normalize(raw) != null

    /** 보관 후 30일이 지났으면 true. 기기 시계가 뒤로 가 [savedAt] 이 미래면 만료로 본다(기간을 알 수 없음). */
    fun isExpired(savedAt: Long, now: Long): Boolean = now < savedAt || now - savedAt >= TTL_MS

    /** 링크 경로 → 코드. /snack/<코드> 가 아니거나 모양이 틀리면 null. */
    fun codeFromPath(path: String?): String? = path?.let { PATH.find(it) }?.groupValues?.get(1)?.let(::normalize)

    /** Play 설치 referrer(aid=…&utm_source=…&sinv=…) → sinv 코드. 없거나 모양이 틀리면 null. */
    fun codeFromReferrer(referrer: String?): String? {
        if (referrer.isNullOrBlank()) return null
        val raw = referrer.split('&').firstNotNullOfOrNull { part ->
            val i = part.indexOf('=')
            if (i <= 0) null else runCatching {
                val key = java.net.URLDecoder.decode(part.substring(0, i), "UTF-8")
                if (key == "sinv") java.net.URLDecoder.decode(part.substring(i + 1), "UTF-8") else null
            }.getOrNull()
        }
        return normalize(raw)
    }

    /** 저장 문자열 "코드|출처|시각". */
    fun encode(p: PendingSnackInvite): String = "${p.code}|${p.source.name}|${p.savedAt}"

    fun decode(s: String?): PendingSnackInvite? {
        val parts = s?.split('|') ?: return null
        if (parts.size != 3) return null
        val code = normalize(parts[0]) ?: return null
        val source = runCatching { SnackInviteSource.valueOf(parts[1]) }.getOrNull() ?: return null
        val at = parts[2].toLongOrNull() ?: return null
        return PendingSnackInvite(code, source, at)
    }
}

/**
 * 받은 간식 초대 코드 보관소 — 기기 저장소(KeyValueStore · prefs `muyeon.uiState`) 키 [KEY].
 *  새 코드가 오면 덮어쓴다(설치 referrer 는 [save] overwrite=false — 이미 있으면 두기).
 *  기기 것(로그아웃해도 남김) — 가입 성공 때 [clear].
 */
class SnackInviteCodeStore(
    private val store: KeyValueStore,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** 보관했으면 true. 코드 모양이 틀리면 저장하지 않는다. */
    @Synchronized
    fun save(rawCode: String?, source: SnackInviteSource, overwrite: Boolean = true): Boolean {
        val code = SnackInviteCodeRules.normalize(rawCode) ?: return false
        if (!overwrite && pending() != null) return false
        store.putString(KEY, SnackInviteCodeRules.encode(PendingSnackInvite(code, source, now())))
        return true
    }

    /** 30일 안의 보관 코드. 만료·깨진 값은 지우고 null. */
    @Synchronized
    fun pending(): PendingSnackInvite? {
        val raw = store.getString(KEY) ?: return null
        val p = SnackInviteCodeRules.decode(raw)
        if (p == null || SnackInviteCodeRules.isExpired(p.savedAt, now())) {
            store.putString(KEY, null)
            return null
        }
        return p
    }

    @Synchronized
    fun clear() = store.putString(KEY, null)

    companion object {
        const val KEY = "snackInvite.pending"
    }
}
