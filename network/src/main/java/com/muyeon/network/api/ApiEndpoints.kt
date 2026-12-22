package com.muyeon.network.api

/**
 * 모든 서버 API 경로의 단일 출처(SSOT). 화면·저장소에서 경로 문자열 하드코딩 금지.
 *   서버: muyeon-backend(NestJS), nginx 가 `/api` → 백엔드로 넘긴다. 응답은 봉투 없이 객체 그대로.
 *   새 경로는 출처(컨트롤러 파일)를 주석으로 남긴다 — docs/ARCHITECTURE.md 9단계 체크리스트 1번.
 */
object ApiEndpoints {
    const val API = "api"

    /** app-menus.controller.ts — surface=TAB|MY|SHORTCUT, 유형은 X-Active-Type. */
    object AppMenus {
        const val LIST = "$API/app-menus"
    }

    /** roles.controller.ts — 내 보유 유형·활성유형. */
    object Roles {
        const val MINE = "$API/me/roles"
    }

    /** scraps.controller.ts — 목록은 me/scraps, 토글은 영역별 경로. */
    object Scraps {
        const val MINE = "$API/me/scraps"                     // GET ?targetType=
        const val TOGGLE = "$API/{segment}/{id}/scrap"        // POST 찜 / DELETE 해제
    }

    /** performances.controller.ts */
    object Performances {
        const val PAGE = "$API/performances/page"             // GET genre·subGenre·tag·cursor·limit
        const val DETAIL = "$API/performances/{id}"
        const val SEARCH = "$API/performances/search"              // GET q·statuses·genres·regions·sort·cursor·limit → { items, hasMore, nextCursor, total }
        const val SEARCH_COUNT = "$API/performances/search/count"  // GET 같은 조건 → { total }
    }

    /** community.controller.ts */
    object Community {
        const val POSTS_PAGE = "$API/community/posts/page"                        // GET category·sort·cursor·limit
        const val POST = "$API/community/posts/{id}"                              // GET(?comments=0) · DELETE
        const val POST_LIKE = "$API/community/posts/{id}/like"                    // POST → { liked, likeCount }
        const val COMMENTS_PAGE = "$API/community/posts/{id}/comments/page"
        const val REPLIES_PAGE = "$API/community/posts/{id}/comments/{parentId}/replies/page"
        const val COMMENTS = "$API/community/posts/{id}/comments"                 // POST { body, parentId? }
        const val COMMENT = "$API/community/posts/{id}/comments/{commentId}"      // PATCH { body } · DELETE
        const val COMMENT_LIKE = "$API/community/posts/{id}/comments/{commentId}/like"
    }

    /** reports.controller.ts · blocks.controller.ts */
    object Safety {
        const val REPORTS = "$API/reports"                                        // POST { targetType, targetId, reason, detail? }
        const val BLOCK = "$API/users/{id}/block"                                 // POST 차단 · DELETE 해제
        const val MY_BLOCKS = "$API/me/blocks"                                    // GET → [{ id, name, image, blockedAt }]
    }

    /** auth.controller.ts */
    object Auth {
        const val ACTIVE_TYPE = "$API/auth/me/active-type"   // PATCH { type }
        const val UI_FLAGS = "$API/auth/me/ui-flags"         // GET { flags } · PATCH { key: true }
        // ★ 2026-11-08 로그인·아이디 찾기·비밀번호 재설정(웹 Login.js · AccountRecovery.js) — auth.controller.ts
        const val LOGIN = "$API/auth/login"                                  // POST { email, password } → { accessToken, sessionId, user }
        const val FIND_ID = "$API/auth/find-id"                              // POST { name, phone } → { email } · 404 '일치하는 회원 정보가 없습니다.'
        const val EMAIL_SEND_CODE = "$API/auth/email/send-code"              // POST { email, purpose: RESET } (메일 발송)
        const val RESET_PASSWORD_EMAIL = "$API/auth/reset-password-email"    // POST { email, code, newPassword } → { ok }
        const val TERMS_AGREE = "$API/auth/terms/agree"                      // POST { agreements } (약관 게이트 — 로그인 뒤 termsAgreed=false)
        // ★ 2026-11-08 [b1] 가입·소셜 추가정보(웹 Register.js · SocialSignup.js) — auth.controller.ts · identity.controller.ts · roles.controller.ts
        const val EMAIL_VERIFY_CODE = "$API/auth/email/verify-code"          // POST { email, code, purpose: SIGNUP }
        const val REGISTER = "$API/auth/register"                            // POST { email, password, name, phone?, identityToken?, agreements } → { accessToken, sessionId, user }
        const val SOCIAL_COMPLETE = "$API/auth/me/social-complete"           // PATCH { name, identityToken? } → 갱신된 user
        const val NICE_CONFIG = "$API/identity/nice/config"                  // GET → { available, required }
        const val NICE_START = "$API/identity/nice/start"                    // POST { returnTo } → { authUrl } (가입 전 본인확인)
        const val NICE_RESULT = "$API/identity/nice/result"                  // GET ?token= → { name, phone(가림) }
        const val ROLES = "$API/me/roles"                                    // POST { role } (가입 직후 회원유형 — 웹 __onRoleComplete callAddRole)
        const val ROLE_VERIFICATION = "$API/me/roles/{role}/verification"    // POST { documents, academyName?, businessRegistrationNumber?, businessStartDate? } → { autoApproved }
    }

    /** MY 화면이 읽는 것 — 출처 파일은 각 줄 끝 주석. */
    object My {
        const val ME = "$API/auth/me"                                         // auth.controller.ts
        const val NOTI_UNREAD = "$API/notifications/unread-count"             // notifications.controller.ts → number
        const val QUOTE_UNREAD = "$API/quotes/unread-count"                   // quotes.controller.ts → { count }
        const val PENDING_POSTINGS = "$API/me/pending-postings/summary"       // → { total, roles:[{role,status}] }
        const val CASTING_MATERIAL_ACCESS = "$API/casting-materials/access"   // → { allowed }
        const val SUPPORT_CHAT_ELIGIBILITY = "$API/support-chat/eligibility"  // → { eligible, hasRooms }
    }

    /** 홈(웹 Home·TeacherHome·HomeClassic) — 출처는 줄 끝 주석. */
    object Home {
        const val LESSON_PREVIEW = "$API/lesson-products/home-preview"   // lesson-products.controller.ts — GET genre·regionCode·sido
        const val LESSON_PAGE = "$API/lesson-products/page"              // GET genre·genreMatch·lessonKind·academyOnly·scheduled·regionCode·sido·cursor·limit → { items, hasMore, nextCursor }
        const val MY_LESSONS = "$API/lesson-products/mine"
        const val JOBS = "$API/jobs"                                     // jobs.controller.ts
        const val SUBS = "$API/subs"                                     // subs.controller.ts
        const val SPACES = "$API/spaces"                                 // spaces.controller.ts
        const val TRANSFERS = "$API/studio-transfers/page"               // studio-transfers.controller.ts
        const val NOTICES = "$API/notices"                               // notices.controller.ts
        const val QUOTES = "$API/quotes/home"                            // quotes.controller.ts
        const val TAB_UPDATES = "$API/home/tab-updates"                   // GET { performance, casting, stageNews } ISO|null
        const val RECOMMEND_BLOCKS = "$API/quotes/recommend-blocks"      // POST { teacherId }
        const val ACADEMY_PROFILE = "$API/auth/me/academy"               // auth.controller.ts
        const val RECOMMENDED_TEACHERS = "$API/teachers/recommended"     // profiles.controller.ts
        const val MY_POSTINGS = "$API/me/postings"
        const val TEACHER_PREVIEW = "$API/home/teacher-preview"          // home.controller.ts
        const val FEED_PAGE = "$API/home/feed/page"
        const val MY_APPLICATIONS = "$API/me/applications"
        const val MY_VIEWED_JOBS = "$API/jobs/views/mine"
        const val ROLE_HERO = "$API/home/role-hero"                      // 회원유형 화면 배경(랜덤 1장)
    }

    /** profiles.controller.ts */
    /** 채용 탭 목록 — jobs.controller.ts · profiles.controller.ts(seekers) · subs.controller.ts. */
    object Recruit {
        const val JOBS_PAGE = "$API/jobs/page"                    // GET region·career·salary(쉼표)·cursor·limit → { items, hasMore, nextCursor }
        const val JOBS_FOR_ME = "$API/jobs/recommended-for-me"    // GET limit — 강사·무용수 '나에게 맞는 공고'
        const val JOB_CATEGORIES = "$API/jobs/categories"         // GET → { items: [{ code, name }] }
        const val JOBS_POWER = "$API/jobs/power"                  // ★ 12-18 GET → 지금 켜진 파워 공고(최대 10 · 매번 섞음) — 스위치 꺼짐 404
        const val RECRUIT_PREFILL = "$API/quotes/recruit-prefill/{id}"  // quotes.controller.ts — 본인·1시간
        const val SUBS = "$API/subs"                              // GET region·field·target·salary·scheduleType·minClassCount → 배열(커서 없음)
    }

    object Teachers {
        const val PAGE = "$API/teachers/page"                // GET lesson·genre|field·region·regionKind·sort·cursor·limit
    }

    /** ★ 2026-11-08 고객센터 — content.controller.ts(공지·FAQ, 공개) · support-inquiries.controller.ts(1:1 문의·의견, 로그인). */
    object Support {
        const val NOTICES = "$API/notices"                            // GET → Notice[](고정 먼저 → 최신)
        const val NOTICE = "$API/notices/{id}"                        // GET(조회수 +1)
        const val FAQS = "$API/faqs"                                  // GET ?category= → Faq[]
        const val FAQ_CATEGORIES = "$API/faqs/categories"             // GET → string[]
        const val INQUIRIES = "$API/support-inquiries"                // POST { type: INQUIRY|FEEDBACK, content(1~1000) }
        const val MY_INQUIRIES = "$API/support-inquiries/mine"        // GET → 내 1:1 문의(INQUIRY)만
        const val INQUIRY = "$API/support-inquiries/{id}"             // GET 상세(본인) · DELETE
    }

    /** ★ 2026-11-08 내가 예약한 내역(웹 MyReservations) — lesson-booking.controller.ts · lessons.controller.ts. */
    object Reservations {
        const val HISTORY_PAGE = "$API/me/lesson-reservations/history/page"   // GET category(PERSONAL|ACADEMY|CANCELED)·period·cursor·limit
        const val COMPLETED_PAGE = "$API/lessons/me/completed-lessons/page"   // GET period·cursor·limit — 레슨 완료(후기)
    }

    /** ★ 2026-11-08 지원 내역 — me.controller.ts(내가 지원한 공고 · 받은 지원). kind = JOB|SUB|CASTING. */
    object Applications {
        const val MINE_PAGE = "$API/me/applications/page"                                   // GET tab(ALL|PROGRESS|CONFIRMED|REJECTED)·period·cursor·limit → { items, counts, … }
        const val MINE_WITHDRAW = "$API/me/applications/{kind}/{id}/withdraw"               // POST 지원 취소(확정 전)
        const val MINE_ARCHIVE = "$API/me/applications/{kind}/{id}"                         // DELETE 내 목록에서만 숨김
        const val RECEIVED_PAGE = "$API/me/received-applications/page"                      // GET kind·postingId·archived·cursor·limit → { items, archivedCount, … }
        const val RECEIVED_ARCHIVE = "$API/me/received-applications/{kind}/{id}"            // DELETE 휴지통으로
        const val RECEIVED_RESTORE = "$API/me/received-applications/{kind}/{id}/restore"    // POST 복원
        const val RECEIVED_PURGE = "$API/me/received-applications/{kind}/{id}/permanent"    // DELETE 휴지통에서 영구 삭제
    }

    /** ★ 2026-11-08 무용수 프로필 열람 — profiles.controller.ts · chat(direct room) · me.controller.ts(postings). */
    object Dancers {
        const val PAGE = "$API/dancers/page"                 // GET major·gender·hasVideo·hasAward·cursor·limit
        const val DETAIL = "$API/dancers/{id}"               // GET(공연팀·학원·강사만 — 403)
        const val OFFER = "$API/dancers/{id}/offer"          // POST { callId? } 캐스팅 제안(공연팀)
        const val DIRECT_ROOM = "$API/chat/rooms/direct"     // POST { targetUserId, targetType } → { roomId } · 403 RECRUIT_CHAT_LIMIT
        const val MY_POSTINGS = "$API/me/postings"           // GET → 내 공고(kind=CASTING 만 고른다)
    }

    /** ★ 2026-11-08 개인정보 수정(웹 ProfileEdit) — auth.controller.ts · identity.controller.ts. */
    object Account {
        const val ME = "$API/auth/me"                                   // GET 내 정보 · PATCH { name?, image }
        const val LINK_IDENTITY = "$API/auth/me/identity"               // POST { identityToken } → 갱신된 내 정보
        const val NICE_LINK_START = "$API/identity/nice/link/start"     // POST { returnTo } → { authUrl } (로그인 회원 본인확인)
        const val WITHDRAWAL_INFO = "$API/auth/me/withdrawal-info"      // GET 탈퇴 안내(사유·정리할 내역·삭제 건수 — 서버가 판정)
        const val WITHDRAW = "$API/auth/me/withdraw"                    // POST { reasonCode, reasonText?, agreements, password|confirmText } · 실패 code WITHDRAW_BLOCKED
        const val PROFILE = "$API/auth/me/profile"                      // GET 강사프로필(user.profile) · PATCH { genres } (역할 부여 없음)
        const val PASSWORD = "$API/auth/me/password"                    // PATCH { newPassword }
        const val SUB_TRUST = "$API/me/sub-trust"                       // GET 대타 신뢰도 { points90d, cancels90d, restrictedUntil, history }
        // ★ 2026-12-21 대타 매너 온도 · 서로 평가(sub-rating.controller.ts)
        const val SUB_MANNER_ME = "$API/subs/ratings/me"                                    // GET { manner, pending[], received[], waitingCount }
        const val SUB_RATING = "$API/subs/applications/{applicationId}/rating"             // GET 평가 화면 · POST { mood, goodTags, badTags, paid? }
        const val SUB_RATING_PAID = "$API/subs/applications/{applicationId}/rating/paid"   // POST { paid } 페이 답만(30일 안)
    }

    /** ★ 2026-11-08 경력·자격 확인(웹 CredentialsManage) — credentials.controller.ts · uploads.controller.ts(비공개 서류). */
    object Credentials {
        const val MINE = "$API/me/credentials"                 // GET → { identity:{verified}, unsortedPending, items:[…] }
        const val SUBMIT = "$API/me/credentials/{kind}"        // POST { keys } → 같은 모양
        const val WITHDRAW = "$API/me/credentials/{kind}/withdraw"            // ★ 11-10 POST { reason? } → 같은 모양
        const val WITHDRAW_BY_ID = "$API/me/credentials/{kind}/{id}/withdraw" // ★ 11-10 신청 하나
        const val UPLOAD_DOCUMENT = "$API/uploads/document"    // POST multipart file(이미지·PDF) → { key }
    }

    /** ★ 2026-11-08 상담 채팅(웹 supportChat/SupportChat.js) — support-chat.controller.ts. 응답 모양이 넓어 저장소가 직접 읽는다. */
    object SupportChat {
        const val ELIGIBILITY = "$API/support-chat/eligibility"           // GET { eligible, hasRooms }
        const val SUMMARY = "$API/support-chat/summary"                   // GET { delayNoticeOn, delayNoticeText }
        const val NOTICES = "$API/support-chat/notices"                   // GET 알림 배열
        const val NOTICES_READ_ALL = "$API/support-chat/notices/read-all" // POST
        const val ROOMS = "$API/support-chat/rooms"                       // GET 내 상담 목록 · POST 새 문의 → { room }
        const val MESSAGES = "$API/support-chat/rooms/{id}/messages"      // GET ?after= · POST { content, after } → view { room, menu, messages }
        const val CHOOSE = "$API/support-chat/rooms/{id}/choose"          // POST { nodeId } | { action: BACK|HOME }, after
        const val HANDOFF = "$API/support-chat/rooms/{id}/handoff"        // POST { after }
        const val CLOSE = "$API/support-chat/rooms/{id}/close"            // POST { after }
        const val READ = "$API/support-chat/rooms/{id}/read"              // POST
    }

    /** regions.controller.ts */
    object Regions {
        const val NEAREST = "$API/regions/nearest"           // GET lat·lng → Region | null
        const val LIST = "$API/regions"                      // (b4) GET → [{ code, sido, sigungu, name }] 시군구 전체
        /** ★ 2026-12-03 관심 지역 서버 사본(quote-prefs.controller.ts) — PUT { regionCodes }. 새 레슨 요청 알림이 이 지역도 본다. */
        const val INTEREST = "$API/me/interest-regions"
    }

    /** ★ 2026-11-08 (b4) alerts.controller.ts — 관심 조건 알림(웹 /alerts). */
    object AlertPrefs {
        const val ME = "$API/me/alert-prefs"                 // GET → { regions, fields, genres, targets, types, push } · PATCH 같은 모양
    }

    /** ★ 2026-11-08 (b4) policy-documents.controller.ts — 약관·정책 문서(비로그인). */
    object Policies {
        const val DOC = "$API/policies/{docKey}"                           // GET → { title, version, effectiveDate, body, upcoming, history }
        const val VERSION = "$API/policies/{docKey}/versions/{version}"    // GET → { title, version, effectiveDate, status, changeSummary, body }
    }

    /** ★ 2026-11-08 묶음 2 — 학원 정보 관리(웹 my/AcademyProfile.js). auth.controller.ts(me/academy) · profiles.controller.ts(academies/:id). */
    object AcademyProfile {
        const val ME = "$API/auth/me/academy"              // GET 학원 정보 · PATCH(ACADEMY 활성 유형) 전체 칸
        const val OWNER = "$API/auth/me"                    // GET { id, name } — 대표원장(본인확인 실명) · 내 학원 번호
        const val PUBLIC = "$API/academies/{id}"            // GET 공개 프로필 — 미리보기의 '수업 안내'(lessons)
    }

    /** ★ 2026-11-08 묶음 2 — 캐스팅·공연 자료 업로드(웹 my/CastingMaterials.js) — casting-materials.controller.ts. */
    object CastingMaterial {
        const val LIST = "$API/casting-materials"           // GET ?kind=CASTING|PERFORMANCE → { items } · POST { kind, imageUrls, instagramUrl?, linkUrl? }
        const val ONE = "$API/casting-materials/{id}"       // ★ 11-10 DELETE → { ok, id, keptCreated }(만든 공고·공연은 남는다, 처리 중 409)
    }

    /**
     * ★ 2026-11-08 묶음 3 — 대타공고 수정(subs.controller.ts GET·PATCH :id — 작성자만) ·
     *   커뮤니티 글쓰기/수정(community.controller.ts POST /community/posts · PATCH /community/posts/:id — 본인 글만).
     */
    object Write {
        const val SUB = "$API/subs/{id}"                          // GET 상세(수정 화면 채우기) · PATCH UpdateSubDto(부분)
        const val POSTS = "$API/community/posts"                  // POST { category, title, body, images? }
        const val POST = "$API/community/posts/{id}"              // PATCH { category, title, body, images }
    }

    /**
     * ★ 2026-11-08 홈 [레슨] '레슨을 찾는 회원들' — quotes.controller.ts(로그인 필요, 비회원 공개 목록 API 는 없다).
     *   HOME 은 모든 유형(최근 OPEN 10건 · 1:1 지정 요청 제외), AVAILABLE 은 강사·학원 활동 유형만(20건 페이지).
     */
    object QuoteFeed {
        const val HOME = "$API/quotes/home"                   // GET → [{ id, categoryId, region, answers(days·time·format), createdAt, isDemo, isMine, canRespond }]
        const val HOME_PAGE = "$API/quotes/home/page"         // ★ 2026-11-09 GET categoryId·cursor·limit → { items(HOME 과 같은 칸), hasMore, nextCursor }
        const val AVAILABLE = "$API/quotes/available"         // GET categoryId·page → { items(Quote), hasMore, page, total }
        // ★ 2026-11-26 비회원 공개 목록(토큰 없이) — 응답 모양은 HOME·HOME_PAGE 와 같다(canRespond·isMine 은 늘 false).
        const val PUBLIC_HOME = "$API/public/quotes/home"           // GET → HOME 과 같은 칸 배열
        const val PUBLIC_HOME_PAGE = "$API/public/quotes/home/page" // GET categoryId·cursor·limit → HOME_PAGE 와 같은 { items, hasMore, nextCursor }
    }

    /**
     * ★ 2026-12-18 레슨을 찾는 회원 새 목록 — quotes.controller.ts(available v=2 · req-list.logic.ts) · quote-hides.service.ts.
     *   계약: muyeon-backend docs/plans/req-list-api.md.
     */
    object ReqList {
        const val AVAILABLE = QuoteFeed.AVAILABLE                         // GET v=2·page·필터 → { items(카드 칸), total, hasMore, hiddenCount, sidoCounts … }
        const val QUOTE_HIDE = "$API/me/quote-hides/{quoteId}"            // POST · DELETE → { ok, hidden }
        const val REQUESTER_HIDE = "$API/me/requester-hides/{userId}"     // POST · DELETE → { ok, hidden } · 비회원 요청은 400 GUEST_REQUESTER
    }

    /**
     * ★ 2026-12-05 스타일 탭 — style.controller.ts(관심 토글은 scraps.controller.ts 의 style/posts/:id/scrap → [Scraps.TOGGLE]).
     *   목록·상세·칩 클릭은 로그인 선택, 나머지는 로그인.
     */
    object Style {
        const val POSTS = "$API/style/posts"                                       // GET sort·cursor·limit·authorId·excludeId·scope·brand·keyword(12-05) · POST 글쓰기
        const val POST = "$API/style/posts/{id}"                                   // GET 상세(조회 기록) · PATCH · DELETE
        const val POST_LIKE = "$API/style/posts/{id}/like"                         // POST → { liked, likeCount }
        const val POST_ARCHIVE = "$API/style/posts/{id}/archive"                   // POST 보관 · DELETE 해제 → { ok, archived } (12-05)
        const val LINK_CHECK = "$API/style/link-check"                             // POST { url } → { status: ok|broken|unknown, message? } (12-05)
        const val COMMENTS = "$API/style/posts/{id}/comments"                      // GET cursor·limit · POST { body, parentId?, mentions? } → 댓글(mentions 포함)
        const val REPLIES = "$API/style/posts/{id}/comments/{parentId}/replies"    // GET cursor
        const val COMMENT = "$API/style/comments/{commentId}"                      // PATCH { body, mentions? } → 댓글 · DELETE
        const val MENTION_SEARCH = "$API/style/mention-search"                     // GET q(1글자부터)·postId → { items: [{ id, name, image }] } 최대 20 (12-05 태그, 로그인)
        const val COMMENT_LIKE = "$API/style/comments/{commentId}/like"            // POST → { liked, likeCount }
        const val TAG_CLICK = "$API/style/tags/{tagId}/click"                      // POST → { ok, counted, url }
        const val BRANDS = "$API/style/brands"                                     // GET q(이름 부분 일치, 없으면 전체)·limit(최대 50) → { items: [{ brand, count, logoUrl, logoMine }] } (12-05)
        const val POST_INSIGHTS = "$API/style/posts/{id}/insights"                 // GET 작성자만
        const val MY_INSIGHTS = "$API/style/me/insights"                           // GET
        const val CATEGORIES = "$API/style/categories"                             // GET → { items: [{ code, label }] } (12-05 3차)
        const val SEARCH_POPULAR = "$API/style/search/popular"                     // GET → { baseAt, items: [{ rank, query, change, isNew }] } (12-05 3차)
        const val CHIPS = "$API/style/chips"                                       // GET → { items: [{ chipKey, label, kind, value }], defaultKey } (12-05, 로그인 불필요)
        const val USER = "$API/style/users/{id}"                                   // GET → { user: { id, name, profileImage }, postCount, productCount, isMe, blockedByMe } · 404 = 볼 수 없음 (12-05)
        const val USER_PRODUCTS = "$API/style/users/{id}/products"                 // GET cursor·limit → { items: [{ tagId, postId, brand, brandLogo, name, url, productImage, price, cover }], nextCursor } (12-05)
        const val COMPOSE_OPTIONS = "$API/style/compose-options"                   // GET → { genres: [{ code, label }], styles: [{ code, label }] } (12-06 올리기 흐름)
        const val ME_BODY = "$API/style/me/body"                                   // GET → { heightCm, weightKg, consent } · PUT 같은 몸 (12-06, 로그인)
        const val HAS_NEW = "$API/style/has-new"                                   // GET since(ISO) → { hasNew, latestAt } (12-06 탭 새 글 점, 로그인 선택)
    }

    /** ★ 2026-12-06 쇼핑 카테고리 · 브랜드(shop 모듈, SHOP_CONTRACT.md). 관심은 로그인 필수, 나머지는 로그인 선택. */
    /** ★ 2026-12-06 내 브랜드 상품 관리(SHOP_MANAGE_CONTRACT.md) — 로그인 필수. */
    object ShopManage {
        const val BRANDS = "$API/shop/manage/brands"                 // GET → { items: [{ id, name, nameKo, logoUrl }] }
        const val PRODUCTS = "$API/shop/manage/products"             // GET brandId·status·q·cursor·limit / POST 몸 → { id }
        const val PRODUCT = "$API/shop/manage/products/{id}"         // GET 전체 값 / PUT 전체 바꾸기
        const val STATUS = "$API/shop/manage/products/{id}/status"   // PATCH { status }
        /** ★ 12-07 내 브랜드 정보 — GET → { id, name, nameKo, logoUrl, story, bannerUrl, shopUrl, instagram } / PUT 같은 칸(name 빼고, 빈 값 = 지우기). */
        const val BRAND_PROFILE = "$API/shop/manage/brands/{id}/profile"
    }

    object Shop {
        const val CATEGORIES = "$API/shop/categories"                              // GET → { items: [{ id, name, imageUrl, children }] }
        const val CATEGORY_HOME = "$API/shop/categories/{id}/home"                 // GET → { category, children, brands, popular }
        const val PRODUCTS = "$API/shop/products"                                  // GET 필터·sort·cursor·limit → { items, nextCursor, total }
        const val PRODUCT_COUNT = "$API/shop/products/count"                       // GET 같은 조건 → { total }
        const val PRODUCT = "$API/shop/products/{id}"                              // GET 상세
        const val PRODUCT_SCRAP = "$API/shop/products/{id}/scrap"                  // POST·DELETE → { scrapped, scrapCount }
        const val FILTERS = "$API/shop/filters"                                    // GET category·sub·brand(브랜드 상세) → { sizes, brands, price, colors }
        const val BRANDS = "$API/shop/brands"                                      // GET tab·lang·q·cursor·limit → { items, nextCursor, total }
        const val BRAND_INDEX = "$API/shop/brands/index"                           // GET tab·lang·q → { letters: [{ letter, offset }] }
        const val BRAND = "$API/shop/brands/{id}"                                  // GET 상세
        const val BRAND_PRODUCTS = "$API/shop/brands/{id}/products"                // GET /shop/products 와 같은 필터(브랜드 고정)
        const val BRAND_SCRAP = "$API/shop/brands/{id}/scrap"                      // POST·DELETE → { scrapped, scrapCount }
    }

    /** ★ 2026-12-22 브랜드 혜택(할인 코드) — 로그인 선택(받기만 필수). */
    object ShopBenefit {
        const val MALL_CONTEXT = "$API/shop/mall-context"                          // GET url → { mall, checkout, benefit }
        const val EVENTS = "$API/shop/benefits/{id}/events"                       // POST { kind: COPY|AUTO_COPY, productId?, from? } → 204
        const val CLAIM = "$API/shop/benefits/{id}/claim"                         // POST → { code } · 409 SHOP_BENEFIT_SOLD_OUT
    }

    /**
     * ★ 2026-12-08 포인트 1단계 — points.controller.ts(서버 미배포, 계약 기준). 로그인 필수.
     *   서버 스위치가 꺼져 있으면 세 경로 모두 `enabled: false` 만 준다.
     */
    object Points {
        const val ME = "$API/points/me"           // GET → { enabled, earn, spend, balance, totalEarned, totalSpent, totalExpired, debt, expiringSoon: { amount, date } | null }
        const val HISTORY = "$API/points/history" // GET cursor·limit·type(earn|spend|expire) → { enabled, items: [{ id, amount, reason, balanceAfter, expiresAt, createdAt }], nextCursor: number | null }
        const val RULES = "$API/points/rules"     // GET → { enabled, earn, spend, expiryYears, minBalance, unit, maxRate }
    }

    /** ★ 2026-12-08 포인트 2단계 혜택 — muyeon-backend points 모듈(혜택·참여 동의·받기 · 스타일 글 5초 보기 확인). */
    object Benefits {
        const val LIST = "$API/benefits"                                  // GET → { enabled, earn, spend, balance, events: [{ code, title, subtitle, amount, state, ineligibleReason, claimable, claimBy, todayTotal, dailyCap, total, userCap, endsAt }] }
        const val CONSENT = "$API/benefits/{code}/consent"                // POST → { agreed } · 400 { code: POINT_EVENT_INELIGIBLE, reason } · 404 종료
        const val CLAIM = "$API/benefits/{code}/claim"                    // POST → { claimed, count, budgetOut, balance }
        const val STYLE_VIEW_CONFIRM = "$API/style/posts/{id}/view-confirm" // POST → { status, amount? }
        // ★ 2026-12-16 포인트 2차(points-phase2-plan.md 2절)
        const val ATTENDANCE = "$API/benefits/attendance"                 // POST → { amount, streak, balance }
        const val DRAW = "$API/benefits/draw"                             // POST → { amount, balance }
        const val MISSION_CLAIM = "$API/benefits/missions/{code}/claim"   // POST → { claimed, balance }
        const val SNS_PROOF = "$API/benefits/sns/{code}/proof"            // POST { imageUrl } → { state:'waiting', waitingUntil }
        const val COSTS = "$API/points/costs"                             // GET → { enabled, costs:{ FEATURE: points } }
    }

    /** ★ 2026-12-08 스타일탭 오픈 이벤트(좋아요 10개 → 기프티콘) — muyeon-backend gift-events 모듈. */
    object GiftEvents {
        const val STYLE_OPEN = "$API/gift-events/style-open"                       // GET(JWT) → { code, title, goal, startsAt, endsAt, open, state, ineligibleReason, best: { postId, likes } | null, claim, phoneMasked, popup }
        const val STYLE_OPEN_INFO = "$API/gift-events/style-open/info"             // GET(로그인 없이) → { code, title, goal, startsAt, endsAt, open }
        const val STYLE_OPEN_REQUEST = "$API/gift-events/style-open/request"       // POST → { state:'requested', requestedAt } · 400 GIFT_NOT_REACHED | GIFT_PHONE_REQUIRED | GIFT_EVENT_CLOSED
        const val STYLE_OPEN_POPUP_SEEN = "$API/gift-events/style-open/popup-seen" // POST → { ok:true }
        /** ★ 2026-12-08 친구 초대 이벤트 켜짐(관리자 ON/OFF) — MY '친구 초대' 줄 표시. */
        const val FRIEND_INVITE_INFO = "$API/gift-events/friend-invite/info"       // GET(로그인 없이) → { code, title, goal, startsAt, endsAt, open }
        /** ★ 2026-12-09 스타일 탭 '이벤트' 칩 카드. */
        const val LIST = "$API/gift-events/list"                                   // GET(로그인 없이) → { items:[{ code, title, startsAt, endsAt, state(progress|off|ended), path, imageUrl }] }
    }

    /**
     * ★ 2026-12-14 채팅 예약금 — lesson-deposits.controller.ts. /lesson-deposits 아래 경로는 서버 스위치가 꺼져 있으면 404.
     *   /me/deposit-settlements · /me/payout-account(MyDepositSettlementsController)는 스위치와 상관없이 열려 있다.
     */
    object LessonDeposits {
        const val OPTIONS = "$API/lesson-deposits/options"            // GET roomId → { choices, feeRate, consentRequired, consentDocKey, consentVersion }
        const val CONSENT = "$API/lesson-deposits/consent"            // POST(강사) → { ok, consentRequired, … }
        const val SET = "$API/lesson-deposits"                        // POST(강사) { roomId, amount } · 428 DEPOSIT_CONSENT_REQUIRED
        const val ASK = "$API/lesson-deposits/ask"                    // POST(학생) { roomId } · 429 DEPOSIT_ASK_THROTTLED
        const val ONE = "$API/lesson-deposits/{id}"                   // DELETE(강사) 결제 전 요청 취소
        const val CANCEL = "$API/lesson-deposits/{id}/cancel"         // POST(학생) 결제 뒤 취소 → { ok, refundAmount, status }
        const val SETTLEMENTS = "$API/me/deposit-settlements"         // GET cursor → { items, nextCursor, summary: { pendingTotal, readyTotal, paidTotal, clawbackTotal, thisRound: { cutoffDate, amount } } }
        const val PAYOUT_ACCOUNT = "$API/me/payout-account"           // GET · PUT { bankCode, bankName, accountNumber, holderName } · 503 PAYOUT_KEY_MISSING
    }

    /** ★ 2026-12-09 무용인 친구 초대 — muyeon-backend invites 모듈. */
    object Invites {
        const val ME = "$API/invites/me" // GET(JWT) → { attach, canInvite, code, link, goal, qualified, friends:[...], gift }
    }
}
