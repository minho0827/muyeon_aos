package com.muyeon.app.navigation

/**
 * 앱 셸(MainActivity) 안 화면 경로의 단일 출처 — 문자열 경로 하드코딩 금지(PaceERA Screen.kt 와 같은 규칙).
 *   탭 루트는 [MainTab.route] 가 이 값을 쓴다. 상세 화면은 [build] 로 인자를 채운다.
 *   새 화면 = 여기 한 줄 + AppNavHost composable 한 줄 — docs/ARCHITECTURE.md 9단계 체크리스트 8번.
 */
sealed class Screen(val route: String) {
    /** 탭 셸(탭바 + 탭 화면). */
    data object Main : Screen("main")

    // === 탭 루트(MainScreen 안쪽 NavHost) ===
    data object TabHome : Screen("tab/home")
    data object TabLessons : Screen("tab/lessons")
    data object TabPerformance : Screen("tab/performance")
    data object TabMy : Screen("tab/my")
    data object TabCasting : Screen("tab/casting")
    data object TabJobs : Screen("tab/jobs")
    data object TabSubs : Screen("tab/subs")
    data object TabSpaces : Screen("tab/spaces")
    data object TabTransfers : Screen("tab/transfers")
    /** ★ 12-17 채용 2계층 [공간] — 공간 대관 목록. */
    data object TabJobSpaces : Screen("tab/jobSpaces")
    /** ★ 2026-12-05 스타일 탭(공간 칸 자리). */
    data object TabStyle : Screen("tab/style")
    // 캐스팅·무대 상세·목록 경로는 ui/castingstage/StageRoutes.SHELL("stage/…") 한 곳.

    // === 탭 위 상세(바깥 NavHost — 탭바가 없다) ===
    /** 커뮤니티 목록 — MY 안 섹션·웹 /community 링크에서 연다(탭이 아니다, 2026-11-08). */
    data object CommunityList : Screen("community")

    /** 공고 상세(보는 사람) — 채용·대타. 웹 /jobs/:id · /subs/:id 링크도 여기로. */
    data object JobDetail : Screen("jobs/{id}") {
        const val ARG_ID = "id"
        fun build(id: Long) = "jobs/$id"
    }
    data object SubDetail : Screen("subs/{id}") {
        const val ARG_ID = "id"
        fun build(id: Long) = "subs/$id"
    }

    /** 대타공고 설문 등록(채용 › 대타공고 ＋ · 웹 /subs/create). */
    data object SubWizard : Screen("subs/create?prefill={prefill}") {
        const val ARG_PREFILL = "prefill"
        fun build(prefill: String? = null) = if (prefill.isNullOrBlank()) "subs/create" else "subs/create?prefill=$prefill"
    }
    data object CommunityPost : Screen("community/post/{id}") {
        const val ARG_ID = "id"
        fun build(id: Long) = "community/post/$id"
    }

    /** ★ 2026-11-09 공연·캐스팅 검색 — [domain] 처음 고를 탭(ui/search/SearchDomainKeys). */
    data object Search : Screen("search?domain={domain}") {
        const val ARG_DOMAIN = "domain"
        fun build(domain: String) = "search?domain=$domain"
    }
    data object PerformanceDetail : Screen("performance/{id}") {
        const val ARG_ID = "id"
        fun build(id: Long) = "performance/$id"
    }

    // === ★ 2026-11-08 웹에만 있던 메뉴 화면을 앱으로(탭 위 화면 — 뒤로 가면 있던 자리로) ===
    /** 공지사항 목록·상세(웹 /notice · /noticeDetail). */
    data object Notices : Screen("notices")
    data object NoticeDetail : Screen("notices/{id}") {
        const val ARG_ID = "id"
        fun build(id: Long) = "notices/$id"
    }
    /** FAQ(웹 /faq). */
    data object Faq : Screen("faq")

    /** 1:1 문의내역·상세·쓰기(웹 /support/inquiries · /support/inquiries/:id · /support/inquiry · /support/feedback). */
    data object SupportInquiries : Screen("support/inquiries")
    data object SupportInquiryDetail : Screen("support/inquiries/{id}") {
        const val ARG_ID = "id"
        fun build(id: Long) = "support/inquiries/$id"
    }
    data object SupportCompose : Screen("support/compose/{type}") {
        const val ARG_TYPE = "type"
        const val INQUIRY = "inquiry"
        const val FEEDBACK = "feedback"
        fun build(type: String) = "support/compose/$type"
    }

    /** 찜/관심(웹 /likes). */
    data object Likes : Screen("likes")

    /** 내가 예약한 내역(웹 /myReservations). */
    data object MyReservations : Screen("myReservations")

    /** 내가 지원한 공고(웹 /myApplications). */
    data object MyApplications : Screen("myApplications")
    /** 받은 지원(웹 /receivedApplications?kind=&postingId=) — 인자가 비면 전체. */
    data object ReceivedApplications : Screen("receivedApplications?kind={kind}&postingId={postingId}") {
        const val ARG_KIND = "kind"
        const val ARG_POSTING = "postingId"
        fun build(kind: String?, postingId: Long?) =
            if (kind.isNullOrBlank() && postingId == null) "receivedApplications"
            else "receivedApplications?kind=${kind.orEmpty()}&postingId=${postingId?.toString().orEmpty()}"
    }

    /** 설정(웹 /setting) · 차단한 사용자(웹 /blockedUsers). */
    data object Settings : Screen("settings")
    data object BlockedUsers : Screen("blockedUsers")

    /** 무용수 프로필 열람 목록·상세(웹 /dancers · /dancers/:id). */
    data object Dancers : Screen("dancers")
    data object DancerDetail : Screen("dancers/{id}") {
        const val ARG_ID = "id"
        fun build(id: Long) = "dancers/$id"
    }

    /** 개인정보 수정(웹 /profileEdit). */
    data object ProfileEdit : Screen("profileEdit")

    /** ★ 2026-12-08 포인트(개인정보 수정의 '포인트' 줄에서). */
    data object Points : Screen("points")

    /** ★ 2026-12-08 혜택(MY '혜택' 칸 · 스타일 탭 포인트 칩 · 포인트 화면 '포인트 더 모으기'). 웹 /benefits. */
    data object Benefits : Screen("benefits")
    /** ★ 2026-12-17 포인트 계속 모으기 A안 — 무용 질문(혜택 화면 안 · 웹 /benefits/qna) · 내 레슨 홍보(웹 /benefits/promo). */
    data object DanceQna : Screen("benefits/qna")
    data object LessonPromo : Screen("benefits/promo")
    /** ★ 2026-12-25 비트 스토어(혜택 화면의 비트 키우기에서). */
    data object BeetStore : Screen("benefits/beet-store")
    /** ★ 2026-12-26 간식 친구 초대(비트 스토어의 하트 케이크에서). */
    data object SnackInvite : Screen("benefits/snack-invite")

    /** ★ 2026-12-14 강사 MY › 예약금 정산 · 정산 계좌(앱 화면 — 웹 경로 /my/depositSettlements · /my/payoutAccount). */
    data object DepositSettlements : Screen("my/depositSettlements")
    data object PayoutAccount : Screen("my/payoutAccount")

    /** 경력·자격 확인(웹 /my/credentials). */
    data object Credentials : Screen("my/credentials")

    /** 비밀번호 변경(웹 /changePassword) · 대타 신뢰도(웹 /subTrust). */
    data object ChangePassword : Screen("changePassword")
    data object SubTrust : Screen("subTrust")
    /** ★ 2026-12-21 대타 매너 온도(웹 /subManner) · 대타 평가(웹 /sub-rating/:applicationId). */
    data object SubManner : Screen("subManner")
    data object SubRating : Screen("subRating/{id}") {
        const val ARG_ID = "id"
        fun build(applicationId: Long) = "subRating/$applicationId"
    }
    /** 레슨 전공 설정(웹 /lessonGenres). */
    data object LessonGenres : Screen("lessonGenres")
    /** 회원탈퇴(웹 /withdraw). */
    data object Withdraw : Screen("withdraw")

    /** 상담 채팅 목록·방(웹 /support/chat · /support/chat?room=N). */
    data object SupportChatList : Screen("support/chat")
    data object SupportChatRoom : Screen("support/chat/{room}") {
        const val ARG_ROOM = "room"
        fun build(id: Long) = "support/chat/$id"
    }

    /** 홈 '전체보기' 레슨 목록(웹 /lessonList?title=&type=). ★ 2026-11-09 genre = 처음 고른 장르 칩(홈 장르 탭에서). */
    data object LessonList : Screen("lessonList?title={title}&type={type}&genre={genre}") {
        const val ARG_TITLE = "title"
        const val ARG_TYPE = "type"
        const val ARG_GENRE = "genre"
        fun build(title: String?, type: String?, genre: String? = null) =
            "lessonList?title=${android.net.Uri.encode(title.orEmpty())}&type=${android.net.Uri.encode(type.orEmpty())}&genre=${android.net.Uri.encode(genre.orEmpty())}"
    }
    /** ★ 2026-11-08 홈 [레슨] '레슨을 찾는 회원들' 전체보기(앱 주소 /quoteFeed — 웹에는 없다). ★ 2026-11-09 category = 처음 고른 장르 칩. */
    data object QuoteFeed : Screen("quoteFeed?category={category}&open={open}&from={from}") {
        const val ARG_CATEGORY = "category"
        /** ★ 12-18 홈 카드에서 왔을 때 바로 상세 시트를 열 요청 번호(강사 · 학원 새 목록). */
        const val ARG_OPEN = "open"
        /** ★ 12-19 어디서 왔나 — [FROM_LINK] 면 푸시 · 알림톡 링크(목록에 없으면 찾아보고, 없으면 짧은 알림). */
        const val ARG_FROM = "from"
        const val FROM_LINK = "link"
        fun build(category: String?, open: String? = null) =
            "quoteFeed?category=${android.net.Uri.encode(category.orEmpty())}&open=${android.net.Uri.encode(open.orEmpty())}"
        /** ★ 12-19 푸시 · 알림톡 요청 링크(/availableQuotes/:id) → 강사 · 학원 새 목록 + 그 요청 상세 시트. 번호만 넣어 인코딩이 필요 없다. */
        fun link(id: Long) = "quoteFeed?category=&open=$id&from=$FROM_LINK"
    }

    // ★ 2026-11-08 (b4) 약관·서비스 소개·관심 지역·관심 조건 알림
    /** 약관·정책 전문(웹 /policy?doc=&version=). */
    data object Policy : Screen("policy?doc={doc}&version={version}") {
        const val ARG_DOC = "doc"
        const val ARG_VERSION = "version"
        const val DEFAULT_DOC = "terms"
        fun build(doc: String?, version: String?) =
            "policy?doc=${android.net.Uri.encode(doc?.takeIf { it.isNotBlank() } ?: DEFAULT_DOC)}&version=${android.net.Uri.encode(version.orEmpty())}"
    }
    /** 서비스 소개(웹 /about). */
    data object About : Screen("about")
    /** 관심 지역 · 지역 추가(웹 /myRegions · /addRegion). */
    data object MyRegions : Screen("myRegions")
    data object AddRegion : Screen("addRegion")
    /** 관심 조건 알림(웹 /alerts). */
    data object Alerts : Screen("alerts")
    // ★ 2026-11-08 묶음 2 — 학원 정보 관리(웹 /academyProfile?aiDraft=) · 캐스팅·공연 자료 업로드(웹 /my/castingMaterials · /my/performanceMaterials).
    data object AcademyEdit : Screen("academyProfile?aiDraft={aiDraft}") {
        const val ARG_AI_DRAFT = "aiDraft"
        fun build(aiDraft: String?) = if (aiDraft.isNullOrBlank()) "academyProfile" else "academyProfile?aiDraft=${android.net.Uri.encode(aiDraft)}"
    }
    data object CastingMaterials : Screen("castingMaterials/{kind}") {
        const val ARG_KIND = "kind"
        fun build(kind: String) = "castingMaterials/$kind"
    }
    // ★ 2026-11-08 묶음 3 — 대타공고 수정 · 커뮤니티 글쓰기/수정(웹 /subs/:id/edit · /community/write · /community/post/:id/edit).
    data object SubEdit : Screen("subs/{id}/edit") {
        const val ARG_ID = "id"
        fun build(id: Long) = "subs/$id/edit"
    }
    data object CommunityWrite : Screen("community/write?edit={edit}") {
        const val ARG_EDIT = "edit"
        fun build(editId: Long? = null) = if (editId == null) "community/write" else "community/write?edit=$editId"
    }

    // ★ 2026-12-05 스타일 — 상세(웹 /style/post/:id)·글쓰기/고치기·통계·내 스타일·앱 안 브라우저.
    /** ★ 12-05 commentId — 알림·링크(?commentId=)로 온 댓글. 열자마자 댓글 시트를 열고 그 댓글로 내려가 칠한다(iOS styleDetail(id, commentId:)). */
    data object StylePost : Screen("style/post/{id}?commentId={commentId}") {
        const val ARG_ID = "id"
        const val ARG_COMMENT = "commentId"
        fun build(id: Long, commentId: Long? = null) = if (commentId == null) "style/post/$id" else "style/post/$id?commentId=$commentId"
    }
    data object StyleWrite : Screen("style/write?edit={edit}&resume={resume}&section={section}") {
        const val ARG_EDIT = "edit"
        /** ★ 12-06 쓰던 글 이어 쓰기(기기에 둔 글). */
        const val ARG_RESUME = "resume"
        /** ★ 12-23 보던 칩의 값(대문자 코드) — 새 글 카테고리를 미리 고른다. */
        const val ARG_SECTION = "section"
        fun build(editId: Long? = null, resume: Boolean = false, section: String? = null) = when {
            editId != null -> "style/write?edit=$editId"
            resume -> "style/write?resume=true"
            section != null -> "style/write?section=$section"
            else -> "style/write"
        }
    }
    /** 통계 — id 가 비면 내 스타일 전체. */
    data object StyleInsights : Screen("style/insights?id={id}") {
        const val ARG_ID = "id"
        fun build(id: Long?) = if (id == null) "style/insights" else "style/insights?id=$id"
    }
    data object MyStyle : Screen("style/me")
    /** ★ 12-05 상대 스타일 페이지(웹 /style/u/:id) — 내 것도 같은 화면(isMe). 열 때는 [openStyleUser](같은 사람이 쌓여 있으면 그 자리로). */
    data object StyleUser : Screen("style/u/{id}") {
        const val ARG_ID = "id"
        private val PATTERN = Regex("^style/u/(\\d+)$")
        fun build(id: Long) = "style/u/$id"
        /** 채워진 경로(style/u/7) → 7. 아니면 null. */
        fun parse(route: String): Long? = PATTERN.find(route)?.groupValues?.get(1)?.toLongOrNull()
    }
    /** 앱 안 브라우저(바깥 쇼핑몰) — 브리지 없는 깨끗한 웹 화면. */
    data object InAppBrowser : Screen("browser?url={url}&postId={postId}&tagId={tagId}&brand={brand}&notice={notice}") {
        const val ARG_URL = "url"
        /** ★ 12-05 선택 — 스타일 글·태그 상품에서 열 때만 채운다(아래 글쓴이 줄 · 메시지 보내기). */
        const val ARG_POST_ID = "postId"
        const val ARG_TAG_ID = "tagId"
        /** ★ 12-11 브랜드 자사몰에서 열 때의 브랜드 이름(안내 토스트). */
        const val ARG_BRAND = "brand"
        /** ★ 2026-12-22 열자마자 한 번 띄울 알림(할인 코드 자동 복사 안내). */
        const val ARG_NOTICE = "notice"
        fun build(url: String, postId: Long? = null, tagId: Long? = null, brand: String? = null, notice: String? = null) = buildString {
            append("browser?url=").append(android.net.Uri.encode(url))
            postId?.takeIf { it > 0 }?.let { append("&postId=").append(it) }
            tagId?.takeIf { it > 0 }?.let { append("&tagId=").append(it) }
            brand?.takeIf { it.isNotBlank() }?.let { append("&brand=").append(android.net.Uri.encode(it)) }
            notice?.takeIf { it.isNotBlank() }?.let { append("&notice=").append(android.net.Uri.encode(it)) }
        }
    }

    // === ★ 2026-12-06 쇼핑 카테고리 · 브랜드(스타일 탭 위 바 [카테고리] 아이콘) — AppNavGraphShop ===
    /** 카테고리 | 브랜드. [tab] = brand(브랜드 탭) · saved(브랜드 탭 관심 브랜드 칩). */
    data object ShopBrowse : Screen("shop?tab={tab}") {
        const val ARG_TAB = "tab"
        const val TAB_BRAND = "brand"
        const val TAB_SAVED = "saved"
        fun build(tab: String? = null) = if (tab.isNullOrBlank()) "shop" else "shop?tab=$tab"
    }
    /** 상품 목록 — 1단 id 꼭, 2단·제목은 선택(제목은 받기 전에 먼저 그린다). */
    data object ShopProducts : Screen("shop/category/{category}?sub={sub}&title={title}") {
        fun build(category: Long, sub: Long? = null, title: String? = null) = buildString {
            append("shop/category/").append(category)
            val q = listOfNotNull(sub?.takeIf { it > 0 }?.let { "sub=$it" }, title?.takeIf { it.isNotBlank() }?.let { "title=" + android.net.Uri.encode(it) })
            if (q.isNotEmpty()) append('?').append(q.joinToString("&"))
        }
    }
    // ★ 12-06 from = 어디서 눌렀는지(서버 이용 기록용, 선택). 딥링크는 from 없이 연다.
    data object ShopBrand : Screen("shop/brand/{id}?from={from}") {
        fun build(id: Long, from: String? = null) = if (from.isNullOrBlank()) "shop/brand/$id" else "shop/brand/$id?from=$from"
    }
    data object ShopProduct : Screen("shop/product/{id}?from={from}") {
        fun build(id: Long, from: String? = null) = if (from.isNullOrBlank()) "shop/product/$id" else "shop/product/$id?from=$from"
    }
    /** ★ 12-06 내 브랜드 상품 관리 — [brand] 를 주면 그 브랜드부터(브랜드 상세 [상품 관리]). */
    data object ShopManageList : Screen("shop/manage?brand={brand}") {
        fun build(brand: Long? = null) = if (brand == null) "shop/manage" else "shop/manage?brand=$brand"
    }
    /** 등록(product 없음)·수정. */
    data object ShopManageEdit : Screen("shop/manage/edit?brand={brand}&product={product}") {
        fun build(brand: Long?, product: Long?) = "shop/manage/edit?" + listOfNotNull(brand?.let { "brand=$it" }, product?.let { "product=$it" }).joinToString("&")
    }
    /** ★ 12-07 내 브랜드 정보 고치기. */
    data object ShopBrandProfile : Screen("shop/manage/brand/{brand}/profile") {
        fun build(brand: Long) = "shop/manage/brand/$brand/profile"
    }
}
