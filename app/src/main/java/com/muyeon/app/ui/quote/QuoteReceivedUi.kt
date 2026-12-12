package com.muyeon.app.ui.quote

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.muyeon.app.BuildConfig
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.ui.common.MuyeonColors
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 받은견적 화면 공용 UI 헬퍼(라벨/시간/이미지) + 소형 컴포넌트(아바타·배지·빈상태)
 *  — iOS `QuoteReceivedUI.swift` + `MyQuotesListView.QuoteEmptyState` 1:1.
 *  라벨은 웹 constants/quoteCategories.js 와 1:1 동기화.
 */
object QuoteUi {

    /** 카테고리 9종 (웹 QUOTE_CATEGORIES 와 동일). 문진용 QuoteCategory.all(8종)과 달리 'hobby' 포함. */
    val categoryLabels: Map<String, String> = mapOf(
        "ballet" to "발레", "barre" to "바레", "korean" to "한국무용", "modern" to "현대무용",
        "practical" to "실용무용", "balletfit" to "발레핏", "pilates" to "필라테스", "musical" to "뮤지컬", "hobby" to "취미무용",
    )

    fun categoryLabel(id: String?): String {
        if (id == null) return "레슨"
        return categoryLabels[id] ?: id
    }

    /** 헤더 제목용 — 카테고리 + '레슨'. 라벨이 이미 '레슨'이면 중복 방지('레슨 레슨' → '레슨'). */
    fun categoryTitle(id: String?): String {
        val label = categoryLabel(id)
        return if (label == "레슨") "레슨" else "$label 레슨"
    }

    fun statusLabel(s: String?): String = when (s) {
        "OPEN" -> "견적 받는 중"
        "MATCHED" -> "매칭 완료"
        "CLOSED" -> "완료"
        "CANCELED" -> "취소됨"
        "EXPIRED" -> "견적 마감"
        "DECLINED" -> "강사님이 사양했어요"   // ★ 2026-11-14 지정 강사가 정중히 거절(iOS 같은 글자)
        else -> s ?: ""
    }

    fun statusColor(s: String?): Color = when (s) {
        "MATCHED" -> MuyeonColors.green          // 채택/매칭 완료 = 초록(진행중과 구분)
        "OPEN" -> MuyeonColors.orange            // 견적 받는 중 = 주황(대기 상태 시인성)
        "CANCELED", "EXPIRED", "DECLINED" -> MuyeonColors.textSub
        else -> MuyeonColors.primary
    }

    /** 이미지 URL — 절대(http)면 그대로, 상대경로면 baseURL 접두(iOS 실사고 대응). */
    fun imageUrl(path: String?): String? {
        if (path.isNullOrEmpty()) return null
        return if (path.startsWith("http")) path else BuildConfig.API_BASE_URL + path
    }

    /** ISO8601 → epoch millis (fractional 유무 모두 허용). 실패 시 null. */
    fun parseDate(iso: String?): Long? {
        if (iso.isNullOrEmpty()) return null
        for (pattern in ISO_PATTERNS) {
            runCatching {
                val f = SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                return f.parse(iso)?.time
            }
        }
        return null
    }

    /** ISO8601 → 상대시간(간단). iOS QuoteUI.relativeTime 과 동일 임계값. */
    fun relativeTime(iso: String?): String {
        val time = parseDate(iso) ?: return ""
        val diff = (System.currentTimeMillis() - time) / 1000.0
        if (diff < 60) return "방금"
        if (diff < 3600) return "${(diff / 60).toInt()}분 전"
        if (diff < 86400) return "${(diff / 3600).toInt()}시간 전"
        if (diff < 86400 * 7) return "${(diff / 86400).toInt()}일 전"
        return SimpleDateFormat("yyyy.MM.dd", Locale.KOREA).format(Date(time))
    }

    /** 구조화 금액 → (단위 접두, 금액). 예: (60000, PER_SESSION) → ("회당", "60,000원"). 금액이 없으면 null. */
    fun priceParts(amount: Int?, unit: String?): Pair<String, String>? {
        if (amount == null) return null
        val won = String.format(Locale.KOREA, "%,d", amount)
        // ★ 2026-12-09 전체(TOTAL)는 '총' — 예전엔 접두 없이 금액만이라 회당과 헷갈렸다.
        val prefix = when (unit) {
            "PER_MONTH" -> "월"
            "TOTAL" -> "총"
            else -> "회당"
        }
        return prefix to "${won}원"
    }

    /** 구조화 금액 → 표시 문자열. 예: (60000, PER_SESSION) → "회당 60,000원", TOTAL → "총 60,000원". 없으면 메모, 그것도 없으면 "협의 가능". */
    fun priceText(amount: Int?, unit: String?, fallback: String?): String {
        priceParts(amount, unit)?.let { (prefix, won) -> return "$prefix $won" }
        if (!fallback.isNullOrEmpty()) return fallback
        return "협의 가능"
    }

    /** 서버 KST 기준(D-2/D-1 안내와 같은 달력 기준). */
    val KST: ZoneId = ZoneId.of("Asia/Seoul")

    /** 견적 만료 시각(epoch ms). 서버 expiresAt 우선, 없으면 요청일 + 30×24h(서버 QUOTE_EXPIRY_DAYS). */
    fun expiryMillis(createdAtISO: String?, expiresAtISO: String? = null, days: Int = 30): Long? {
        parseDate(expiresAtISO)?.let { return it }
        val created = parseDate(createdAtISO) ?: return null
        return created + days * 86_400_000L
    }

    /**
     * 견적 만료까지 남은 일수 — 오늘(KST)과 만료 시각의 KST 날짜 사이 달력 일수.
     *  양수=남음, 0=오늘 만료일, 음수=지난 날. (서버 D-2/D-1 안내와 같은 계산)
     */
    fun daysUntilExpiry(
        createdAtISO: String?,
        expiresAtISO: String? = null,
        days: Int = 30,
        nowMillis: Long = System.currentTimeMillis(),
    ): Int? {
        val expiry = expiryMillis(createdAtISO, expiresAtISO, days) ?: return null
        return kstDaysBetween(nowMillis, expiry)
    }

    /** 두 시각의 KST 날짜 차이(to - from, 일). */
    fun kstDaysBetween(fromMillis: Long, toMillis: Long): Int {
        val from = Instant.ofEpochMilli(fromMillis).atZone(KST).toLocalDate()
        val to = Instant.ofEpochMilli(toMillis).atZone(KST).toLocalDate()
        return ChronoUnit.DAYS.between(from, to).toInt()
    }

    /** 만료 표시 문구 — "N일 후 만료" / "내일 만료" / "오늘 만료" / "만료됨". 날짜 정보 없으면 null. */
    fun expiryLabel(
        createdAtISO: String?,
        expiresAtISO: String? = null,
        days: Int = 30,
        nowMillis: Long = System.currentTimeMillis(),
    ): String? {
        val expiry = expiryMillis(createdAtISO, expiresAtISO, days) ?: return null
        if (expiry <= nowMillis) return "만료됨"
        val d = kstDaysBetween(nowMillis, expiry)
        return when {
            d >= 2 -> "${d}일 후 만료"
            d == 1 -> "내일 만료"
            else -> "오늘 만료"
        }
    }

    private val ISO_PATTERNS = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )
}

/** 강사 아바타(원형, Coil 캐시 + 이니셜 폴백) — iOS QuoteAvatar. */
@Composable
fun QuoteAvatar(image: String?, name: String, size: Dp = 52.dp, modifier: Modifier = Modifier) {
    val url = QuoteUi.imageUrl(image)
    Box(
        modifier.size(size).clip(CircleShape).background(MuyeonColors.placeholder),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(
                model = url, contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                placeholder = com.muyeon.app.ui.components.imageLoadingPainter(),
            )
        } else {
            Text(
                name.take(1),
                fontFamily = customFontFamily, fontWeight = FontWeight.SemiBold,
                fontSize = (size.value * 0.38f).sp, color = MuyeonColors.secondary,
            )
        }
    }
}

/**
 * 응답자 겹침 아바타 — 2명 이상이면 원형 프로필을 겹쳐서 표시(최대 4). iOS QuoteAvatarStack.
 *  1명 이하면 단일 QuoteAvatar 와 동일. 행 레이아웃 폭은 단일 아바타와 같게 유지한다.
 */
@Composable
fun QuoteAvatarStack(images: List<String?>, fallbackName: String, size: Dp = 52.dp) {
    val shown = images.take(4)
    val n = maxOf(shown.size, 1)
    if (n <= 1) {
        QuoteAvatar(shown.firstOrNull(), fallbackName, size)
        return
    }
    val sub = size * 0.68f          // 개별 아바타 지름
    val step = sub * 0.60f          // 겹침 간격(작을수록 많이 겹침)
    val width = sub + step * (n - 1)
    Box(Modifier.width(size), contentAlignment = Alignment.Center) {
        Box(Modifier.width(width).height(sub)) {
            shown.forEachIndexed { idx, img ->
                Box(
                    Modifier
                        .offset(x = step * idx)
                        .zIndex((n - idx).toFloat())   // 왼쪽(앞) 아바타가 위로
                        .border(2.dp, MuyeonColors.surface, CircleShape),
                ) {
                    QuoteAvatar(img, fallbackName, sub)
                }
            }
        }
    }
}

/** 소형 배지(칩) — 평점/전공/상태. iOS QuotePill. */
@Composable
fun QuotePill(text: String, color: Color = MuyeonColors.primary, filled: Boolean = false) {
    Text(
        text,
        fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp,
        lineHeight = 13.sp,
        color = if (filled) Color.White else color,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) color else color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

