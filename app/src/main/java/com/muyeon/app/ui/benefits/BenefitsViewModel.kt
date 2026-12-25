package com.muyeon.app.ui.benefits

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.app.ui.earnloop.beet.grow.BeetCare
import com.muyeon.app.ui.earnloop.beet.grow.BeetGrowHandler
import com.muyeon.app.ui.earnloop.beet.grow.BeetGrowUi
import com.muyeon.app.ui.earnloop.beet.grow.BeetMemory
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetAct
import com.muyeon.app.ui.earnloop.beet.grow.motion.BeetMood
import com.muyeon.app.ui.points.PointsUiState
import com.muyeon.domain.common.ApiResult
import com.muyeon.app.ui.earnloop.BeetActResult
import com.muyeon.domain.model.points.BeetSnacks
import com.muyeon.domain.model.points.BenefitBeet
import com.muyeon.domain.model.points.BenefitConsentResult
import com.muyeon.domain.model.points.BenefitEvent
import com.muyeon.domain.model.points.BenefitMission
import com.muyeon.domain.model.points.BenefitState
import com.muyeon.domain.model.points.BenefitsInfo
import com.muyeon.domain.model.points.MissionState
import com.muyeon.domain.repository.BenefitsRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ★ 2026-12-08 혜택 화면 — GET /benefits 한 번으로 내 포인트 줄 · 이벤트 줄 · 쓰는 곳 줄.
 *   받기: 누르는 동안 막고 → 알림('{n}P 받기 완료' · '이벤트 예산 소진') → 다시 받기(잔액은 응답 값으로 바로 맞춘다).
 *   참여 동의: 시트 → 보내는 동안 막고 → 동의되면 시트 닫고 스타일 탭으로 · 대상 아님이면 까닭 알림.
 *   받은 값은 [BenefitsAccess] 에도 넣는다(스타일 탭 칩·MY 가 같은 값을 본다).
 *
 * ★ 2026-12-16 2차 — 출석 · 뽑기 · 미션 받기 · SNS 인증 사진 · 동전 움직임.
 *   잔액은 응답 값으로 바로 맞추되, 화면 숫자([BenefitsScreenUi.shownBalance])는 동전이 도착한 뒤 오른다.
 *   [goal] (포인트 부족에서 온 모으기) — 잔액이 목표 이상이 되는 순간 한 번 "진행 중이던 ○○로 이동할까요?".
 *   팝업을 이미 띄웠는지는 SavedStateHandle 에 둔다(화면 회전·프로세스 종료 뒤 다시 뜨지 않게).
 */
class BenefitsViewModel(
    private val saved: SavedStateHandle,
    private val repo: BenefitsRepository,
    private val access: BenefitsAccess,
    private val uploader: ProofImageUploader,
    /** ★ 12-17 포인트 계속 모으기 A안(비트 · 줍기) — 단위 시험처럼 안 넘기면 아무것도 안 함. */
    private val earn: com.muyeon.app.ui.earnloop.EarnLoopRepository = com.muyeon.app.ui.earnloop.NoEarnLoop,
    /**
     * ★★ 2026-12-19 지금 유형(유형 판정 한 곳 ActiveRole.type). 혜택 미션은 서버가 지금 유형(X-Active-Type)으로 걸러서 보내므로
     *  유형이 바뀌면 다시 받는다(사용자 결정). 시험에서는 직접 흐름을 넘긴다.
     */
    activeType: kotlinx.coroutines.flow.Flow<String> = com.muyeon.app.webview.ActiveRole.type,
    /** ★ 12-25 비트를 마지막으로 만난 날. */
    memory: BeetMemory = BeetMemory.Brief(),
) : ViewModel() {
    private val _state = MutableStateFlow(BenefitsScreenUi(goal = goalOf(saved)))
    val state: StateFlow<BenefitsScreenUi> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BenefitsEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<BenefitsEvent> = _events.asSharedFlow()

    private var gen = 0
    private var rewardSeq = 0L
    private val feeds = com.muyeon.app.ui.earnloop.beet.BeetOrders()
    /** 미션 [참여]로 다른 화면에 갔다 — 돌아오면(다시 보이면) 조용히 다시 받는다. */
    private var wentOut = false
    private var lastGoAt = Long.MIN_VALUE / 2
    /** 연타 막기 시계(시험에서 바꾼다). */
    internal var clock: () -> Long = { android.os.SystemClock.elapsedRealtime() }

    /** ★ 12-25 비트 키우기(자라기 · 이름 · 감정 · 도감 · 간식). */
    val beetGrow = BeetGrowHandler(viewModelScope, earn, memory, object : BeetGrowHandler.Host {
        override val info get() = _state.value.content.dataOrNullInfo()
        override val ui get() = _state.value.beetGrow
        override val caring get() = _state.value.beetBusy != null
        override fun update(f: (BeetGrowUi) -> BeetGrowUi) = _state.update { it.copy(beetGrow = f(it.beetGrow)) }
        override fun say(res: Int) = toast(BenefitsToast.Res(res))
        override fun say(text: String) = toast(BenefitsToast.Say(text))
        override fun react(act: BeetAct) = _state.update { it.copy(beetAnim = BeetAnim(++rewardSeq, BEET_MOOD, act = act)) }
        override fun feed(snack: String?) = beet(BEET_NUTRIENT, snack)
        override fun openStore() { leftForSns(); _events.tryEmit(BenefitsEvent.OpenBeetStore) }
        override suspend fun reload() = fetch(pull = true)
    })

    init {
        load()
        viewModelScope.launch {
            activeType.distinctUntilChanged().drop(1).collect { onTypeChanged() }
        }
    }

    /**
     * 유형이 바뀌었다 — 받는 중이던 옛 유형 응답은 버리고(gen) 새 유형으로 다시 받는다.
     *  보던 내용이 있으면 그대로 둔 채 바꿔 끼우고(동그라미 없음), 없으면 불러오는 중부터.
     */
    private fun onTypeChanged() {
        val pull = _state.value.content is PointsUiState.Content
        viewModelScope.launch { fetch(pull = pull) }
    }

    /** 처음 · 오류 뒤 [다시 시도]. 받는 중이면 무시. */
    fun load() {
        if (_state.value.refreshing || (_state.value.content is PointsUiState.Loading && gen > 0)) return
        viewModelScope.launch { fetch(pull = false) }
    }

    /** 당겨서 새로 고침 · 다른 화면에서 돌아옴 — 보던 내용은 그대로 두고 다시 받는다. */
    fun refresh() {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            fetch(pull = true)
            _state.update { it.copy(refreshing = false) }
        }
    }

    /** 돌아왔을 때 — 동그라미 없이 조용히 다시 받는다. */
    fun reloadQuietly() {
        if (_state.value.content !is PointsUiState.Content) { load(); return }
        viewModelScope.launch { fetch(pull = true) }
    }

    /** 화면이 다시 보였다(ON_RESUME) — 미션 하러 나갔다 온 경우만 다시 받는다. */
    fun onResumed() {
        if (!wentOut) return
        wentOut = false
        reloadQuietly()
    }

    // ── 1차 이벤트 ──

    fun claim(event: BenefitEvent) {
        val s = _state.value
        if (s.claiming != null || event.state != BenefitState.CLAIM) return
        _state.update { it.copy(claiming = event.code) }
        viewModelScope.launch {
            when (val r = repo.claim(event.code)) {
                is ApiResult.Success -> {
                    val c = r.data
                    if (c.claimed <= 0 && c.budgetOut) toast(BenefitsToast.BudgetOut)
                    if (c.claimed > 0) earned(c.claimed, c.balance, RewardAnchor.event(event.code)) else c.balance?.let(::putBalance)
                    fetch(pull = true)
                }
                is ApiResult.Error -> toast(BenefitsToast.Failed(r.message))
            }
            _state.update { it.copy(claiming = null) }
        }
    }

    fun openConsent(event: BenefitEvent) {
        if (event.state != BenefitState.CONSENT || _state.value.consent != null) return
        _state.update { it.copy(consent = event) }
    }

    fun dismissConsent() {
        if (_state.value.consenting) return
        _state.update { it.copy(consent = null) }
    }

    fun agree() {
        val event = _state.value.consent ?: return
        if (_state.value.consenting) return
        _state.update { it.copy(consenting = true) }
        viewModelScope.launch {
            when (val r = repo.consent(event.code)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(consent = null, consenting = false) }
                    when (val c = r.data) {
                        BenefitConsentResult.Agreed -> {
                            _events.tryEmit(BenefitsEvent.OpenStyle)
                        }
                        is BenefitConsentResult.Ineligible -> toast(BenefitsToast.Ineligible(c.reason))
                        BenefitConsentResult.Closed -> toast(BenefitsToast.Closed)
                    }
                    fetch(pull = true)
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(consenting = false) }
                    toast(BenefitsToast.Failed(r.message))
                }
            }
        }
    }

    // ── 2차: 출석 · 뽑기 · 미션 ──

    /** 출석 — 오늘 이미 했거나 보내는 중이면 무시(연타). */
    fun attend() {
        val s = _state.value
        val a = s.content.dataOrNullInfo()?.attendance ?: return
        if (s.attending || a.checkedToday) return
        _state.update { it.copy(attending = true) }
        viewModelScope.launch {
            when (val r = repo.attendance()) {
                is ApiResult.Success -> {
                    val d = r.data
                    _state.update { st ->
                        st.copy(stampPop = true, content = st.content.mapContent { info ->
                            info.copy(attendance = info.attendance?.let { a -> a.copy(checkedToday = true, streak = d.streak.coerceAtLeast(a.streak)) })
                        })
                    }
                    earned(d.amount, d.balance, RewardAnchor.ATTENDANCE)
                    beetGrow.attended(d.streak)
                    fetch(pull = true)
                }
                is ApiResult.Error -> toast(BenefitsToast.Failed(r.message))
            }
            _state.update { it.copy(attending = false) }
        }
    }

    fun stampShown() { _state.update { it.copy(stampPop = false) } }

    /** 오늘의 포인트 뽑기 — 결과 시트를 연다(숫자 굴림). 동전은 [확인]에서. */
    fun draw() {
        val s = _state.value
        val d = s.content.dataOrNullInfo()?.draw ?: return
        if (s.drawing || d.drawnToday || s.drawSheet != null) return
        _state.update { it.copy(drawing = true) }
        viewModelScope.launch {
            when (val r = repo.draw()) {
                is ApiResult.Success -> _state.update { st ->
                    st.copy(
                        drawSheet = DrawSheetUi(r.data.amount, d.multiplier, r.data.balance),
                        content = st.content.mapContent { info -> info.copy(draw = info.draw?.copy(drawnToday = true, amount = r.data.amount)) },
                    )
                }
                is ApiResult.Error -> toast(BenefitsToast.Failed(r.message))
            }
            _state.update { it.copy(drawing = false) }
        }
    }

    /** 뽑기 시트 [확인] · 닫기 — 동전이 날아간다. */
    fun closeDraw() {
        val sheet = _state.value.drawSheet ?: return
        _state.update { it.copy(drawSheet = null) }
        earned(sheet.amount, sheet.balance, RewardAnchor.DRAW)
        viewModelScope.launch { fetch(pull = true) }
    }

    /** 미션 [받기]. */
    fun claimMission(m: BenefitMission) {
        val s = _state.value
        if (s.missionBusy != null || m.state != MissionState.CLAIM) return
        _state.update { it.copy(missionBusy = m.code) }
        viewModelScope.launch {
            when (val r = repo.claimMission(m.code)) {
                is ApiResult.Success -> {
                    val c = r.data
                    if (c.claimed > 0) {
                        // 받은 줄은 바로 '완료'로(다시 받기 전에 두 번 누르지 않게).
                        _state.update { st -> st.copy(content = st.content.mapContent { info -> info.copy(missions = info.missions.map { if (it.code == m.code) it.copy(state = MissionState.DONE, claimable = 0) else it }) }) }
                        earned(c.claimed, c.balance, RewardAnchor.mission(m.code))
                    } else c.balance?.let(::putBalance)
                    fetch(pull = true)
                }
                is ApiResult.Error -> toast(BenefitsToast.Failed(r.message))
            }
            _state.update { it.copy(missionBusy = null) }
        }
    }

    /** 미션 [참여] → 화면이 이동한다. 돌아오면 [onResumed] 가 다시 받는다. SNS 미션은 인증 시트. */
    fun go(m: BenefitMission): Boolean {
        if (m.state != MissionState.GO) return false
        if (m.isSns) {
            if (_state.value.sns == null) _state.update { it.copy(sns = m) }
            return false
        }
        if (MissionTargets.pathOf(m.go) == null) return false
        // 연타 — 1초 안에 한 번 더 누르면 열지 않는다.
        //  ★ 12-18 예전엔 '다시 보이기 전'까지 막아서, 화면이 안 바뀌는 길(토스트만 · AI 레슨 준비 중)을 누르면 다른 [참여]가 모두 안 눌렸다.
        val now = clock()
        if (now - lastGoAt < GO_LOCK_MS) return false
        lastGoAt = now
        wentOut = true
        return true
    }

    /** SNS 시트의 [팔로우하러 가기] 등 바깥으로 나감. */
    fun leftForSns() { wentOut = true }

    fun dismissSns() {
        if (_state.value.snsUploading) return
        _state.update { it.copy(sns = null, snsPicked = null) }
    }

    /** ★ 12-18 1안 — 캡처를 고르면 같은 시트가 미리 보기로 바뀐다(아직 안 올림). [다시 고르기] 도 여기로. */
    fun pickProof(imageUri: String) {
        val s = _state.value
        if (s.sns == null || s.snsUploading) return
        _state.update { it.copy(snsPicked = imageUri) }
    }

    /** 미리 보기 [확인] → 올리기 → 인증 보내기 → 관리자 확인 중. 실패하면 미리 보기에 그대로 남는다. */
    fun confirmProof() {
        val s = _state.value
        val m = s.sns ?: return
        val uri = s.snsPicked ?: return
        if (s.snsUploading) return
        _state.update { it.copy(snsUploading = true) }
        viewModelScope.launch {
            val url = uploader.upload(uri)
            val r = when (url) {
                is ApiResult.Success -> repo.snsProof(m.code, url.data)
                is ApiResult.Error -> url
            }
            when (r) {
                is ApiResult.Success -> {
                    _state.update { st ->
                        st.copy(sns = null, snsPicked = null, snsUploading = false, content = st.content.mapContent { info ->
                            info.copy(missions = info.missions.map {
                                if (it.code == m.code) it.copy(state = MissionState.WAITING, waitingUntilIso = r.data.waitingUntilIso, rejected = false, rejectedNote = null) else it
                            })
                        })
                    }
                    toast(BenefitsToast.ProofSent)
                    fetch(pull = true)
                }
                is ApiResult.Error -> {
                    _state.update { it.copy(snsUploading = false) }
                    toast(BenefitsToast.Res(com.muyeon.app.R.string.benefits_sns_send_failed))
                }
            }
        }
    }

    // ── ★ 12-17 포인트 계속 모으기 A안: 비트 키우기 · 떨어진 포인트 줍기 ──

    /**
     * 비트 [물 주기] · [영양제] · [수확] — 하나 보내는 동안 다른 버튼도 막는다. 성공하면 그 자리에서 바로 바꾸고 다시 받는다.
     *  ★ 12-26 키우는 비트가 있으면 물 주기는 없고, [snack] 하나를 골라 하루에 몇 개든 준다(누를 때마다 다른 번호 — [BeetOrders]).
     */
    fun beet(action: String, snack: String? = null) {
        val s = _state.value
        val b = s.content.dataOrNullInfo()?.beet ?: return
        if (s.beetBusy != null || s.beetGrow.busy || b.note != null || !beetAllowed(b, action, snack)) return
        _state.update { it.copy(beetBusy = action) }
        viewModelScope.launch {
            val ticket = snack?.let(feeds::of)
            earn.beetAct(action, snack, ticket?.order).onSuccess { r ->
                snack?.let(feeds::heard)
                // 답을 못 들은 간식이 사실은 들어갔다 — 준 것으로 보이고, 숫자는 다시 받는다.
                val before = ticket?.again == true && r.status in GIVEN_BEFORE
                if (r.ok || before) {
                    val after = if (before) b else beetAfter(b, action, snack, r)
                    _state.update { st -> st.copy(beetAnim = beetAnim(b, after, action, snack, r.amount), content = st.content.mapContent { info -> info.copy(beet = after) }) }
                    if (action == BEET_HARVEST && r.amount > 0) beetPaid(b, r)
                } else toast(BenefitsToast.Res(if (b.growth == null) beetStatusText(r.status) else growStatusText(r.status)))
                fetch(pull = true)
            }.onFailure { e -> if (snack != null && ticket != null) feeds.failed(snack, ticket.order, e); toast(BenefitsToast.Failed(e.message.orEmpty())) }
            _state.update { it.copy(beetBusy = null) }
        }
    }

    private fun beetAllowed(b: BenefitBeet, action: String, snack: String?): Boolean {
        val g = b.growth
        return when (action) {
            BEET_WATER -> g == null && !b.wateredToday && !b.canHarvest
            BEET_NUTRIENT -> if (g?.snacks == null) !b.nutrientToday && b.nutrientAvailable && !b.canHarvest else snack != null && !BeetCare.canHarvest(b, g)
            BEET_HARVEST -> if (g == null) b.canHarvest else BeetCare.canHarvest(b, g)
            else -> false
        }
    }

    private fun beetAfter(b: BenefitBeet, action: String, snack: String?, r: BeetActResult): BenefitBeet = if (action == BEET_HARVEST) {
        b.copy(cells = 0, stage = r.stage ?: (b.stage + 1), canHarvest = false, harvestCount = b.harvestCount + 1, weekHarvests = b.weekHarvests + 1)
    } else {
        val water = action == BEET_WATER; val power = b.growth?.snacks?.items?.firstOrNull { it.code == snack }?.power ?: 1
        b.copy(
            cells = r.cells ?: (b.cells + power).coerceAtMost(b.goal), canHarvest = r.canHarvest, wateredToday = b.wateredToday || water, nutrientToday = b.nutrientToday || !water,
            growth = b.growth?.let { g -> g.copy(waters = (g.waters + power).coerceAtMost(g.waterNeed), snacks = g.snacks?.minus(snack)) },
        )
    }

    private fun beetAnim(before: BenefitBeet, after: BenefitBeet, action: String, snack: String?, amount: Long): BeetAnim {
        val cue = if (action == BEET_HARVEST) BeetMood.Cue.HARVEST else BeetMood.Cue.SNACK
        val act = before.growth?.let { g -> BeetMood.pick(cue, BeetCare.learned(g), oneLeft = after.cells != before.cells && after.goal - after.cells == 1) }
        return BeetAnim(++rewardSeq, action, if (action == BEET_HARVEST) amount else 0, act, snack)
    }

    private fun beetPaid(b: BenefitBeet, r: BeetActResult) = if (b.growth == null) earned(r.amount, r.balance, RewardAnchor.BEET)
    else earned(r.amount, r.balance, RewardAnchor.HEARTS, BenefitsToast.Res(com.muyeon.app.R.string.beet_grow_harvested, com.muyeon.app.ui.points.PointsFormat.number(r.amount)))

    /** 비트 움직임이 끝났다. */
    fun beetAnimShown(id: Long) { if (_state.value.beetAnim?.id == id) _state.update { it.copy(beetAnim = null) } }

    /** 떨어진 포인트 [줍기] — 결과 시트를 연다(동전은 [확인]에서). */
    fun pickup() {
        val s = _state.value
        val p = s.content.dataOrNullInfo()?.pickup ?: return
        if (s.pickupBusy || p.pickedToday || s.pickupSheet != null) return
        _state.update { it.copy(pickupBusy = true) }
        viewModelScope.launch {
            earn.pickup().onSuccess { r ->
                _state.update { st ->
                    st.copy(
                        pickupSheet = if (r.already || r.amount <= 0) null
                        else PickupSheetUi(r.amount, r.base ?: r.amount, r.bonus ?: 0, r.tomorrowAmount, r.maxAmount, r.balance),
                        content = st.content.mapContent { info ->
                            info.copy(pickup = info.pickup?.copy(pickedToday = true, todayAmount = r.amount.takeIf { it > 0 } ?: info.pickup!!.todayAmount, tomorrowAmount = r.tomorrowAmount, maxAmount = r.maxAmount, streak = r.streak))
                        },
                    )
                }
                if (r.already) toast(BenefitsToast.Res(com.muyeon.app.R.string.earn_beet_already))
            }.onFailure { toast(BenefitsToast.Failed(it.message.orEmpty())) }
            _state.update { it.copy(pickupBusy = false) }
        }
    }

    /** 줍기 결과 [확인] · 닫기 — 동전이 날아가고, 알림을 아직 안 켰으면 "알림 받기" 줄. */
    fun closePickup() {
        val sheet = _state.value.pickupSheet ?: return
        val reminderOn = _state.value.content.dataOrNullInfo()?.pickup?.reminder == true
        _state.update { it.copy(pickupSheet = null, pickupAsk = !reminderOn) }
        earned(sheet.amount, sheet.balance, RewardAnchor.PICKUP)
        viewModelScope.launch { fetch(pull = true) }
    }

    /** [알림 받기](on) · [직접 올게요](off — 서버에 안 보냄, 줄만 닫음). */
    fun pickupReminder(on: Boolean) {
        if (_state.value.reminderBusy) return
        if (!on) { _state.update { it.copy(pickupAsk = false) }; return }
        _state.update { it.copy(reminderBusy = true) }
        viewModelScope.launch {
            earn.pickupReminder(true).onSuccess { r ->
                // 광고 알림 수신 동의가 없으면 켜지 않고, 같은 자리를 "동의 필요 + [알림 설정]" 으로 바꾼다.
                if (r.consentRequired) _state.update { st ->
                    st.copy(content = st.content.mapContent { info ->
                        info.copy(pickup = info.pickup?.let { p -> p.copy(reminderConsent = false, settingsPath = r.settingsPath ?: p.settingsPath) })
                    })
                }
                else {
                    _state.update { st -> st.copy(pickupAsk = false, content = st.content.mapContent { info -> info.copy(pickup = info.pickup?.copy(reminder = r.reminder)) }) }
                    toast(BenefitsToast.Res(com.muyeon.app.R.string.earn_pickup_remind_set))
                }
            }.onFailure { toast(BenefitsToast.Failed(it.message.orEmpty())) }
            _state.update { it.copy(reminderBusy = false) }
        }
    }

    /**
     * ★ 12-18 [알림 모두 켜기] — 광고 알림 수신 동의가 없을 때. 화면 이동 없이 서버가 푸시 · 광고 알림 · 모든 알림 종류를 켠다.
     *   성공 → 줄 닫기 + "알림 켜짐 · 광고 알림 수신 동의 YYYY.MM.DD"(KST). (안드로이드 13+ 알림 권한 요청은 화면이 먼저 한다.)
     */
    fun pickupAllOn() {
        if (_state.value.reminderBusy) return
        _state.update { it.copy(reminderBusy = true) }
        viewModelScope.launch {
            earn.pickupReminder(on = true, agreeAll = true).onSuccess { r ->
                _state.update { st ->
                    st.copy(pickupAsk = false, content = st.content.mapContent { info ->
                        info.copy(pickup = info.pickup?.copy(reminder = true, reminderConsent = true))
                    })
                }
                toast(BenefitsToast.Res(com.muyeon.app.R.string.earn_pickup_all_on_done, agreedDate(r.agreedAt)))
            }.onFailure { toast(BenefitsToast.Failed(it.message.orEmpty())) }
            _state.update { it.copy(reminderBusy = false) }
        }
    }

    private fun beetStatusText(status: String): Int = when (status) {
        "already" -> com.muyeon.app.R.string.earn_beet_already
        "full" -> com.muyeon.app.R.string.earn_beet_full
        "no_mission" -> com.muyeon.app.R.string.earn_beet_no_mission
        "week_cap" -> com.muyeon.app.R.string.earn_beet_week_cap
        "month_cap" -> com.muyeon.app.R.string.earn_beet_month_cap
        "not_ready" -> com.muyeon.app.R.string.earn_beet_not_ready
        else -> com.muyeon.app.R.string.earn_beet_identity
    }

    /** ★ 12-25 키우는 비트의 말 — 하트 이름으로. */
    private fun growStatusText(status: String): Int = when (status) {
        "no_snack" -> com.muyeon.app.R.string.beet_grow_no_snack
        "full" -> com.muyeon.app.R.string.beet_grow_heart_full
        "week_cap" -> com.muyeon.app.R.string.beet_grow_heart_week
        "month_cap" -> com.muyeon.app.R.string.beet_grow_heart_month
        else -> beetStatusText(status)
    }

    /** 동전이 다 도착했다 — 화면 숫자를 새 잔액으로. 목표를 채웠으면 이어 가기 팝업. */
    fun rewardShown(id: Long) {
        val fly = _state.value.reward ?: return
        if (fly.id != id) return
        _state.update { it.copy(reward = null, shownBalance = fly.target) }
        checkGoal()
    }

    /** 이어 가기 팝업 [나중에] — 다시 띄우지 않는다(혜택 화면에 머문다). */
    fun dismissContinue() { _state.update { it.copy(continuePrompt = false) } }

    private fun earned(amount: Long, balance: Long?, from: String, say: BenefitsToast = BenefitsToast.Claimed(amount)) {
        val now = currentBalance()
        val target = balance ?: (now + amount)
        balance?.let { access.putBalance(it) }
        _state.update { st ->
            st.copy(
                content = st.content.mapContent { it.copy(balance = target) },
                reward = RewardFly(++rewardSeq, amount, from, target),
                shownBalance = st.shownBalance ?: now,
            )
        }
        toast(say)
    }

    private fun putBalance(b: Long) {
        access.putBalance(b)
        _state.update { st -> st.copy(content = st.content.mapContent { it.copy(balance = b) }) }
        if (_state.value.reward == null) _state.update { it.copy(shownBalance = b) }
        checkGoal()
    }

    private fun currentBalance(): Long = _state.value.shownBalance ?: _state.value.content.dataOrNullInfo()?.balance ?: 0

    /** 목표 잔액에 닿았나 — 동전 움직임이 끝난 뒤에만 묻는다(숫자가 오르는 걸 본 뒤). */
    private fun checkGoal() {
        val s = _state.value
        val g = s.goal ?: return
        if (s.reward != null || s.continuePrompt || saved.get<Boolean>(KEY_PROMPTED) == true) return
        val b = s.content.dataOrNullInfo()?.balance ?: return
        if (b >= g.required) {
            saved[KEY_PROMPTED] = true
            _state.update { it.copy(continuePrompt = true) }
        }
    }

    private suspend fun fetch(pull: Boolean) {
        val g = ++gen
        if (!pull) _state.update { it.copy(content = PointsUiState.Loading) }
        val r = repo.benefits()
        if (g != gen) return
        when (r) {
            is ApiResult.Success -> {
                access.put(r.data)
                // 새 숫자를 봤으니 다음에 누르는 간식은 새로 주는 것이다.
                if (_state.value.beetBusy == null) feeds.clear()
                _state.update {
                    it.copy(
                        content = PointsUiState.Content(r.data),
                        // 동전이 날아가는 중이 아니면 화면 숫자도 서버 값으로.
                        shownBalance = if (it.reward == null) r.data.balance else it.shownBalance,
                    )
                }
                checkGoal()
                beetGrow.entered()
            }
            is ApiResult.Error -> _state.update {
                // 당겨서·돌아와서 실패면 보던 내용을 그대로 둔다.
                if (pull && it.content is PointsUiState.Content) it else it.copy(content = PointsUiState.Error(r.message))
            }
        }
    }

    private fun toast(t: BenefitsToast) { _events.tryEmit(BenefitsEvent.Toast(t)) }

    private fun PointsUiState<BenefitsInfo>.dataOrNullInfo(): BenefitsInfo? = (this as? PointsUiState.Content)?.data

    private inline fun PointsUiState<BenefitsInfo>.mapContent(f: (BenefitsInfo) -> BenefitsInfo): PointsUiState<BenefitsInfo> =
        if (this is PointsUiState.Content) PointsUiState.Content(f(data)) else this

    companion object {
        private const val GO_LOCK_MS = 1_000L
        /** 모으기 목표(포인트 부족 시트 → 혜택) — 화면 인자. */
        const val ARG_REQUIRED = "required"
        const val ARG_LABEL = "label"
        private const val KEY_PROMPTED = "benefits.goalPrompted"
        const val BEET_WATER = "water"
        const val BEET_NUTRIENT = "nutrient"
        const val BEET_HARVEST = "harvest"
        /** ★ 12-25 감정만 보여 준다. */
        const val BEET_MOOD = "mood"
        /** 다시 보낸 간식이 이미 들어가 있을 때의 답 — 마지막 하나였으면 no_snack. */
        private val GIVEN_BEFORE = setOf("already", "no_snack")

        fun goalOf(saved: SavedStateHandle): CollectGoal? {
            val req = saved.get<Any>(ARG_REQUIRED)?.toString()?.toLongOrNull() ?: return null
            if (req <= 0) return null
            return CollectGoal(req, saved.get<String>(ARG_LABEL).orEmpty())
        }
    }
}

/** ★ 2026-12-16 SNS 인증 스크린샷 올리기 — 사진 줄이기 + /uploads/image(앱 공용). VM 이 안드로이드를 모르게. */
fun interface ProofImageUploader {
    suspend fun upload(uri: String): ApiResult<String>
}

/** 서버 동의 시각(ISO) → KST "YYYY.MM.DD". 없거나 못 읽으면 오늘(KST). */
internal fun agreedDate(iso: String?): String {
    val kst = java.time.ZoneId.of("Asia/Seoul")
    val day = iso?.let { runCatching { java.time.OffsetDateTime.parse(it).atZoneSameInstant(kst).toLocalDate() }.getOrNull()
        ?: runCatching { java.time.Instant.parse(it).atZone(kst).toLocalDate() }.getOrNull() } ?: java.time.LocalDate.now(kst)
    return day.format(java.time.format.DateTimeFormatter.ofPattern("yyyy.MM.dd"))
}

/** 간식 하나를 쓴 뒤. */
internal operator fun BeetSnacks.minus(code: String?): BeetSnacks {
    val left = items.map { if (it.code == code) it.copy(count = it.count - 1) else it }.filter { it.count > 0 }
    return BeetSnacks(left.sumOf { it.count }, left)
}
