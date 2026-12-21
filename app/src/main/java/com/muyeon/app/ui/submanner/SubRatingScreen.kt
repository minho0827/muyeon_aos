package com.muyeon.app.ui.submanner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.muyeon.app.R
import com.muyeon.app.ui.common.fadeAlpha
import com.muyeon.app.ui.components.MainTopBar
import com.muyeon.app.ui.components.MdButton
import com.muyeon.app.ui.components.MuyeonToastData
import com.muyeon.app.ui.components.MuyeonToastHost
import com.muyeon.app.ui.submanner.components.MoodButtons
import com.muyeon.app.ui.submanner.components.PartnerRating
import com.muyeon.app.ui.submanner.components.PayBox
import com.muyeon.app.ui.submanner.components.RatingInfoBox
import com.muyeon.app.ui.submanner.components.RatingQuestion
import com.muyeon.app.ui.submanner.components.RatingSecLabel
import com.muyeon.app.ui.submanner.components.RatingTagChips
import com.muyeon.app.ui.submanner.components.RatingWho
import com.muyeon.app.ui.submanner.components.SubRatingError
import com.muyeon.app.ui.submanner.components.SubRatingLoading
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.account.SubRatingForm
import org.koin.androidx.compose.koinViewModel

/**
 * ★ 2026-12-21 대타 평가(웹 /sub-rating/:applicationId) — 좋았어요 · 보통이에요 · 아쉬워요 + 좋았던 점(공개) + 아쉬운 점(비공개)
 *   + 대타 강사는 "약속한 페이를 받으셨나요?". 상대 평가는 둘 다 남기거나 수업 끝 7일 뒤 공개.
 *   저장되면 [onRated] — 앞 화면(MY 대타 매너 온도)에 결과 키를 남긴다.
 */
@Composable
fun SubRatingScreen(
    onBack: () -> Unit,
    onRated: () -> Unit = {},
    viewModel: SubRatingViewModel = koinViewModel(),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var toast by remember { mutableStateOf<MuyeonToastData?>(null) }
    BackHandler(onBack = onBack)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            when (e) {
                is SubRatingEvent.Toast -> toast = MuyeonToastData(System.nanoTime(), e.text?.takeIf { it.isNotBlank() } ?: context.getString(e.res))
                SubRatingEvent.Saved -> onRated()
            }
        }
    }
    Box(Modifier.fillMaxSize().background(AppColors.Surface).navigationBarsPadding().testTag("rating.screen")) {
        Column(Modifier.fillMaxSize()) {
            MainTopBar(title = stringResource(R.string.subrating_title), primary = false, onBack = onBack)
            when (val ui = s.ui) {
                SubRatingUiState.Loading -> SubRatingLoading()
                is SubRatingUiState.Content -> SubRatingContent(ui.form, s.draft, s.busy, viewModel)
                is SubRatingUiState.Error -> SubRatingError(ui.message, viewModel::load)
            }
        }
        MuyeonToastHost(toast, Modifier.align(Alignment.BottomCenter), bottomPadding = 88.dp)
    }
}

@Composable
private fun SubRatingContent(f: SubRatingForm, d: SubRatingDraft, busy: Boolean, vm: SubRatingViewModel) {
    val editable = f.canRate && !busy
    val good = d.mood == SubRatingForm.MOOD_GOOD
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().testTag("rating.scroll").verticalScroll(rememberScrollState())) {
            RatingWho(f)
            if (f.notYet) RatingInfoBox(stringResource(R.string.subrating_info_not_yet), "rating.info.notYet")
            if (f.closed && f.mine == null) RatingInfoBox(stringResource(R.string.subrating_info_closed), "rating.info.closed")
            if (f.locked) RatingInfoBox(
                stringResource(if (f.isTeacher) R.string.subrating_info_locked_teacher else R.string.subrating_info_locked), "rating.info.locked",
            )
            RatingQuestion()
            MoodButtons(f.moods, d.mood, editable, vm::pickMood)
            RatingSecLabel(stringResource(R.string.subrating_good_label))
            RatingTagChips(f.goodTags, d.good, editable, "rating.good", vm::toggleGood)
            RatingSecLabel(
                stringResource(R.string.subrating_bad_label),
                stringResource(if (good) R.string.subrating_bad_desc_good else R.string.subrating_bad_desc),
            )
            RatingTagChips(f.badTags, if (good) emptyList() else d.bad, editable && !good, "rating.bad", vm::toggleBad)
            if (f.isTeacher) PayBox(f.agreedPay, d.paid, (f.canRate || f.canEditPaid) && !busy, vm::pickPaid)
            PartnerRating(PartnerRatingView.of(f))
            Spacer(Modifier.height(Dimensions.spacing3XL))
        }
        // 아래 버튼 — 고칠 수 없으면 자리는 지키고 보이지 않게(눌리지 않는다). 보내는 동안은 막힌다.
        MdButton(
            text = stringResource(if (f.mine != null) R.string.subrating_edit else R.string.subrating_submit),
            onClick = vm::submit,
            enabled = f.canRate && d.mood != null && !busy,
            tag = "rating.submit",
            modifier = Modifier.padding(horizontal = Dimensions.gutter, vertical = Dimensions.spacingM).fadeAlpha(if (f.canRate) 1f else 0f),
        )
    }
}
