package com.muyeon.app.navigation

import com.muyeon.app.ui.main.MainTab

/**
 * 웹 주소 → 앱 화면 표(앱으로 옮긴 화면만). 푸시·링크·웹 창 이동·네이티브 복귀(NativeWebRoute)가 모두 이 표를 본다.
 *   여기 없는 주소는 웹 창으로 연다. 새 앱 화면이 생기면 한 줄 — docs/ARCHITECTURE.md §1.
 */
object NativeRoutes {
    sealed interface Target {
        data class Tab(val tab: MainTab) : Target
        /** 탭 위 앱 화면(바깥 NavHost 경로). */
        data class Route(
            val route: String,
            /** 로그인해야 보는 화면(웹 meta auth) — 비회원이면 셸이 로그인 창을 먼저 연다(돌아오면 그 주소로). */
            val auth: Boolean = false,
        ) : Target
        /**
         * ★ 2026-11-08 웹 페이지가 열리자마자 네이티브 화면으로 넘기는 주소(이력서 관리·레슨 일정).
         *   앱 셸에서 웹 창을 거치면 웹 창 + 네이티브 화면이 두 겹으로 떴다 — 웹 창 없이 바로 네이티브를 연다.
         */
        data class Action(val action: String, val data: Map<String, String> = emptyMap()) : Target
    }

    private val COMMUNITY_POST = Regex("^/community/post/(\\d+)/?$")
    private val PERFORMANCE = Regex("^/performance/(\\d+)/?$")
    private val JOB = Regex("^/jobs/(\\d+)/?$")
    private val SUB = Regex("^/subs/(\\d+)/?$")
    private val TEACHER = Regex("^/teachers/(\\d+)/?$")
    private val LESSON = Regex("^/lessons/(\\d+)/?$")
    /** ★ 12-05 커뮤니티 방 링크 — /chat/:id(1:1 방)보다 먼저 본다("community"를 방 번호로 읽지 않게). */
    private val COMMUNITY_ROOM = Regex("^/chat/community/(\\d+)/?$")
    private val CHAT_ROOM = Regex("^/chat/(\\d+)/?$")
    private val TRANSFER = Regex("^/studio-transfers/(\\d+)/?$")
    private val MEMBERSHIP = Regex("^/membership/[A-Za-z_]+/?$")
    private val DANCER = Regex("^/dancers/(\\d+)/?$")
    /** 지원자 이력서 — 웹 /jobs·/subs·/casting/:id/applicants/:applicationId. */
    private val APPLICANT = Regex("^/(jobs|subs|casting)/(\\d+)/applicants/(\\d+)/?$")
    private val CASTING = Regex("^/casting/(\\d+)/?$")
    private val INQUIRY = Regex("^/support/inquiries/(\\d+)/?$")
    private val QUOTE = Regex("^/myQuotes/(\\d+)/?$")
    private val SPACE = Regex("^/spaces/(\\d+)/?$")
    private val RESERVATION = Regex("^/reservations/(\\d+)/?$")
    // 묶음 5 — 견적 응답(웹 /availableQuotes/:id, ?sent=1 은 제목 힌트라 무시 · ?compose=1 은 로그인 뒤 작성 시트).
    private val AVAILABLE_QUOTE = Regex("^/availableQuotes/(\\d+)/?$")
    /** ★ 2026-12-21 대타 평가 — 웹 /sub-rating/:applicationId. */
    private val SUB_RATING = Regex("^/sub-rating/(\\d+)/?$")

    /**
     * ★ 2026-12-19 강사 · 학원(레슨 제공 중)인가 — 그러면 요청 링크(/availableQuotes/:id)를 새 목록 + 상세 시트로 연다.
     *   앱 시작 때 QuoteFeedUseCase.canBrowseAll 로 채운다(MuyeonApplication). 일반 회원 · 비회원은 예전 요청 화면.
     */
    @Volatile var opensReqList: () -> Boolean = { false }

    fun resolve(path: String?): Target? {
        val clean = path?.substringBefore('#') ?: return null
        val p = clean.substringBefore('?')
        val query = clean.substringAfter('?', "").split('&').filter { it.contains('=') }.associate { it.substringBefore('=') to it.substringAfter('=') }
        when (p.trimEnd('/')) {
            "/profileResume", "/resume" -> return Target.Action("openResumeList", mapOf("mode" to if (query["as"] == "dancer") "dancer" else "teacher"))
            "/lessonCalendar" -> return Target.Action("openLessonCalendar", query["lessonId"]?.let { mapOf("lessonId" to it) } ?: emptyMap())
            // ★ 2026-11-08 채용공고 작성 · 구직 프로필 등록 — 앱 화면이 있다(웹 창 대신).
            //  ★ 2026-11-10 레슨 요청 [네, 강사 구해요]·월 횟수 소진의 ?prefill=<id> 를 넘긴다(예전엔 쿼리를 버려 빈 폼이 열렸다).
            "/jobs/create" -> return Target.Action("openJobPostingForm", query["prefill"]?.ifBlank { null }?.let { mapOf("prefill" to it) } ?: emptyMap())
            "/profileManage" -> if (query["seek"] == "1") return Target.Action("openSeekProfile")
            // ★ 2026-11-08 전체 메뉴 점검 — 앱 화면이 이미 있는데 웹으로 가던 주소.
            "/myLessons" -> return Target.Action("openLessonManage")
            "/casting/create" -> return Target.Action("openCastingStage", mapOf("screen" to "create"))
            "/casting/all" -> return Target.Action("openCastingStage", mapOf("screen" to "castingList"))
            "/teachers" -> return Target.Action("openHomeTeachers")
            "/lessons/create" -> return Target.Action("openLessonCreate")
            // ★ 2026-12-18 혜택 미션 [AI로 레슨 만들기] — 내 레슨의 [AI 레슨 만들기]와 같은 AI 화면(프로필 등록 안내 포함). AI 꺼짐이면 일반 개설.
            "/lessons/create/ai" -> return Target.Action("openAiLesson")
            // ★ 2026-11-08 받은/보낸 견적 — 앱 화면(openMyQuotes)이 있는데 웹으로 가던 주소(견적 요청 완료 '견적 보기' 등).
            "/myQuotes" -> return Target.Action("openMyQuotes", (query["tab"] ?: "sent".takeIf { query["sent"] == "1" })?.let { mapOf("tab" to it) } ?: emptyMap())
            // ★ 2026-11-08 링크·푸시 점검 — 받은 견적 푸시(/home?quotesPopup=1)는 받은 견적 화면, 자동견적 발송 내역은 앱 화면(iOS 와 같다).
            // ★ 2026-11-18 isPro=1 필수 — 이 주소는 강사·학원에게 가는 '받은 요청' 알림 전용이다(웹도 받을 수 있는 유형만 팝업).
            //  isPro 없이 openMyQuotes 를 열면 '내 레슨 요청(고객)' 대시보드로 가서, 강사가 알림을 눌러도 받은 요청을 못 봤다
            //  (11-17 이시형 강사 — 발레위 학원 지정 요청). 서버는 11-18부터 /availableQuotes/:id(요청 상세)로 보내고,
            //  이 줄은 그 전에 쌓인 알림을 위한 것. 받은 요청 알림을 '고객 화면'으로 보내지 말 것.
            "/home" -> if (query["quotesPopup"] == "1") return Target.Action("openMyQuotes", mapOf("isPro" to "1"))
            "/autoQuoteHistory" -> return Target.Action("openAutoQuoteHistory")
            // ★ 2026-11-08 앱 화면(NativeActionRouter 표)이 이미 있는데 웹으로 가던 주소 — 전체 메뉴·링크·푸시.
            "/notifications" -> return Target.Action("openNotifications")
            "/notificationSettings" -> return Target.Action("openNotificationSettings")
            // ★ 2026-12-18 멤버십 제거(포인트로 대체) — 예전 멤버십 주소·푸시·링크는 혜택 화면으로.
            "/myMembership", "/myMembership/performance", "/pricing" -> return Target.Route(Screen.Benefits.route, auth = true)
            "/my/academyTeachers" -> return Target.Action("openAcademyTeachers")
            "/my/academyInvites" -> return Target.Action("openAcademyInvites")
            "/mySpaces" -> return Target.Action("openMySpaces")
            "/mySpaceBookings" -> return Target.Action("openMySpaceBookings")
            "/myStudioTransfers" -> return Target.Action("openMyStudioTransfers")
            "/studio" -> return Target.Action("openStudioOps")
            "/studio/members" -> return Target.Action("openStudioMembers")
            "/studio/sales" -> return Target.Action("openStudioSales")
            "/studio/schedule" -> return Target.Action("openStudioSchedule")
            "/quoteBrowse" -> return Target.Action("openQuoteBrowse")
            "/recommendBlocks" -> return Target.Action("openRecommendBlocks")
            // 내 공고 관리(채용·대타·캐스팅 — 같은 /me/postings/page) — 앱 공고 관리 화면.
            "/myPostings" -> return Target.Action("openMyJobPostings")
            "/lessonSlots" -> return Target.Action("openLessonSlotManage", query["lessonProductId"]?.let { mapOf("lessonProductId" to it) } ?: emptyMap())
            "/lessonHub" -> return Target.Action("openLessonQuoteHub")
            "/chat" -> return Target.Action("openChatList")
            // ★ 2026-11-08 서버 푸시·알림톡이 보내는 주소 중 웹으로 가던 것(링크·푸시 점검).
            "/quotes/sent" -> return Target.Action("openMyQuotes", mapOf("tab" to "sent"))
            // ★ 2026-12-19 이어쓰기 알림(?draft=1) — 서버에 둔 쓰던 레슨 요청으로 바로 이어 쓴다.
            "/quoteRequest" -> return Target.Action("openQuoteWizard", if (query["draft"] == "1") mapOf("draft" to "1") else emptyMap())
            "/quoteSettings" -> return Target.Action("openAutoQuoteTemplates")
            "/mySpaceReservations" -> return Target.Action("openMySpaceReservations")
            // ★ 2026-11-08 고객센터 — 공지사항(웹 /noticeDetail 은 state 로 id 를 받는다 — 링크는 ?id=)·FAQ.
            "/notice" -> return Target.Route(Screen.Notices.route)
            "/noticeDetail" -> return Target.Route(query["id"]?.toLongOrNull()?.let { Screen.NoticeDetail.build(it) } ?: Screen.Notices.route)
            "/faq" -> return Target.Route(Screen.Faq.route)
            // 상담 채팅 — ?room=N 이면 그 방(운영자 답장 푸시·알림함), 아니면 목록.
            "/support/chat" -> return Target.Route(
                query["room"]?.toLongOrNull()?.let { Screen.SupportChatRoom.build(it) } ?: Screen.SupportChatList.route, auth = true,
            )
            "/likes" -> return Target.Route(Screen.Likes.route, auth = true)
            "/myReservations" -> return Target.Route(Screen.MyReservations.route, auth = true)
            "/dancers" -> return Target.Route(Screen.Dancers.route)
            // 본인확인 표준창 복귀(?niceToken=)는 웹 화면이 읽는 주소라 앱 화면으로 바꾸지 않는다(앱은 자기 웹창에서 가로챈다).
            "/profileEdit" -> if (query.isEmpty()) return Target.Route(Screen.ProfileEdit.route, auth = true)
            "/my/credentials" -> return Target.Route(Screen.Credentials.route, auth = true)
            // ★ 2026-12-14 강사 예약금 정산 · 정산 계좌(MY '예약금 정산' 줄).
            "/my/depositSettlements" -> return Target.Route(Screen.DepositSettlements.route, auth = true)
            "/my/payoutAccount" -> return Target.Route(Screen.PayoutAccount.route, auth = true)
            "/benefits" -> return Target.Route(Screen.Benefits.route, auth = true) // ★ 2026-12-08 포인트 혜택
            "/benefits/qna" -> return Target.Route(Screen.DanceQna.route, auth = true) // ★ 2026-12-17 무용 질문
            "/benefits/promo" -> return Target.Route(Screen.LessonPromo.route, auth = true) // ★ 2026-12-17 내 레슨 홍보
            "/changePassword" -> return Target.Route(Screen.ChangePassword.route, auth = true)
            "/lessonGenres" -> return Target.Route(Screen.LessonGenres.route, auth = true)
            "/withdraw" -> return Target.Route(Screen.Withdraw.route, auth = true)
            "/subTrust" -> return Target.Route(Screen.SubTrust.route, auth = true)
            // ★ 2026-12-21 대타 매너 온도 · 대타 평가(푸시 SUB_RATE_REQUEST·SUB_RATE_REMIND·SUB_PAY_CHECK 의 주소).
            "/subManner" -> return Target.Route(Screen.SubManner.route, auth = true)
            "/setting" -> return Target.Route(Screen.Settings.route)
            "/blockedUsers" -> return Target.Route(Screen.BlockedUsers.route, auth = true)
            "/myApplications" -> return Target.Route(Screen.MyApplications.route, auth = true)
            // 받은 지원 — ?kind=&postingId=(예전 링크 ?jobId= 는 채용) 로 공고 하나만.
            "/receivedApplications" -> return Target.Route(
                Screen.ReceivedApplications.build(
                    query["kind"] ?: if (query["jobId"] != null) "JOB" else null,
                    (query["postingId"] ?: query["jobId"])?.toLongOrNull(),
                ),
                auth = true,
            )
            "/support/inquiries" -> return Target.Route(Screen.SupportInquiries.route, auth = true)
            "/support/inquiry" -> return Target.Route(Screen.SupportCompose.build(Screen.SupportCompose.INQUIRY), auth = true)
            "/support/feedback" -> return Target.Route(Screen.SupportCompose.build(Screen.SupportCompose.FEEDBACK), auth = true)
            // ★ 2026-11-08 홈 '전체보기' 레슨 목록 — 쿼리(title·type)가 있어도 앱 화면.
            "/lessonList" -> return Target.Route(Screen.LessonList.build(query["title"]?.let(android.net.Uri::decode), query["type"], query["genre"]?.let(android.net.Uri::decode)))
            // ★ 2026-11-08 홈 [레슨] '레슨을 찾는 회원들' 전체보기.
            //   ★ 2026-11-26 비회원도 연다(/public/quotes/home/page 읽기 전용) — 답장은 상세(/availableQuotes/:id)에서 로그인 안내.
            "/quoteFeed" -> return Target.Route(Screen.QuoteFeed.build(query["category"], query["open"]))
            // ★ 2026-11-08 (b4) 약관(?doc=·?version=, 앱 안 ?embed=1 은 무시)·서비스 소개·관심 지역·지역 추가·관심 조건 알림 — 앱 화면.
            "/policy" -> return Target.Route(Screen.Policy.build(query["doc"]?.let(android.net.Uri::decode), query["version"]?.let(android.net.Uri::decode)))
            "/about" -> return Target.Route(Screen.About.route)
            "/myRegions" -> return Target.Route(Screen.MyRegions.route)
            "/addRegion" -> return Target.Route(Screen.AddRegion.route)
            "/alerts" -> return Target.Route(Screen.Alerts.route, auth = true)
            // ★ 2026-11-08 묶음 2 — 학원 정보 관리(AI 도우미 초안 ?aiDraft= 도) · 캐스팅·공연 자료 업로드.
            "/academyProfile" -> return Target.Route(Screen.AcademyEdit.build(query["aiDraft"]?.let(android.net.Uri::decode)), auth = true)
            "/my/castingMaterials" -> return Target.Route(Screen.CastingMaterials.build("CASTING"), auth = true)
            "/my/performanceMaterials" -> return Target.Route(Screen.CastingMaterials.build("PERFORMANCE"), auth = true)
            "/my/etcMaterials" -> return Target.Route(Screen.CastingMaterials.build("ETC"), auth = true)
            // ★ 2026-11-08 [b1] 가입(약관 가입 모드 · 이메일 가입 · 소셜 추가정보) · 학원 인증 차단 · 점검 — 앱 화면(LoginActivity · GateActivity).
            "/signupTerms" -> if (query["mode"] != "gate") return Target.Action("openSignup", mapOf("path" to clean))
            "/register", "/social-signup" -> return Target.Action("openSignup", mapOf("path" to clean))
            "/verify-required" -> return Target.Action("openVerifyRequired")
            "/maintenance" -> return Target.Action("openMaintenance")
        }
        // ★ 2026-11-08 묶음 0 — 앱 화면이 이미 있는데 웹 창으로 가던 주소(NativeRoutesB0).
        NativeRoutesB0.resolve(p.trimEnd('/'), query, clean.contains('?'))?.let { return it }
        // ★ 2026-11-08 묶음 3 — 대타공고 수정 · 커뮤니티 글쓰기/수정(NativeRoutesB3).
        NativeRoutesB3.resolve(p.trimEnd('/'), query)?.let { return it }
        // ★ 2026-12-05 스타일 — 상세·글쓰기·고치기·내 스타일·통계(NativeRoutesStyle).
        NativeRoutesStyle.resolve(p.trimEnd('/'), query)?.let { return it }
        SUB_RATING.find(p)?.let { return Target.Route(Screen.SubRating.build(it.groupValues[1].toLong()), auth = true) }
        COMMUNITY_POST.find(p)?.let { return Target.Route(Screen.CommunityPost.build(it.groupValues[1].toLong())) }
        if (p.trimEnd('/') == "/community" && !clean.contains('?')) return Target.Route(Screen.CommunityList.route)
        // 대타공고 등록 — 설문식 앱 화면(레슨 요청 [네, 강사 구해요]에서 온 ?prefill= 도).
        if (p.trimEnd('/') == "/subs/create") {
            val prefill = clean.substringAfter('?', "").split('&').firstOrNull { it.startsWith("prefill=") }?.substringAfter('=')
            return Target.Route(Screen.SubWizard.build(prefill))
        }
        TEACHER.find(p)?.let { if (!clean.contains('?')) return Target.Action("openPublicProfile", mapOf("userId" to it.groupValues[1])) }
        // 답변 완료 푸시(SUPPORT_ANSWERED)의 착지점.
        INQUIRY.find(p)?.let { return Target.Route(Screen.SupportInquiryDetail.build(it.groupValues[1].toLong()), auth = true) }
        APPLICANT.find(p)?.let { m ->
            val (seg, pid, aid) = m.destructured
            val kind = when (seg) { "subs" -> "SUB"; "casting" -> "CASTING"; else -> "JOB" }
            return Target.Action("openApplicantResume", mapOf("applicationKind" to kind,
                (when (kind) { "SUB" -> "subId"; "CASTING" -> "callId"; else -> "jobId" }) to pid, "applicationId" to aid))
        }
        // ★ 2026-11-15 무용수 상세는 비회원도 연다(서버가 소개만 준다) — 로그인 먼저 열지 않는다.
        DANCER.find(p)?.let { return Target.Route(Screen.DancerDetail.build(it.groupValues[1].toLong())) }
        // 캐스팅 공고 상세 — 앱 캐스팅·무대 화면(지원 내역·찜에서 연다).
        CASTING.find(p)?.let { return Target.Action("openCastingStage", mapOf("castingId" to it.groupValues[1])) }
        MEMBERSHIP.find(p)?.let { return Target.Route(Screen.Benefits.route, auth = true) }
        COMMUNITY_ROOM.find(p)?.let { return Target.Action("openCommunityRoom", mapOf("roomId" to it.groupValues[1])) }
        CHAT_ROOM.find(p)?.let { return Target.Action("openChatRoom", mapOf("roomId" to it.groupValues[1])) }
        TRANSFER.find(p)?.let { return Target.Action("openStudioTransferDetail", mapOf("id" to it.groupValues[1])) }
        // ★ 2026-11-08 레슨 예약 상세 — 앱 화면(openLessonReservationDetail)이 있다(결제 완료 뒤 이동 등).
        QUOTE.find(p)?.let { m -> return Target.Action("openReceivedQuotes", buildMap { put("quoteId", m.groupValues[1]); query["r"]?.let { put("r", it) } }) }
        SPACE.find(p)?.let { return Target.Action("openSpaceDetail", buildMap { put("spaceId", it.groupValues[1]); query["date"]?.let { d -> put("date", d) } }) }
        RESERVATION.find(p)?.let { return Target.Action("openLessonReservationDetail", mapOf("reservationId" to it.groupValues[1])) }
        LESSON.find(p)?.let { return Target.Action("openLessonDetail", mapOf("lessonId" to it.groupValues[1])) }
        JOB.find(p)?.let { return Target.Route(Screen.JobDetail.build(it.groupValues[1].toLong())) }
        SUB.find(p)?.let { return Target.Route(Screen.SubDetail.build(it.groupValues[1].toLong())) }
        PERFORMANCE.find(p)?.let { return Target.Route(Screen.PerformanceDetail.build(it.groupValues[1].toLong())) }
        // 묶음 5 — 견적 응답(요청 하나 보고 견적 보내기).
        //   ★ 12-19 강사 · 학원은 새 목록에서 그 요청 상세 시트(작성 시트 ?compose=1 은 예전 길 그대로).
        AVAILABLE_QUOTE.find(p)?.let { m ->
            if (query["compose"] != "1" && opensReqList()) return Target.Route(Screen.QuoteFeed.link(m.groupValues[1].toLong()), auth = true)
        }
        AVAILABLE_QUOTE.find(p)?.let { m -> return Target.Action("openQuoteRespond", buildMap { put("quoteId", m.groupValues[1]); if (query["compose"] == "1") put("compose", "1") }) }
        // 탭 루트는 쿼리가 없을 때만(쿼리 = 웹 화면 상태 지정 — 웹이 그린다).
        //   ★ 12-09 단, /style?chip=… 은 앱 스타일 탭(그 칸으로) — [스타일 둘러보기].
        if (clean.contains('?') && !(p.trimEnd('/') == "/style" && query.keys == setOf("chip"))) return null
        return MainTab.fromWebPath(p)?.takeIf { it.nativeReady }?.let { Target.Tab(it) }
    }
}
