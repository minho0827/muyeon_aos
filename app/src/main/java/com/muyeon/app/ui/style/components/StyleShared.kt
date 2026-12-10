package com.muyeon.app.ui.style.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muyeon.app.BuildConfig
import com.muyeon.app.R
import com.muyeon.app.ui.style.domainOf
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography
import com.muyeon.domain.model.style.StyleTag
import com.muyeon.domain.model.style.formatStylePrice
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.testTag

/**
 * ★ 12-05 스타일 공유 주소 — 글 https://muyeon.co.kr/style/post/{id}, 페이지 https://muyeon.co.kr/style/u/{userId}.
 *   이 주소로 들어오면 앱 링크(AndroidManifest pathPrefix /style/) → NativeRoutesStyle 이 상세·상대 스타일 페이지로 보낸다.
 */
object StyleShare {
    private val base: String get() = BuildConfig.API_BASE_URL.trimEnd('/')
    fun postUrl(id: Long) = "$base/style/post/$id"
    fun userUrl(userId: Long) = "$base/style/u/$userId"

    /** 시스템 공유 — 본문은 주소만(미리보기는 서버 og 태그), [title] 은 제목 칸(받는 앱이 쓰면 보인다). */
    fun send(context: Context, url: String, title: String? = null) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
        if (!title.isNullOrBlank()) send.putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TITLE, title)
        runCatching { context.startActivity(Intent.createChooser(send, title)) }
    }
}

/** 위 바 왼쪽 44 흰 동그라미 ← — 스타일 상세·상대 스타일 페이지가 같이 쓴다. */
@Composable
fun StyleCircleBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(44.dp).shadow(2.dp, CircleShape).clip(CircleShape).background(AppColors.Surface).clickable(onClick = onBack),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), tint = AppColors.TextHead, modifier = Modifier.size(24.dp))
    }
}

/**
 * 상품 한 줄(72 높이) — 참고 화면(크림): 테두리 없이 왼쪽 72 네모(상품 사진 → 로고 → 태그 아이콘),
 *   이름 1줄(넘치면 …) / 가격 굵게 / 브랜드·쇼핑몰(회색) 세 줄 자리 고정. 누르면 앱 안 브라우저.
 *   [trailing] 은 줄 오른쪽 작은 칸(상대 스타일 페이지의 표지 사진 40).
 */
@Composable
fun StyleProductRow(
    tag: StyleTag,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(modifier.height(72.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        val thumb = tag.thumb
        if (thumb != null) StyleBrandLogo(thumb, 72.dp)
        else Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(AppColors.SurfaceMuted),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.LocalOffer, null, tint = AppColors.TextHint, modifier = Modifier.size(24.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            // 세 줄 자리는 늘 같다 — 가격 등이 없어도 빈 줄로 높이를 지킨다
            Text(
                tag.name ?: tag.brand ?: domainOf(tag.url), style = AppTypography.Body15, color = AppColors.TextBody,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                tag.price?.let { stringResource(R.string.style_price_format, formatStylePrice(it)) }.orEmpty(),
                style = AppTypography.Body15.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp), color = AppColors.TextHead, maxLines = 1,
            )
            val sub = listOfNotNull(tag.brand.takeIf { tag.name != null }, domainOf(tag.shownUrl).ifEmpty { null }).joinToString(" · ")
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (tag.sponsored) {
                    StyleSponsoredLabel()
                    Spacer(Modifier.width(6.dp))
                }
                Text(sub, style = AppTypography.Sub13, color = AppColors.TextHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** ★ 12-05 제휴 링크 표시 — 서버가 sponsored 로 준 상품(수수료를 받는 링크)만. 공정위 추천·보증 심사지침. iOS StyleSponsoredLabel 과 같은 모양. */
@Composable
fun StyleSponsoredLabel(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.style_sponsored),
        style = AppTypography.Caption12.copy(fontWeight = FontWeight.Normal), color = AppColors.TextHint, maxLines = 1,
        modifier = modifier
            .border(0.5.dp, AppColors.TextHint.copy(alpha = 0.5f), RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp)
            .testTag("style.sponsored"),
    )
}
