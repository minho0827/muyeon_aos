package com.muyeon.domain.model.recruit

import org.junit.Assert.assertEquals
import org.junit.Test

class RecruitCategoryTest {
    @Test fun 저장하고_다시_읽기() {
        val list = listOf(RecruitCategory("KIDS", "유아"), RecruitCategory("C1", "입시 · 전공"))
        assertEquals(list, RecruitCategory.decode(RecruitCategory.encode(list)))
    }

    @Test fun 빈_값과_깨진_줄은_버린다() {
        assertEquals(emptyList<RecruitCategory>(), RecruitCategory.decode(null))
        assertEquals(listOf(RecruitCategory("A", "가")), RecruitCategory.decode("A\t가\n\nB\t\nA\t또\n깨짐"))
    }
}
