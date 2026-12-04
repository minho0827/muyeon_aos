package com.muyeon.app.ui.style.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.R
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.app.ui.theme.Dimensions
import com.muyeon.domain.model.style.StyleBrand
import com.muyeon.domain.model.style.StyleLimits
import kotlinx.coroutines.delay

/** 검색어를 치고 서버에 다시 묻기까지 쉬는 시간. */
private const val SEARCH_DEBOUNCE_MS = 250L
/** 목록 한 줄 높이 — 데이터 유무와 상관없이 고정. */
private val ROW_HEIGHT = 56.dp

/**
 * ★ 2026-12-05 브랜드 고르기 팝업 — 태그 시트(ModalBottomSheet) 위에 뜨는 두 번째 시트.
 *   제목 + 닫기 / 검색 칸(열리면 바로 커서) / 맨 위 고정 "새 브랜드로 넣기" / 목록(LazyColumn, 줄 56 고정) / "직접 입력하기".
 *
 *   검색: 글자를 치면 이미 받은 목록에서 바로 거르고, [SEARCH_DEBOUNCE_MS] 쉰 뒤 서버(q)에 다시 묻는다.
 *   검색어가 바뀌면 앞 요청은 LaunchedEffect 가 취소하고, 결과는 그 검색어일 때만 쓴다(늦게 온 결과는 버림).
 *   실패하면 거른 결과만 보여 준다(오류 문구 없이).
 *
 * @param initial 처음 목록(많이 쓰인 순, 화면이 열릴 때 받은 것)
 * @param pickedName 지금 고른 브랜드 이름(체크 표시), 없으면 null
 * @param search 서버 검색 — 실패면 null
 * @param onPick 기존 브랜드 고르기
 * @param onNew 목록에 없는 이름을 새 브랜드로 넣기
 * @param onCustom "직접 입력하기"(기존 직접 입력 칸 열기)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleBrandPickerSheet(
    initial: List<StyleBrand>,
    pickedName: String?,
    search: suspend (String) -> List<StyleBrand>?,
    onPick: (StyleBrand) -> Unit,
    onNew: (String) -> Unit,
    onCustom: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    // 지금까지 받은 브랜드 전부(처음 목록 + 서버 검색 결과) — 서버 응답 전 바로 거를 때 쓴다.
    val known = remember { mutableStateListOf<StyleBrand>().apply { addAll(initial) } }
    // 마지막으로 받은 서버 검색 결과(검색어, 목록)
    var remote by remember { mutableStateOf<Pair<String, List<StyleBrand>>?>(null) }

    LaunchedEffect(q) {
        if (q.isEmpty()) return@LaunchedEffect
        delay(SEARCH_DEBOUNCE_MS)
        val r = search(q) ?: return@LaunchedEffect
        remote = q to r
        r.forEach { b -> if (known.none { it.brand.equals(b.brand, ignoreCase = true) }) known.add(b) }
    }

    val shown: List<StyleBrand> = when {
        q.isEmpty() -> initial
        remote?.first == q -> remote!!.second
        else -> known.filter { it.brand.contains(q, ignoreCase = true) }
    }
    val exact = if (q.isEmpty()) null else shown.firstOrNull { it.brand.equals(q, ignoreCase = true) }

    /** 키보드 [완료] — 똑같은 이름이 있으면 그것, 없으면 새 브랜드. 빈 글자면 아무것도 안 함. */
    fun submit() {
        if (q.isEmpty()) return
        if (exact != null) onPick(exact) else onNew(q)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = AppColors.Surface,
        // 키보드가 목록을 가리지 않게 — 시트가 키보드 높이만큼 비킨다(태그 시트와 같은 방식).
        contentWindowInsets = { WindowInsets.ime.union(WindowInsets.navigationBars) },
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.9f).testTag("style.brandPicker")) {
            // 1. 제목 + 닫기
            Row(
                Modifier.fillMaxWidth().padding(start = Dimensions.gutter, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.style_brand_popup_title), style = AppTypography.Title18.copy(fontSize = 17.sp),
                    color = AppColors.TextHead, modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onDismiss).testTag("style.brandPicker.close"),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Close, stringResource(R.string.style_brand_close), tint = AppColors.TextHead, modifier = Modifier.size(Dimensions.iconM)) }
            }
            // 2. 검색 칸(높이 고정)
            SearchBox(query, { query = it.take(StyleLimits.BRAND_MAX) }, ::submit)
            // 4. 맨 위 고정 줄 — 검색어가 있고 똑같은 이름이 없을 때만
            if (q.isNotEmpty() && exact == null) {
                Row(
                    Modifier.fillMaxWidth().height(ROW_HEIGHT).clickable { onNew(q) }.padding(horizontal = Dimensions.gutter).testTag("style.brandPicker.new"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.style_brand_new, q), style = AppTypography.Body15Medium, color = AppColors.Primary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                HorizontalDivider(color = AppColors.Divider)
            }
            // 3. 목록(스크롤)
            if (q.isNotEmpty() && shown.isEmpty()) {
                Text(
                    stringResource(R.string.style_brand_empty), style = AppTypography.Body15, color = AppColors.TextHint,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = 24.dp).testTag("style.brandPicker.empty"),
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                    items(shown, key = { it.brand.lowercase() }) { b ->
                        BrandRow(b, q, picked = pickedName?.equals(b.brand, ignoreCase = true) == true) { onPick(b) }
                    }
                    // 5. 검색어가 없을 때 마지막 줄 — 기존 직접 입력 칸으로
                    if (q.isEmpty()) {
                        item(key = "custom") {
                            Row(
                                Modifier.fillMaxWidth().height(ROW_HEIGHT).clickable(onClick = onCustom).padding(horizontal = Dimensions.gutter)
                                    .testTag("style.brandPicker.custom"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) { Text(stringResource(R.string.style_brand_custom_input), style = AppTypography.Body15, color = AppColors.TextSub) }
                        }
                    }
                }
            }
        }
    }
}

/** 돋보기 + 입력 + (글자가 있으면) 지우기 x. 열리면 바로 커서(키보드). */
@Composable
private fun SearchBox(value: String, onValue: (String) -> Unit, onDone: () -> Unit) {
    val focus = remember { FocusRequester() }
    // 시트가 올라오는 중에는 포커스가 안 잡힐 때가 있어 조금 쉬고 잡는다(태그 시트 직접 입력 칸과 같은 방식).
    LaunchedEffect(Unit) { delay(150); runCatching { focus.requestFocus() } }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimensions.gutter, vertical = 8.dp).height(44.dp)
            .clip(RoundedCornerShape(10.dp)).background(AppColors.SurfaceMuted).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, null, tint = AppColors.TextHint, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f).padding(start = 8.dp), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(stringResource(R.string.style_brand_search_hint), style = AppTypography.Body15, color = AppColors.TextHint, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = onValue,
                singleLine = true,
                textStyle = AppTypography.Body15.copy(color = AppColors.TextHead),
                cursorBrush = SolidColor(AppColors.Primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("style.brandPicker.search"),
            )
        }
        // 지우기 자리는 늘 잡아 둔다(글자 유무로 입력 폭이 흔들리지 않게).
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            if (value.isNotEmpty()) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape).clickable { onValue("") }.testTag("style.brandPicker.clear"),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Cancel, stringResource(R.string.style_brand_search_clear), tint = AppColors.TextHint, modifier = Modifier.size(18.dp)) }
            }
        }
    }
}

/** 목록 한 줄 — 로고 32(없으면 회색 + 태그 아이콘) · 이름(검색어 굵게) · "스타일 N" · 고른 것이면 체크. 높이 56 고정. */
@Composable
private fun BrandRow(b: StyleBrand, q: String, picked: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(ROW_HEIGHT).clickable(onClick = onClick).padding(horizontal = Dimensions.gutter).testTag("style.brandPicker.row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val logo = b.logoUrl
        if (logo != null) StyleBrandLogo(logo, 32.dp)
        else Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(AppColors.SurfaceMuted),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.LocalOffer, null, tint = AppColors.TextHint, modifier = Modifier.size(16.dp)) }
        Text(
            highlight(b.brand, q), style = AppTypography.Body15, color = AppColors.TextHead,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        Text(stringResource(R.string.style_brand_count, b.count), style = AppTypography.Caption12, color = AppColors.TextHint, maxLines = 1)
        // 체크 자리는 늘 잡아 둔다(고른 줄만 아이콘).
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            if (picked) Icon(Icons.Filled.Check, stringResource(R.string.style_brand_picked), tint = AppColors.Primary, modifier = Modifier.size(20.dp))
        }
    }
}

/** 이름 속 검색어 부분(대소문자 무시, 여러 번이면 모두)을 굵게. */
private fun highlight(name: String, q: String): AnnotatedString = buildAnnotatedString {
    append(name)
    if (q.isEmpty()) return@buildAnnotatedString
    var from = 0
    while (true) {
        val i = name.indexOf(q, from, ignoreCase = true)
        if (i < 0) break
        addStyle(SpanStyle(fontWeight = FontWeight.Bold), i, i + q.length)
        from = i + q.length
    }
}
