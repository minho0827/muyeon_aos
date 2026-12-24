package com.muyeon.app.ui.postingai.debug

import com.muyeon.app.ui.benefits.debug.PointsStub
import org.json.JSONArray
import org.json.JSONObject

/** ★ 2026-12-24 디버그 전용 가짜 서버 — 공고 AI 쓰기 · 임시저장 공고(채용 602 · 대타 702) · 마감 공고(채용 603) · 공고 삭제. 모르는 길이면 null. */
object PostingAiStub {
    /** 학원 프로필에 주소가 없는 경우. */
    @Volatile var noAddress = false
    /** ok | off | fail(503) | slow */
    @Volatile var mode = "ok"
    val calls: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    private var left = -1
    private var runs = 0

    fun reset(mode: String) { this.mode = mode; calls.clear(); left = -1; runs = 0 }

    fun route(method: String, path: String, query: String, sent: String): Pair<Int, String>? {
        val r = when {
            method == "GET" && (path == "/posting-ai/job" || path == "/posting-ai/sub") -> 200 to info(path.endsWith("job"), query)
            method == "POST" && (path == "/posting-ai/job" || path == "/posting-ai/sub") -> make(path.endsWith("job"))
            method == "POST" && path.startsWith("/posting-ai/runs/") -> 200 to """{"ok":true}"""
            method == "GET" && path == "/auth/me/academy" -> 200 to if (noAddress) """{"academyName":"무용연 발레"}""" else """{"academyName":"무용연 발레","academyAddress":"서울 강남구 테헤란로 1","academyAddressDetail":"3층","academyLat":37.5,"academyLng":127.0}"""
            method == "GET" && path == "/jobs/602" -> 200 to job(602, "DRAFT", "작성 중인 공고")
            method == "GET" && path == "/jobs/603" -> 200 to job(603, "CLOSED", "마감된 공고")
            method == "GET" && path == "/subs/702" -> 200 to """{"id":702,"title":"작성 중인 공고","genre":"발레","status":"DRAFT","region":"","fields":[]}"""
            method == "GET" && path == "/ai-autofill/config" -> 200 to """{"job":{"enabled":true,"used":true,"cost":300},"profile":{"enabled":true,"used":false}}"""
            method == "POST" && path == "/ai-autofill/job" -> if (mode == "fail") 503 to """{"statusCode":503,"message":"AI가 지금 응답하지 않아요."}""" else {
                PointsStub.addBalance(-300)
                200 to """{"draft":{"title":"이미지 발레 강사 모집","genre":"발레","workDays":["월","수"],"workTime":"19:00 ~ 21:00","salary":"W4_5","employment":"PARTTIME","target":"ADULT","fields":["HOBBY"],"academy":"사진발레","address":"서울 강남구","description":"이미지에서 읽은 내용"},"balance":${PointsStub.currentBalance()}}"""
            }
            method == "DELETE" && path.startsWith("/me/postings/") -> 200 to """{"ok":true}"""
            else -> null
        }
        if (r != null) calls += "$method $path $query $sent"
        return r
    }

    private fun info(job: Boolean, query: String): String {
        if (mode == "off") return """{"enabled":false,"cost":0,"groups":[],"bundle":null}"""
        val ballet = "%EB%B0%9C%EB%A0%88" in query || "발레" in query
        fun group(key: String, title: String, base: Int, labels: List<String>) = JSONObject().put("key", key).put("title", title)
            .put("chips", JSONArray(labels.mapIndexed { i, l -> JSONObject().put("id", base + i).put("label", l) }))
        val groups = JSONArray()
            .put(group("person", "이런 분", 100, listOf("밝은 에너지", "책임감 있는 분", "꼼꼼한 지도", "소통이 원활한 분", "시간 약속 잘 지키는 분", "오래 함께할 분", "수업 준비가 꼼꼼한 분", "아이들과 잘 어울리는 분", "차분한 진행")))
            .put(group("lesson", "수업", 200, (if (ballet) listOf("바 워크 중심", "센터 순서", "포인트 수업") else emptyList()) + listOf("기초부터 차근차근", "커리큘럼 자율", "담임제", "작품반", "스트레칭 포함")))
            .put(group("work", "근무", 300, listOf("요일 협의 가능", "하루만도 가능", "시작일 협의", "신규 개설반")))
            .put(group("benefit", "대우", 400, listOf("경력 따라 협의", "주차 가능", "역 가까움")))
        return JSONObject().put("enabled", true).put("cost", if (job) 500 else 300).put("groups", groups).put("bundle", JSONObject.NULL).toString()
    }

    private fun make(job: Boolean): Pair<Int, String> {
        Thread.sleep(if (mode == "slow") 4_000 else 600)
        if (mode == "fail") return 503 to """{"statusCode":503,"code":"AI_FAILED","message":"AI 생성 실패 · 포인트 미차감"}"""
        val cost = if (job) 500L else 300L
        val bal = PointsStub.currentBalance()
        if (left <= 0) {
            if (bal < cost) return 402 to JSONObject().put("statusCode", 402).put("code", "POINT_INSUFFICIENT").put("feature", if (job) "AI_JOB_POSTING" else "AI_SUB_POSTING")
                .put("required", cost).put("balance", bal).put("shortfall", cost - bal).put("message", "포인트 부족").put("quick", JSONArray()).toString()
            PointsStub.addBalance(-cost); left = 1
        } else left -= 1
        runs += 1
        return 200 to JSONObject().put("runId", 900 + runs).put("left", left).put("balance", PointsStub.currentBalance())
            .put("title", if (job) "성인 발레 강사님을 모십니다" else "성인 발레 대타 구합니다")
            .put("text", "안녕하세요. 성인 발레 수업을 맡아 주실 분을 찾습니다.\n\n■ 이런 분을 찾아요\n- 밝은 에너지로 수업하시는 분\n- 시간 약속을 잘 지키시는 분\n\n■ 근무\n- 요일은 협의할 수 있어요\n\n앱 채팅으로 편하게 문의해 주세요. ($runs)").toString()
    }

    private fun job(id: Int, status: String, title: String) = JSONObject().put("id", id).put("title", title).put("genre", "발레").put("job", "강사")
        .put("region", if (status == "DRAFT") "" else "서울 강남구").put("fields", JSONArray().put("HOBBY")).put("status", status).put("description", "저장해 둔 글")
        .put("images", JSONArray().put("file:///android_asset/beet/04.jpg")).put("imageUrl", "file:///android_asset/beet/03.jpg")
        .put("academy", "무용연 발레").put("details", JSONObject().put("deadline", "-").put("address", "서울 강남구 테헤란로 1")).put("time", "09:35 ~ 11:05").toString()
}
