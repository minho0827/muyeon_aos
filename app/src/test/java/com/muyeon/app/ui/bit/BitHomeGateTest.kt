package com.muyeon.app.ui.bit

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ★ 2026-12-15 서버 GPT 키 없음·만료 — home 이 false·실패·시간 초과면 비트 버튼 없음. */
class BitHomeGateTest {
    private class Repo(val home: suspend () -> Boolean) : BitRefineRepository {
        override suspend fun hints(categoryId: String, profile: HintProfile) = BitHintPool.EMPTY
        override suspend fun homeEnabled() = home()
        override suspend fun start(req: RefineStartRequest): BitResult<RefineState> = BitResult.Fail(503, BitErrorCodes.DISABLED, null)
        override suspend fun answer(refineId: Int, questionKey: String, optionIds: List<String>, otherText: String?): BitResult<RefineState> = BitResult.Fail(503, null, null)
        override suspend fun load(refineId: Int): BitResult<RefineState> = BitResult.Fail(503, null, null)
        override suspend fun compose(refineId: Int): BitResult<String> = BitResult.Fail(503, null, null)
        override suspend fun discard(refineId: Int): BitResult<Unit> = BitResult.Fail(503, null, null)
    }

    @Test fun `home true 면 켜짐`() = runTest { assertTrue(Repo { true }.homeEnabledOrFalse()) }

    @Test fun `home enabled=false 면 꺼짐`() = runTest { assertFalse(Repo { false }.homeEnabledOrFalse()) }

    @Test fun `home 호출 예외면 꺼짐`() = runTest { assertFalse(Repo { error("network") }.homeEnabledOrFalse()) }

    @Test fun `home 시간 초과면 꺼짐`() = runTest {
        assertFalse(Repo { delay(BIT_HOME_TIMEOUT_MS + 1_000); true }.homeEnabledOrFalse())
    }

    @Test fun `home JSON - enabled 없거나 깨지면 false`() {
        assertFalse(BitRefineJson.homeEnabled("{}"))
        assertFalse(BitRefineJson.homeEnabled("not json"))
        assertFalse(BitRefineJson.homeEnabled("{\"enabled\":false,\"reason\":\"NO_KEY\"}"))
        assertTrue(BitRefineJson.homeEnabled("{\"enabled\":true}"))
    }
}
