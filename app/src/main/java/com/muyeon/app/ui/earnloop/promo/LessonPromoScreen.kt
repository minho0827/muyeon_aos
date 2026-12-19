package com.muyeon.app.ui.earnloop.promo

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.benefits.components.BenefitProgressBar
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.components.RemoteImage
import com.muyeon.app.ui.earnloop.LessonPromo
import com.muyeon.app.ui.earnloop.PromoLesson
import com.muyeon.app.ui.points.PointsFormat
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.app.ui.points.components.PointsEmpty
import com.muyeon.app.ui.points.components.PointsError
import com.muyeon.app.ui.points.components.PointsLoading
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-17 내 레슨 홍보 — 머리(1명 50P · 하루 100P · 오늘 n/2명 막대 · 레슨 요청 +200P) · 내 공개 레슨마다 홍보 문구 + [문구 복사하고 공유].
 *   공유: 문구 · 해시태그 · 링크를 복사하고 시스템 공유 창을 연다. 레슨이 없으면 [레슨 만들기]([onCreateLesson]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonPromoScreen(onBack: () -> Unit, onCreateLesson: () -> Unit, vm: LessonPromoViewModel = koinViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    var seq by remember { mutableLongStateOf(0L) }
    androidx.activity.compose.BackHandler(onBack = onBack)
    // ★ 2026-12-19 빈 화면 [레슨 만들기]도 레슨 운영 입구 — 일반 · 공연팀이면 같은 유형 전환 팝업(TypeGate)을 거친다.
    val gate = com.muyeon.app.ui.common.rememberTypeGate()
    val create = { gate.require(com.muyeon.domain.model.member.TypeFeature.LESSON_PROVIDE) { onCreateLesson() } }
    Box(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding().testTag("promo.screen")) {
        Column(Modifier.fillMaxSize()) {
            MainTopBar(title = stringResource(R.string.promo_title), primary = false, onBack = onBack)
            PullToRefreshBox(isRefreshing = s.refreshing, onRefresh = vm::refresh, modifier = Modifier.fillMaxSize()) {
                when (val c = s.content) {
                    PointsUiState.Loading -> PointsLoading(header = true, rows = 3)
                    is PointsUiState.Error -> PointsError(stringResource(R.string.promo_error), c.message, vm::load)
                    PointsUiState.Empty -> if (s.off) PointsEmpty(stringResource(R.string.qna_off)) else PromoEmpty(s.header, create)
                    is PointsUiState.Content -> PromoList(c.data) { l ->
                        share(context, l)
                        toast = MuyeonToastData(++seq, context.getString(R.string.promo_copied))
                    }
                }
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter))
    }
    com.muyeon.app.ui.common.TypeGateHost(gate)
}

private fun share(context: Context, l: PromoLesson) {
    val text = l.shareText()
    runCatching { (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("promo", text)) }
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(send, context.getString(R.string.promo_share_chooser)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
private fun PromoHeader(p: LessonPromo) {
    Column(
        Modifier.fillMaxWidth().padding(Dimensions.gutter).background(MuyeonTone.OR50, RoundedCornerShape(Dimensions.cardRadius)).padding(Dimensions.spacingL).testTag("promo.header"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS),
    ) {
        Text(stringResource(R.string.promo_head, PointsFormat.number(p.visitAmount), PointsFormat.number(p.dailyCap)), style = AppTypography.Section16, color = MuyeonTone.OR900)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingS)) {
            BenefitProgressBar(if (p.maxPeople <= 0) 0f else p.todayPeople.toFloat() / p.maxPeople, Modifier.weight(1f))
            Text(stringResource(R.string.promo_today, p.todayPeople.coerceAtMost(p.maxPeople), p.maxPeople), style = AppTypography.Sub13SemiBold, color = MuyeonTone.OR800, modifier = Modifier.testTag("promo.today"))
        }
        Text(stringResource(R.string.promo_request, PointsFormat.number(p.requestAmount)), style = AppTypography.Sub13, color = MuyeonTone.OR800)
    }
}

@Composable
private fun PromoEmpty(header: LessonPromo?, onCreateLesson: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize().testTag("promo.empty")) {
        header?.let { item { PromoHeader(it) } }
        item { EmptyView(title = stringResource(R.string.promo_empty), buttonText = stringResource(R.string.promo_create), onButton = onCreateLesson) }
    }
}

@Composable
private fun PromoList(p: LessonPromo, onShare: (PromoLesson) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().testTag("promo.list")) {
        item(key = "head") { PromoHeader(p) }
        items(p.lessons, key = { it.lessonId }) { l -> PromoCard(l) { onShare(l) } }
        item(key = "end") { Spacer(Modifier.height(Dimensions.spacing3XL)) }
    }
}

@Composable
private fun PromoCard(l: PromoLesson, onShare: () -> Unit) {
    val shape = RoundedCornerShape(Dimensions.cardRadius)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingS)
            .border(1.dp, AppColors.Divider, shape).padding(Dimensions.spacingL).testTag("promo.card.${l.lessonId}"),
        verticalArrangement = Arrangement.spacedBy(Dimensions.spacingS),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimensions.spacingM)) {
            RemoteImage(l.image, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)), fallbackRes = R.drawable.bit_face, thumbnail = true)
            Text(l.title, style = AppTypography.CardTitle16, color = AppColors.TextHead, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        Text(l.promoText, style = AppTypography.Body15, color = AppColors.TextBody, modifier = Modifier.testTag("promo.text.${l.lessonId}"))
        if (l.hashtags.isNotEmpty()) Text(l.hashtags.joinToString(" ") { if (it.startsWith("#")) it else "#$it" }, style = AppTypography.Sub13, color = MuyeonTone.OR700)
        MdButton(stringResource(R.string.promo_share), onShare, tag = "promo.share.${l.lessonId}")
    }
}
