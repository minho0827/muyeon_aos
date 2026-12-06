package com.muyeon.app.ui.style

import com.muyeon.domain.model.style.StyleAuthor
import com.muyeon.domain.model.style.StyleCard
import com.muyeon.domain.model.style.StyleImage
import com.muyeon.domain.model.style.StylePost
import com.muyeon.domain.model.style.StyleTag

/**
 * ★ 12-06 글쓰기 미리보기 — 작성 중 값(본문·사진·태그)을 상세 글·목록 카드 모양으로 바꾼다(서버 저장 없음).
 *   좋아요·댓글은 0, 작성자는 나. 태그 id 는 -1, -2 … 로 겹치지 않게 다시 매긴다(상품 줄 key 로 쓴다).
 */
object StylePreviewMapper {
    /** 미리보기 글 id — 서버 글과 겹치지 않는 음수. */
    const val PREVIEW_POST_ID = -1L

    fun post(body: String, images: List<StyleImage>, me: StyleAuthor, createdAt: String?): StylePost {
        var next = -1L
        val withIds = images.map { img -> img.copy(tags = img.tags.map { t -> t.copy(id = next--) }) }
        return StylePost(
            id = PREVIEW_POST_ID,
            body = body,
            images = withIds,
            likeCount = 0,
            commentCount = 0,
            likedByMe = false,
            scrappedByMe = false,
            isMine = true,
            status = null,
            author = me,
            createdAt = createdAt,
            stats = null,
        )
    }

    /** 목록 첫 칸 카드 — 표지 = 첫 사진, 태그 수 = 모든 사진의 태그 합. */
    fun card(body: String, images: List<StyleImage>, me: StyleAuthor, createdAt: String?): StyleCard =
        post(body, images, me, createdAt).toCard()

    /** 나 — 스타일 사용자 정보가 없거나 이름이 비면 [fallbackName](사진 없음 = 기본 사진). */
    fun me(user: StyleAuthor?, fallbackName: String): StyleAuthor =
        StyleAuthor(user?.id, user?.name?.takeIf { it.isNotBlank() } ?: fallbackName, user?.image)

    /**
     * 태그 시트 말풍선 미리보기 — 시트 입력값 그대로(브랜드 · 상품 이름 · 가격 · 상품 사진).
     *   상품 사진이 없으면 로고 칸에 보이는 로고, 둘 다 없으면 말풍선이 회색 태그 칸을 그린다.
     */
    fun sheetTag(sheet: StyleTagSheetState, logo: StyleLogoSlot): StyleTag = StyleTag(
        id = null,
        name = sheet.name.trim().ifEmpty { null },
        brand = sheet.brand.trim().ifEmpty { null },
        url = sheet.url.trim(),
        x = sheet.x,
        y = sheet.y,
        brandLogoUrl = logo.shown.takeIf { logo.visible },
        productImage = sheet.productImage,
        price = sheet.price.toIntOrNull(),
    )
}
