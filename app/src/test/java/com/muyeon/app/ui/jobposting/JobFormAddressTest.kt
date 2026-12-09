package com.muyeon.app.ui.jobposting

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** ★ 2026-12-09 근무지 주소 — 카카오 검색 주소·좌표·나머지 주소 저장·불러오기·표시. */
class JobFormAddressTest {
    @Test fun `신규 - 고른 주소와 좌표, 나머지 주소를 보낸다`() {
        val o = JobForm(title = "t", address = "서울 광진구 자양로 1", addressDetail = " 3층 ", lat = 37.5, lng = 127.1).toJson()
        assertEquals("서울 광진구 자양로 1", o.getString("address"))
        assertEquals("3층", o.getString("addressDetail"))
        assertEquals(37.5, o.getDouble("lat"), 0.0)
        assertEquals(127.1, o.getDouble("lng"), 0.0)
    }

    @Test fun `신규 - 좌표가 없으면(옛 자유 주소) lat·lng 를 빼고 보낸다`() {
        val o = JobForm(title = "t", address = "서울 광진구자양동 대양빌디").toJson()
        assertFalse(o.has("lat")); assertFalse(o.has("lng")); assertFalse(o.has("addressDetail"))
    }

    @Test fun `수정 - 나머지 주소를 지우면 빈 글자를 보낸다`() {
        val o = JobForm(title = "t", address = "a", addressDetail = null).toJson(isEdit = true)
        assertEquals("", o.getString("addressDetail"))
    }

    @Test fun `불러오기 - details 의 주소·좌표·나머지 주소를 읽는다`() {
        val d = JSONObject().put("address", "서울 강남구 테헤란로 1").put("addressDetail", "2층").put("lat", 37.4).put("lng", 127.0)
        val f = JobForm.from(JSONObject().put("title", "t").put("details", d))
        assertEquals("2층", f.addressDetail)
        assertEquals(37.4, f.lat!!, 0.0)
        assertEquals("서울 강남구 테헤란로 1 2층", f.fullAddress())
    }

    @Test fun `불러오기 - 좌표가 null 이면 null, 주소가 없으면 표시도 null`() {
        val d = JSONObject().put("address", "어딘가").put("lat", JSONObject.NULL)
        val f = JobForm.from(JSONObject().put("title", "t").put("details", d))
        assertNull(f.lat); assertNull(f.lng)
        assertEquals("어딘가", f.fullAddress())
        assertNull(JobForm(addressDetail = "3층").fullAddress())
    }
}
