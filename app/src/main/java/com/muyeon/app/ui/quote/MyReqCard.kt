package com.muyeon.app.ui.quote

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muyeon.app.ui.format.KstDates
import com.muyeon.app.ui.reqlist.reqStyle
import com.muyeon.app.ui.theme.AppColors
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** ★ 2026-12-19 내 레슨 요청 카드의 글 — 화면 밖에서 시험. */
object MyReqCardText {
    private val KST = ZoneId.of("Asia/Seoul")

    fun title(q: MyQuoteSummary): String = q.cardTitle?.takeIf { it.isNotBlank() } ?: "${QuoteUi.categoryLabel(q.categoryId)} 레슨"
    fun category(q: MyQuoteSummary): String = q.categoryLabel?.takeIf { it.isNotBlank() } ?: QuoteUi.categoryLabel(q.categoryId)
    fun dayTime(q: MyQuoteSummary): String =
        listOfNotNull(q.dayLabels?.takeIf { it.isNotEmpty() }?.joinToString(" · "), q.timeLabels?.takeIf { it.isNotEmpty() }?.joinToString(" · "))
            .joinToString(" ").ifBlank { "-" }
    fun format(q: MyQuoteSummary): String = q.formatLabels?.takeIf { it.isNotEmpty() }?.joinToString(" · ") ?: "-"
    fun region(q: MyQuoteSummary): String = q.regionLabel?.takeIf { it.isNotBlank() } ?: q.region ?: "-"

    /** "12/19" — 한국 날짜. */
    fun md(iso: String?): String? = KstDates.localDate(iso)?.let { "${it.monthValue}/${it.dayOfMonth}" }

    /** 마감까지 남은 날 — 오늘이면 0. 모르면 null. */
    fun daysLeft(expiresAt: String?, today: LocalDate = LocalDate.now(KST)): Long? =
        KstDates.localDate(expiresAt)?.let { ChronoUnit.DAYS.between(today, it).coerceAtLeast(0) }

    /** 마감 탭으로 갈 카드인가 — 서버 open 칸 우선, 없으면 상태 · 만료. */
    fun isDone(q: MyQuoteSummary): Boolean = q.open?.let { !it } ?: (q.status != "OPEN" && q.status != null || q.expired == true)
}

/**
 * ★ 2026-12-19 내 레슨 요청 카드(4-1 A안) — 강사용 요청서 카드와 같은 틀(위 장르 · 제목 · 대상 · 3칸 표 · 아래 견적 줄).
 *   색은 주황 하나(새 견적 · [견적 보기]) + 따뜻한 회색. 마감 카드는 흐리게, 버튼은 [다시 요청].
 */
@Composable
fun MyReqCard(q: MyQuoteSummary, done: Boolean, onOpen: () -> Unit, onAgain: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    val count = q.responseCount ?: 0
    val unread = q.unreadCount ?: 0
    Column(
        modifier.fillMaxWidth().clip(shape).background(Color.White).border(1.dp, Color(0xFFEFE7E1), shape)
            .clickable(onClick = onOpen).padding(16.dp).testTag("myreq.card.${q.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                MyReqCardText.category(q), style = reqStyle(11f, 700, Color(0xFF5B4A40), 1f),
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFF4EFEA)).padding(horizontal = 8.dp, vertical = 4.dp),
            )
            Spacer(Modifier.weight(1f))
            // 새 견적 — 자리는 늘 두고 투명도만.
            Text(
                "새 견적 $unread", style = reqStyle(11f, 700, Color.White, 1f),
                modifier = Modifier.alpha(if (unread > 0 && !done) 1f else 0f).clip(RoundedCornerShape(8.dp))
                    .background(AppColors.Primary).padding(horizontal = 7.dp, vertical = 3.dp),
            )
            Spacer(Modifier.width(8.dp))
            val meta = if (done) "마감됨 ${MyReqCardText.md(q.expiresAt ?: q.lastResponseAt) ?: ""}".trim()
            else listOfNotNull(
                MyReqCardText.md(q.createdAt)?.let { "$it 올림" },
                MyReqCardText.daysLeft(q.expiresAt)?.let { if (it == 0L) "오늘 마감" else "마감 D-$it" },
            ).joinToString(" · ")
            Text(meta, style = reqStyle(11.5f, 600, Color(0xFF9C8E84), 1f), maxLines = 1)
        }
        Column(Modifier.alpha(if (done) .6f else 1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(MyReqCardText.title(q), style = reqStyle(16f, 700, Color(0xFF161210), 1.3f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(q.targetSummary ?: " ", style = reqStyle(12.5f, 500, Color(0xFF8E8076)), maxLines = 1, modifier = Modifier.alpha(if (q.targetSummary == null) 0f else 1f))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFAF7F4)).padding(vertical = 10.dp)) {
                Cell("지역", MyReqCardText.region(q))
                Cell("요일 · 시간", MyReqCardText.dayTime(q))
                Cell("형태", MyReqCardText.format(q))
            }
        }
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            if (count > 0 && !done) {
                QuoteAvatarStack(q.avatarImages, "강사", 26.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                if (count > 0) "받은 견적 ${count}건" else if (done) "받은 견적 없음" else "견적 기다리는 중",
                style = reqStyle(13f, 700, if (count > 0) Color(0xFF3A2A22) else Color(0xFF9C8E84), 1f),
                modifier = Modifier.weight(1f), maxLines = 1,
            )
            val primary = !done && count > 0
            Box(
                Modifier.width(104.dp).height(40.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (primary) AppColors.Primary else Color.White)
                    .then(if (primary) Modifier else Modifier.border(1.dp, Color(0xFFE6DDD6), RoundedCornerShape(10.dp)))
                    .clickable(onClick = if (done) onAgain else onOpen)
                    .testTag("myreq.go.${q.id}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    when { done -> "다시 요청"; count > 0 -> "견적 보기"; else -> "요청 보기" },
                    style = reqStyle(13f, 700, if (primary) Color.White else Color(0xFF3A2A22), 1f), maxLines = 1, softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Cell(label: String, value: String) {
    Column(Modifier.weight(1f).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = reqStyle(10.5f, 600, Color(0xFF9C8E84), 1f), maxLines = 1)
        Text(value, style = reqStyle(12.5f, 700, Color(0xFF3A2A22), 1.2f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
