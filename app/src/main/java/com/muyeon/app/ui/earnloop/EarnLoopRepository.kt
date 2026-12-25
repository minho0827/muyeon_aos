package com.muyeon.app.ui.earnloop

import com.muyeon.app.ui.common.NativeHttp
import org.json.JSONObject

/**
 * ★ 2026-12-17 포인트 계속 모으기 A안 — 혜택 화면 안 새 기능의 서버 호출(화면 · ViewModel 은 이 인터페이스만 본다).
 *   기기 시험은 디버그 가짜 서버(EarnLoopStub). 스위치가 꺼진 기능은 서버가 404 · enabled:false.
 */
interface EarnLoopRepository {
    /** [snack] = 가진 간식 가운데 줄 것(간식 주기에서만). [order] = 누를 때마다 다른 번호 — 있으면 하루에 몇 개든, 같은 번호는 한 번만. */
    suspend fun beetAct(action: String, snack: String? = null, order: String? = null): Result<BeetActResult>
    /** ★ 12-25 자라기 — [to] 는 growth.choices 의 to. */
    suspend fun beetEvolve(to: String): Result<BeetGrowResult>
    /** 이름 짓기 — 빈 글이면 모습 이름으로 부른다. */
    suspend fun beetName(name: String): Result<BeetNameResult>
    /** 새 감정 배우기 — [have] 는 화면에 보인 배운 개수(두 번 눌러도 하나만). */
    suspend fun beetLearn(have: Int): Result<BeetLearnResult>
    suspend fun beetDex(): Result<BeetDex>
    suspend fun beetStore(): Result<BeetStore>
    /** ★ 12-26 포인트로 간식 사기 — [price] 는 화면에서 본 값, [order] 는 주문 번호(같은 번호는 한 번만). */
    suspend fun beetBuy(packId: Int, price: Long, order: String): Result<BeetBuyResult>
    /** ★ 12-26 간식 친구 초대 — null = 지금은 초대할 수 없음. */
    suspend fun snackInvites(): Result<SnackInvites?>
    suspend fun pickup(): Result<PickupResult>
    /** [agreeAll] = 알림 모두 켜기(푸시 · 광고 알림 · 모든 알림 종류를 서버가 켠다). */
    suspend fun pickupReminder(on: Boolean, agreeAll: Boolean = false): Result<ReminderResult>
    suspend fun quoteOutcomes(responseIds: List<Int>): Result<Map<Int, QuoteOutcome>>
    /** null = 꺼짐. */
    suspend fun lessonPromo(): Result<LessonPromo?>
    suspend fun promoVisit(code: String, lessonId: Int): Result<String>
}

/** 무용 질문(/dance-qna) — 나중에 커뮤니티 탭으로 옮겨도 그대로 쓰게 혜택과 따로. */
interface DanceQnaRepository {
    suspend fun list(filter: QnaFilter, cursor: String?): Result<QnaPage>
    suspend fun detail(id: Int): Result<QnaDetail>
    suspend fun createQuestion(title: String, body: String, genre: String?): Result<Int>
    suspend fun deleteQuestion(id: Int): Result<Unit>
    suspend fun answer(questionId: Int, body: String): Result<AnswerPosted>
    suspend fun deleteAnswer(id: Int): Result<Unit>
    suspend fun adopt(questionId: Int, answerId: Int): Result<AdoptResult>
    suspend fun report(targetType: String, targetId: Int, reason: String): Result<Boolean>
}

class EarnLoopApi(private val http: NativeHttp) : EarnLoopRepository {
    override suspend fun beetAct(action: String, snack: String?, order: String?) =
        http.call("/benefits/beet/$action", "POST", snack?.let { JSONObject().put("snack", it).put("order", order) }).mapCatching(BeetActResult::parse)
    override suspend fun beetEvolve(to: String) = http.call("/benefits/beet/evolve", "POST", JSONObject().put("to", to)).mapCatching(BeetGrowResult::parse)
    override suspend fun beetName(name: String) = http.call("/benefits/beet/name", "POST", JSONObject().put("name", name)).mapCatching(BeetNameResult::parse)
    override suspend fun beetLearn(have: Int) = http.call("/benefits/beet/learn", "POST", JSONObject().put("have", have)).mapCatching(BeetLearnResult::parse)
    override suspend fun beetStore() = http.get("/benefits/beet/store").mapCatching(BeetStore::parse)
    override suspend fun beetBuy(packId: Int, price: Long, order: String) =
        http.call("/benefits/beet/snacks/buy", "POST", JSONObject().put("packId", packId).put("price", price).put("order", order)).mapCatching(BeetBuyResult::parse)
    override suspend fun snackInvites() = http.get("/snack-invites/me").mapCatching(SnackInvites::parse)
    override suspend fun beetDex() = http.get("/benefits/beet/dex").mapCatching(BeetDex::parse)
    override suspend fun pickup() = http.call("/benefits/pickup", "POST").mapCatching(PickupResult::parse)
    /** 동의 없음 = 응답 consentRequired/needsConsent true · 또는 오류 코드에 CONSENT(→ 실패 대신 consentRequired 로 돌려준다). */
    override suspend fun pickupReminder(on: Boolean, agreeAll: Boolean): Result<ReminderResult> =
        http.call("/benefits/pickup/reminder", "POST", JSONObject().put("on", on).apply { if (agreeAll) put("agreeAll", true) }).mapCatching {
            val o = JSONObject(it)
            val need = o.optBoolean("consentRequired") || o.optBoolean("needsConsent")
            ReminderResult(
                if (need) false else o.optBoolean("reminder", on), need, o.optString("settingsPath").trim().ifBlank { null },
                o.optString("agreedAt").trim().takeIf { a -> a.isNotEmpty() && a != "null" },
            )
        }.recoverCatching { e ->
            if ((e as? com.muyeon.app.ui.common.ApiMessageError)?.code?.uppercase()?.contains("CONSENT") == true) ReminderResult(false, true) else throw e
        }
    override suspend fun quoteOutcomes(responseIds: List<Int>): Result<Map<Int, QuoteOutcome>> {
        val ids = responseIds.filter { it > 0 }.distinct().take(50)
        if (ids.isEmpty()) return Result.success(emptyMap())
        return http.get("/benefits/quote-outcomes?responseIds=" + ids.joinToString(",")).mapCatching(QuoteOutcome::parse)
    }
    override suspend fun lessonPromo() = http.get("/benefits/lesson-promo").mapCatching(LessonPromo::parse)
    override suspend fun promoVisit(code: String, lessonId: Int) =
        http.call("/benefits/lesson-promo/visit", "POST", JSONObject().put("code", code).put("lessonId", lessonId)).mapCatching { JSONObject(it).optString("status") }
}

class DanceQnaApi(private val http: NativeHttp) : DanceQnaRepository {
    override suspend fun list(filter: QnaFilter, cursor: String?) =
        http.get("/dance-qna/questions?filter=${filter.code}&limit=20" + (cursor?.let { "&cursor=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: ""))
            .mapCatching(QnaPage::parse)
    override suspend fun detail(id: Int) = http.get("/dance-qna/questions/$id").mapCatching(QnaDetail::parse)
    override suspend fun createQuestion(title: String, body: String, genre: String?) =
        http.call("/dance-qna/questions", "POST", JSONObject().put("title", title).put("body", body).apply { if (genre != null) put("genre", genre) })
            .mapCatching { JSONObject(it).optInt("id") }
    override suspend fun deleteQuestion(id: Int) = http.call("/dance-qna/questions/$id", "DELETE").map { }
    override suspend fun answer(questionId: Int, body: String) =
        http.call("/dance-qna/questions/$questionId/answers", "POST", JSONObject().put("body", body)).mapCatching {
            val o = JSONObject(it)
            AnswerPosted(o.optInt("id"), o.optBoolean("rewardable", true), if (o.isNull("reason")) null else o.optString("reason").ifBlank { null })
        }
    override suspend fun deleteAnswer(id: Int) = http.call("/dance-qna/answers/$id", "DELETE").map { }
    override suspend fun adopt(questionId: Int, answerId: Int) =
        http.call("/dance-qna/questions/$questionId/adopt", "POST", JSONObject().put("answerId", answerId)).mapCatching {
            val r = JSONObject(it).optJSONObject("reward")
            fun str(k: String) = r?.takeIf { o -> o.has(k) && !o.isNull(k) }?.optString(k)?.trim()?.ifBlank { null }
            AdoptResult(r?.optString("status", "off") ?: "off", r?.optLong("amount") ?: 0, str("note") ?: str("message"))
        }
    override suspend fun report(targetType: String, targetId: Int, reason: String) =
        http.call("/dance-qna/report", "POST", JSONObject().put("targetType", targetType).put("targetId", targetId).put("reason", reason))
            .mapCatching { JSONObject(it).optBoolean("hidden") }
}

/** 아무것도 안 하는 저장소 — 혜택 ViewModel 단위 시험 · 기능 꺼짐 기본값. */
object NoEarnLoop : EarnLoopRepository {
    private fun <T> off(): Result<T> = Result.failure(IllegalStateException("off"))
    override suspend fun beetAct(action: String, snack: String?, order: String?): Result<BeetActResult> = off()
    override suspend fun beetEvolve(to: String): Result<BeetGrowResult> = off()
    override suspend fun beetName(name: String): Result<BeetNameResult> = off()
    override suspend fun beetLearn(have: Int): Result<BeetLearnResult> = off()
    override suspend fun beetStore(): Result<BeetStore> = off()
    override suspend fun beetBuy(packId: Int, price: Long, order: String): Result<BeetBuyResult> = off()
    override suspend fun snackInvites(): Result<SnackInvites?> = off()
    override suspend fun beetDex(): Result<BeetDex> = off()
    override suspend fun pickup(): Result<PickupResult> = off()
    override suspend fun pickupReminder(on: Boolean, agreeAll: Boolean): Result<ReminderResult> = off()
    override suspend fun quoteOutcomes(responseIds: List<Int>): Result<Map<Int, QuoteOutcome>> = Result.success(emptyMap())
    override suspend fun lessonPromo(): Result<LessonPromo?> = Result.success(null)
    override suspend fun promoVisit(code: String, lessonId: Int): Result<String> = Result.success("off")
}
