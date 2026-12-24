package com.muyeon.app.ui.quote

import org.json.JSONArray
import org.json.JSONObject

/**
 * 받은견적(내 견적요청 목록 + 상세) 응답 모델 — iOS `QuoteReceivedModels.swift` 1:1.
 *  muyeon-backend /quotes 계약 매칭. **필드명은 서버 응답 키 그대로**(변경 금지).
 *   - GET /quotes/me      → [MyQuoteSummary]
 *   - GET /quotes/:id     → QuoteDetailResponse { quote, responses }
 *   - GET /quotes/sent    → [SentQuoteItem]
 *   - GET /quotes/available → AvailableQuotesResponse
 *
 *  Gson/Retrofit 대신 org.json 수동 파싱 — 기존 ui/quote(ExitRecommend, QuoteWizardActivity)와
 *  동일 패턴이고, 서버가 필드를 누락해도 optXXX 가 조용히 기본값을 주어 크래시가 없다.
 */

internal fun JSONObject.stringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).ifEmpty { null }

internal fun JSONObject.intOrNull(key: String): Int? = if (has(key) && !isNull(key)) optInt(key) else null

internal fun JSONObject.doubleOrNull(key: String): Double? = if (has(key) && !isNull(key)) optDouble(key) else null

internal fun JSONObject.boolOrNull(key: String): Boolean? = if (has(key) && !isNull(key)) optBoolean(key) else null

internal fun JSONObject.stringList(key: String): List<String>? {
    val arr = optJSONArray(key) ?: return null
    return (0 until arr.length()).mapNotNull { arr.optString(it).ifEmpty { null } }
}

internal fun JSONObject.intList(key: String): List<Int>? {
    val arr = optJSONArray(key) ?: return null
    return (0 until arr.length()).map { arr.optInt(it) }
}

internal inline fun <T> JSONArray.map(transform: (JSONObject) -> T): List<T> =
    (0 until length()).mapNotNull { optJSONObject(it) }.map(transform)

/** 견적 응답 강사 프로필 요약 — topResponder / responder 공통. */
data class QuotePro(
    val id: Int?,
    val name: String?,
    val nickname: String?,
    val image: String?,
    val career: String?,
    val region: String?,
    val genres: List<String>?,
    val service: String?,     // 카테고리 한글(예: 발레)
    val intro: String?,
    val rating: Double?,
    val reviewCount: Int?,
) {
    val displayName: String get() = name?.ifEmpty { null } ?: nickname ?: "강사"

    companion object {
        fun from(o: JSONObject?): QuotePro? = o?.let {
            QuotePro(
                id = it.intOrNull("id"), name = it.stringOrNull("name"), nickname = it.stringOrNull("nickname"),
                image = it.stringOrNull("image"), career = it.stringOrNull("career"), region = it.stringOrNull("region"),
                genres = it.stringList("genres"), service = it.stringOrNull("service"), intro = it.stringOrNull("intro"),
                rating = it.doubleOrNull("rating"), reviewCount = it.intOrNull("reviewCount"),
            )
        }
    }
}

/** GET /quotes/me — 내 견적요청 목록 1건. */
data class MyQuoteSummary(
    val id: Int,
    val categoryId: String?,
    val region: String?,
    val status: String?,          // OPEN | MATCHED | CLOSED | CANCELED
    val createdAt: String?,
    val responseCount: Int?,
    val lastResponseAt: String?,
    val expired: Boolean?,
    val acceptedResponseId: Int?,
    val topResponder: QuotePro?,
    val targetTeacherId: Int?,        // 지정(1:1) 요청 대상 강사 id. null 이면 브로드캐스트.
    val targetTeacher: QuotePro?,
    val responderImages: List<String>?,   // 겹침 아바타용(최대 4, 중복 제거)
    // ★ 2026-12-19 카드 칸(강사용 카드와 같은 모양) — 예전 서버면 null.
    val unreadCount: Int? = null,
    val cardTitle: String? = null,
    val targetSummary: String? = null,
    val categoryLabel: String? = null,
    val regionLabel: String? = null,
    val dayLabels: List<String>? = null,
    val timeLabels: List<String>? = null,
    val formatLabels: List<String>? = null,
    val expiresAt: String? = null,
    val open: Boolean? = null,
) {
    /** 지정(1:1) 견적요청 여부. */
    val isDirect: Boolean get() = targetTeacherId != null

    /** 행 아바타에 쓸 이미지 목록 — 응답자 이미지 우선, 없으면 대표강사 1개. */
    val avatarImages: List<String?>
        get() = responderImages?.takeIf { it.isNotEmpty() } ?: listOf(topResponder?.image)

    companion object {
        fun from(o: JSONObject) = MyQuoteSummary(
            id = o.optInt("id"),
            categoryId = o.stringOrNull("categoryId"),
            region = o.stringOrNull("region"),
            status = o.stringOrNull("status"),
            createdAt = o.stringOrNull("createdAt"),
            responseCount = o.intOrNull("responseCount"),
            lastResponseAt = o.stringOrNull("lastResponseAt"),
            expired = o.boolOrNull("expired"),
            acceptedResponseId = o.intOrNull("acceptedResponseId"),
            topResponder = QuotePro.from(o.optJSONObject("topResponder")),
            targetTeacherId = o.intOrNull("targetTeacherId"),
            targetTeacher = QuotePro.from(o.optJSONObject("targetTeacher")),
            responderImages = o.stringList("responderImages"),
            unreadCount = o.intOrNull("unreadCount"),
            cardTitle = o.stringOrNull("cardTitle"),
            targetSummary = o.stringOrNull("targetSummary"),
            categoryLabel = o.stringOrNull("categoryLabel"),
            regionLabel = o.stringOrNull("regionLabel"),
            dayLabels = o.stringList("dayLabels"),
            timeLabels = o.stringList("timeLabels"),
            formatLabels = o.stringList("formatLabels"),
            expiresAt = o.stringOrNull("expiresAt"),
            open = o.boolOrNull("open"),
        )
    }
}

/** 문진 답변 1건(서버 저장본). 선택형 답(optionIds)까지 담아 작성 내용을 되짚을 수 있게 한다. */
data class QuoteAnswerRaw(
    val questionId: String?,
    val optionIds: List<String>?,
    val text: String?,
    val region: String?,
    val date: String?,
    val images: List<String>?,
) {
    companion object {
        fun from(o: JSONObject) = QuoteAnswerRaw(
            questionId = o.stringOrNull("questionId"),
            optionIds = o.stringList("optionIds"),
            text = o.stringOrNull("text"),
            region = o.stringOrNull("region"),
            date = o.stringOrNull("date"),
            images = o.stringList("images"),
        )
    }
}

data class QuoteFull(
    val id: Int,
    val categoryId: String?,
    val region: String?,
    val status: String?,          // OPEN | MATCHED | CLOSED | CANCELED
    val createdAt: String?,
    val acceptedResponseId: Int?,
    val answers: List<QuoteAnswerRaw>?,
    val targetTeacherId: Int?,
    val targetTeacher: QuotePro?,
    /** 서버가 정한 만료 시각(10-24~, 요청일+30일). 없으면 예전 서버 → createdAt 으로 계산. */
    val expiresAt: String? = null,
    /** 비회원(휴대폰 인증만 한 고객)의 요청 — 강사 화면 '비회원 요청' 표시. 없으면 false. */
    val guestRequest: Boolean = false,
    /** ★ 2026-11-10 신청자 유형(null = 일반). */
    val requesterType: String? = null,
    /** ★ 2026-11-10 강사 화면 배지(예: '학원 요청') — guestRequest 배지 자리에 같은 모양으로. */
    val requesterBadge: String? = null,
    /** ★ 2026-11-10 서버가 만든 읽을 수 있는 답(세트 순서·라벨 포함). 있으면 로컬 describe 대신 이것. */
    val describedAnswers: List<QuoteDescribedAnswer> = emptyList(),
    /** ★ 2026-11-14 지정 강사가 정중히 거절 — 요청자 본인에게만 사유 문장(서버가 정중한 말로 만든다). */
    val decline: QuoteDeclineNotice? = null,
    /** ★ 2026-11-27 수업 장소 주인 — MEMBER(회원이 있는 곳) | TEACHER(강사가 견적서에 적음). 구서버 null. */
    val placeOwner: String? = null,
    /** ★ 2026-12-25 비트 상담 정리 — 요청자가 견적서에 넣었을 때만. 없으면 화면은 예전 그대로. */
    val consultNote: com.muyeon.app.ui.bitconsult.model.ConsultNote? = null,
) {
    val isDirect: Boolean get() = targetTeacherId != null

    /** ★ 11-10 학원 등 일반이 아닌 신청자 요청(iOS isAcademyRequest 같은 규칙) — 거절 사유 '급여' 표기. */
    val isAcademyRequest: Boolean get() = !requesterType.isNullOrEmpty() && requesterType != "GENERAL"

    /** ★ 2026-11-10 학원 요청의 학원명 — 배지 옆에 따로 보여 준다(목록 제목 '첫 답'에서는 뺀다). */
    val academyName: String?
        get() = describedAnswers.firstOrNull { it.questionId == ACADEMY_NAME_QID }?.value?.ifBlank { null }
            ?: answers?.firstOrNull { it.questionId == ACADEMY_NAME_QID }?.text?.ifBlank { null }

    companion object {
        fun from(o: JSONObject) = QuoteFull(
            id = o.optInt("id"),
            categoryId = o.stringOrNull("categoryId"),
            region = o.stringOrNull("region"),
            status = o.stringOrNull("status"),
            createdAt = o.stringOrNull("createdAt"),
            acceptedResponseId = o.intOrNull("acceptedResponseId"),
            answers = o.optJSONArray("answers")?.map { QuoteAnswerRaw.from(it) },
            targetTeacherId = o.intOrNull("targetTeacherId"),
            targetTeacher = QuotePro.from(o.optJSONObject("targetTeacher")),
            expiresAt = o.stringOrNull("expiresAt"),
            guestRequest = o.optBoolean("guestRequest", false),
            consultNote = com.muyeon.app.ui.bitconsult.model.ConsultJson.note(o.optJSONObject("consultNote")),
            requesterType = o.stringOrNull("requesterType"),
            requesterBadge = o.stringOrNull("requesterBadge")?.ifBlank { null },
            describedAnswers = o.optJSONArray("describedAnswers")?.map { QuoteDescribedAnswer.from(it) }
                ?.filter { it.questionId.isNotEmpty() } ?: emptyList(),
            decline = o.optJSONObject("decline")?.let { d ->
                QuoteDeclineNotice(d.stringOrNull("reasonCode"), d.stringOrNull("message"))
            },
            placeOwner = o.stringOrNull("placeOwner"),
        )
    }
}

/** ★ 2026-11-14 강사가 정중히 거절한 사유(요청자에게 보이는 문장). */
data class QuoteDeclineNotice(val reasonCode: String?, val message: String?)

/** ★ 2026-11-10 GET /quotes/available · /quotes/:id 의 describedAnswers 한 줄. */
data class QuoteDescribedAnswer(val questionId: String, val label: String, val value: String) {
    companion object {
        fun from(o: JSONObject) = QuoteDescribedAnswer(
            questionId = o.stringOrNull("questionId").orEmpty(),
            label = o.stringOrNull("label").orEmpty(),
            value = o.stringOrNull("value").orEmpty(),
        )
    }
}

/** 학원 요청의 학원명 질문 id — 목록 제목('첫 답')에서 건너뛴다. */
const val ACADEMY_NAME_QID = "academyName"

/** 받은 견적 1건(강사가 보낸 응답). */
data class QuoteResponseItem(
    val id: Int,
    val price: String?,           // 가격 안내 메모(보조)
    val priceAmount: Int?,        // 구조화 금액(원) — 정렬/표시
    val priceUnit: String?,       // PER_SESSION | PER_MONTH | TOTAL
    val message: String?,
    val status: String?,          // SENT | ACCEPTED | REJECTED | WITHDRAWN(강사가 철회)
    val createdAt: String?,
    val responder: QuotePro?,
    // ★ 2026-11-10 보낸 제안 고치기·철회
    val editedAt: String? = null,
    val withdrawnAt: String? = null,
    val withdrawReason: String? = null,
    // ★ 2026-12-09 카드 조건 줄 — 예약금 · 홀비 · 수업 길이 · 장소.
    val paymentMode: String? = null,
    val depositAmount: Int? = null,
    val hallFee: String? = null,
    val terms: com.muyeon.app.ui.chat.proposal.LessonTerms = com.muyeon.app.ui.chat.proposal.LessonTerms(),
    /** ★ 2026-12-20 보낸 강사의 내 레슨 스타일(코드, 최대 3) — 비면 줄 없음. */
    val teacherLessonStyles: List<String> = emptyList(),
    val teacherLessonStyleLabels: List<String> = emptyList(),
) {
    /** 강사가 쓴 금액 메모만(서버가 넣은 금액 표시 글자는 뺀다). */
    val priceMemo: String? get() = com.muyeon.app.ui.quote.price.QuotePriceMemo.of(price, priceAmount, priceUnit)

    companion object {
        fun from(o: JSONObject) = QuoteResponseItem(
            id = o.optInt("id"),
            price = o.stringOrNull("price"),
            priceAmount = o.intOrNull("priceAmount"),
            priceUnit = o.stringOrNull("priceUnit"),
            message = o.stringOrNull("message"),
            status = o.stringOrNull("status"),
            createdAt = o.stringOrNull("createdAt"),
            responder = QuotePro.from(o.optJSONObject("responder")),
            editedAt = o.stringOrNull("editedAt"),
            withdrawnAt = o.stringOrNull("withdrawnAt"),
            withdrawReason = o.stringOrNull("withdrawReason"),
            paymentMode = o.stringOrNull("paymentMode"),
            depositAmount = o.intOrNull("depositAmount"),
            hallFee = o.stringOrNull("hallFee"),
            terms = com.muyeon.app.ui.chat.proposal.LessonTerms.from(o) ?: com.muyeon.app.ui.chat.proposal.LessonTerms(),
            teacherLessonStyles = com.muyeon.app.ui.lessonstyle.LessonStyles.parse(o, "teacherLessonStyles"),
            teacherLessonStyleLabels = com.muyeon.app.ui.lessonstyle.LessonStyles.parse(o, "teacherLessonStyleLabels"),
        )
    }
}

/** GET /quotes/:id — 요청 상세 + 받은 견적. */
data class QuoteDetailResponse(
    val quote: QuoteFull,
    val responses: List<QuoteResponseItem>,
    /** ★ 2026-12-17 포인트 3차 — 알림 받은 · 본 강사님 수(요청자 본인). 서버가 안 주면 null → 줄 숨김. */
    val stats: com.muyeon.app.ui.quote.boost.QuoteStats? = null,
) {
    companion object {
        fun from(o: JSONObject) = QuoteDetailResponse(
            quote = QuoteFull.from(o.optJSONObject("quote") ?: JSONObject()),
            responses = o.optJSONArray("responses")?.map { QuoteResponseItem.from(it) } ?: emptyList(),
            stats = com.muyeon.app.ui.quote.boost.QuoteStats.from(o.optJSONObject("stats") ?: o.optJSONObject("quote")?.optJSONObject("stats") ?: o),
        )
    }
}

/** GET /quotes/:id/recommendations — 무응답 요청 강사 추천 1건. */
data class RecommendedTeacher(
    val id: Int,
    val name: String?,
    val nickname: String?,
    val image: String?,
    val career: String?,
    val region: String?,
    val genres: List<String>?,
    val service: String?,
    val intro: String?,
    val rating: Double?,
    val reviewCount: Int?,
    val reasons: List<String>?,        // 추천 근거 라벨(지역 일치·바로 견적·평점 우수)
    val alreadyRequested: Boolean?,    // 이미 이 강사에게 지정 요청을 보냄
    val lastActiveAt: String?,
    val isOnline: Boolean?,
    val isScrapped: Boolean?,
    val existingRoomId: Int?,          // 나↔강사 기존 1:1 채팅방(분기 팝업)
    val activeQuoteId: Int?,           // 진행 중 지정요청 id
    val activeQuoteStatus: String?,    // OPEN | MATCHED — MATCHED 는 새 요청 차단(채택 보호)
) {
    val displayName: String get() = name?.ifEmpty { null } ?: nickname ?: "강사"

    companion object {
        fun from(o: JSONObject) = RecommendedTeacher(
            id = o.optInt("id"),
            name = o.stringOrNull("name"), nickname = o.stringOrNull("nickname"), image = o.stringOrNull("image"),
            career = o.stringOrNull("career"), region = o.stringOrNull("region"), genres = o.stringList("genres"),
            service = o.stringOrNull("service"), intro = o.stringOrNull("intro"),
            rating = o.doubleOrNull("rating"), reviewCount = o.intOrNull("reviewCount"),
            reasons = o.stringList("reasons"), alreadyRequested = o.boolOrNull("alreadyRequested"),
            lastActiveAt = o.stringOrNull("lastActiveAt"), isOnline = o.boolOrNull("isOnline"),
            isScrapped = o.boolOrNull("isScrapped"), existingRoomId = o.intOrNull("existingRoomId"),
            activeQuoteId = o.intOrNull("activeQuoteId"), activeQuoteStatus = o.stringOrNull("activeQuoteStatus"),
        )
    }
}

/** GET /quotes/available — 강사가 응답 가능한 견적요청 목록(견적 모아보기, 페이징). */
data class AvailableQuotesResponse(
    val needsGenre: Boolean?,      // 전공 미등록 안내 필요
    val items: List<QuoteFull>,
    val total: Int?,
    val page: Int?,
    val hasMore: Boolean?,
    val prefsApplied: Boolean?,    // 견적 수신 조건(레슨 설정) 적용 상태 — 배너용
    val prefsSummary: List<String>?,
    val prefsFilteredOut: Int?,
    val hasPrefs: Boolean?,
    val myCategoryIds: List<String>?,  // 내 전공 — 전공 외 견적 발송 확인 팝업용
    val newIds: List<Int>?,            // 직전 방문 이후 미열람(N 배지) — 서버 판정
) {
    companion object {
        fun from(o: JSONObject) = AvailableQuotesResponse(
            needsGenre = o.boolOrNull("needsGenre"),
            items = o.optJSONArray("items")?.map { QuoteFull.from(it) } ?: emptyList(),
            total = o.intOrNull("total"), page = o.intOrNull("page"), hasMore = o.boolOrNull("hasMore"),
            prefsApplied = o.boolOrNull("prefsApplied"), prefsSummary = o.stringList("prefsSummary"),
            prefsFilteredOut = o.intOrNull("prefsFilteredOut"), hasPrefs = o.boolOrNull("hasPrefs"),
            myCategoryIds = o.stringList("myCategoryIds"), newIds = o.intList("newIds"),
        )
    }
}

/** 견적 요청자(고객) 요약 — 강사가 보는 '내 보낸 견적' 카드용. */
data class QuoteCustomer(val id: Int?, val name: String?, val nickname: String?, val image: String?) {
    val displayName: String get() = name?.ifEmpty { null } ?: nickname ?: "회원"

    companion object {
        fun from(o: JSONObject?): QuoteCustomer? = o?.let {
            QuoteCustomer(it.intOrNull("id"), it.stringOrNull("name"), it.stringOrNull("nickname"), it.stringOrNull("image"))
        }
    }
}

/** GET /quotes/sent — 내가(강사·원장) 보낸 견적 1건. */
data class SentQuoteItem(
    val id: Int,
    val quoteId: Int,
    val price: String?,
    val priceAmount: Int?,
    val priceUnit: String?,
    val message: String?,
    val status: String?,          // 내 응답: SENT | ACCEPTED | REJECTED | WITHDRAWN(내가 철회)
    val chatRoomId: Int?,
    val createdAt: String?,
    val categoryId: String?,
    val region: String?,
    val quoteStatus: String?,     // 요청 상태: OPEN | MATCHED | EXPIRED | CANCELED
    val customer: QuoteCustomer?,
    // ★ 2026-11-10 보낸 제안 고치기·철회 — 고치기 시트를 보낸 값으로 채운다.
    val paymentMode: String? = null,
    /** ★ 2026-12-09 홀비(INCLUDED|SEPARATE|NONE|null). */
    val hallFee: String? = null,
    val depositAmount: Int? = null,
    val editedAt: String? = null,
    val withdrawnAt: String? = null,
    val withdrawReason: String? = null,
    /** ★ 2026-11-27 견적서에 적은 수업 길이·장소(+장소 주인). 구서버·예전 제안은 칸이 비어 있다. */
    val terms: com.muyeon.app.ui.chat.proposal.LessonTerms = com.muyeon.app.ui.chat.proposal.LessonTerms(),
) {
    companion object {
        fun from(o: JSONObject) = SentQuoteItem(
            id = o.optInt("id"), quoteId = o.optInt("quoteId"),
            price = o.stringOrNull("price"), priceAmount = o.intOrNull("priceAmount"),
            priceUnit = o.stringOrNull("priceUnit"), message = o.stringOrNull("message"),
            status = o.stringOrNull("status"), chatRoomId = o.intOrNull("chatRoomId"),
            createdAt = o.stringOrNull("createdAt"), categoryId = o.stringOrNull("categoryId"),
            region = o.stringOrNull("region"), quoteStatus = o.stringOrNull("quoteStatus"),
            customer = QuoteCustomer.from(o.optJSONObject("customer")),
            paymentMode = o.stringOrNull("paymentMode"), depositAmount = o.intOrNull("depositAmount"),
            hallFee = o.stringOrNull("hallFee"),
            editedAt = o.stringOrNull("editedAt"), withdrawnAt = o.stringOrNull("withdrawnAt"),
            withdrawReason = o.stringOrNull("withdrawReason"),
            terms = com.muyeon.app.ui.chat.proposal.LessonTerms.from(o) ?: com.muyeon.app.ui.chat.proposal.LessonTerms(),
        )
    }
}

/** GET /lesson-products?creatorId= — 추천 카드 '레슨 보기' 시트용. */
data class TeacherLessonItem(val id: Int, val title: String?, val genre: String?, val region: String?, val price: Int?) {
    companion object {
        fun from(o: JSONObject) = TeacherLessonItem(
            o.optInt("id"), o.stringOrNull("title"), o.stringOrNull("genre"),
            o.stringOrNull("region"), o.intOrNull("price"),
        )
    }
}

/** GET /quotes/recommend-blocks — 추천에서 제외한 강사 1건(해제 화면용). */
data class RecommendBlockedTeacher(
    val teacherId: Int,
    val name: String,
    val image: String?,
    val blockedAt: String?,
) {
    companion object {
        fun from(o: JSONObject) = RecommendBlockedTeacher(
            o.optInt("teacherId"),
            o.stringOrNull("name") ?: "강사",
            o.stringOrNull("image"),
            o.stringOrNull("blockedAt"),
        )
    }
}

/** GET /quotes/dashboard?role= — 견적관리 허브 대시보드(iOS QuoteDashboardView.swift 모델). */
data class QuoteDashboardData(
    val role: String?,
    // teacher
    val todayLessons: Int?,
    val newRequests: Int?,
    val sentPending: Int?,
    val accepted: Int?,
    val pendingSchedules: Int?,
    // customer
    val upcomingReservations: Int?,
    val unreadQuotes: Int?,
    val openRequests: Int?,
    val doneLessons: Int?,
    val upcoming: List<QuoteDashUpcoming>?,
) {
    companion object {
        fun from(o: JSONObject) = QuoteDashboardData(
            role = o.stringOrNull("role"),
            todayLessons = o.intOrNull("todayLessons"), newRequests = o.intOrNull("newRequests"),
            sentPending = o.intOrNull("sentPending"), accepted = o.intOrNull("accepted"),
            pendingSchedules = o.intOrNull("pendingSchedules"),
            upcomingReservations = o.intOrNull("upcomingReservations"), unreadQuotes = o.intOrNull("unreadQuotes"),
            openRequests = o.intOrNull("openRequests"), doneLessons = o.intOrNull("doneLessons"),
            upcoming = o.optJSONArray("upcoming")?.map { QuoteDashUpcoming.from(it) },
        )
    }
}

data class QuoteDashUpcoming(
    val id: Int,
    val date: String?,
    val time: String?,
    val title: String?,
    val counterpart: String?,
    val lessonId: Int?,
    val reservationId: Int?,
) {
    companion object {
        fun from(o: JSONObject) = QuoteDashUpcoming(
            id = o.optInt("id"), date = o.stringOrNull("date"), time = o.stringOrNull("time"),
            title = o.stringOrNull("title"), counterpart = o.stringOrNull("counterpart"),
            lessonId = o.intOrNull("lessonId"), reservationId = o.intOrNull("reservationId"),
        )
    }
}

/** accept / startChat 공통 응답 — { roomId } 또는 { chatRoomId, roomId }. */
internal fun JSONObject.effectiveRoomId(): Int = intOrNull("roomId") ?: intOrNull("chatRoomId") ?: 0

internal fun JSONArray.mapObjects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
