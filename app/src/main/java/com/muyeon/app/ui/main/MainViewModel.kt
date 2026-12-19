package com.muyeon.app.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.muyeon.domain.common.ActiveTypeStore
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.TokenStore
import com.muyeon.domain.model.member.ActiveType
import com.muyeon.domain.model.member.RoleManageLaunch
import com.muyeon.domain.usecase.member.GetRoleManageLaunchUseCase
import com.muyeon.domain.usecase.member.GetMyRolesUseCase
import com.muyeon.domain.usecase.member.SwitchActiveTypeUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import com.muyeon.app.auth.onAccountChanged

data class MainUiState(
    /** 지금 보이는 앱 탭. 탭바 모드·칸은 여기서 계산한다(MainTab.mode·barItem). */
    val selectedKey: String = MainTab.HOME.key,
    /** ★ 12-09 주소(/style)로 스타일 탭을 열 때마다 +1 — 스타일 화면이 받아 기본 칩([전체])으로(이벤트 상세 [스타일 둘러보기]). */
    val styleDefaultChipTick: Int = 0,
    /** ★ 12-09 바뀔 때마다 스타일 탭에서 올리기 바닥 시트(/style/write?sheet=1). 0 = 요청 없음. */
    val styleUploadTick: Int = 0,
    /** 2계층(구인구직·커뮤니티·공간)에서 ← 를 누르면 돌아갈 1계층 탭(홈·MY). */
    val lastMainKey: String = MainTab.HOME.key,
    val activeType: String = ActiveType.GENERAL,
    val isLoggedIn: Boolean = false,
    /** 고를 수 있는 유형(일반 + 보유). 비회원·조회 전이면 빈 목록. */
    val switchableTypes: List<String> = emptyList(),
    /** 유형 → 동그라미 사진(탭바 MY 칸 — 인스타그램식). 없는 유형은 아이콘. */
    val typeImages: Map<String, String> = emptyMap(),
    /** 서버 유형 저장이 끝날 때마다 +1 — MY 가 머리글·메뉴를 다시 읽는 신호. */
    val typeEpoch: Int = 0,
    /** ★ 12-04 탭을 옮길 때마다 +1 — 옮겨 온 탭이 데이터를 다시 받는 신호(TabSelectedEffect). 상세 복귀에는 그대로. */
    val selectEpoch: Int = 0,
    /** MY 탭 빨간 점(웹 useTypeBadges mine>0). MY 탭 이식 때 채운다. */
    val myDot: Boolean = false,
    /** ★ 2026-11-09 공연 칸 빨간 점 — 마지막으로 본 뒤 공연·캐스팅·무대 소식이 새로 올라왔다. */
    val perfDot: Boolean = false,
    /** ★ 2026-11-16 MY 말풍선을 X 로 닫았다(이번 실행 동안). */
    val myHintDismissed: Boolean = false,
)

/** 화면이 한 번만 처리할 일. */
sealed interface MainEvent {
    data class OpenWebPath(val path: String) : MainEvent
    data class TypeSwitched(val type: String) : MainEvent
    data object TypeSwitchFailed : MainEvent
    /** 유형 편집(회원유형 화면) — 역할 원문·배경 사진을 실어 연다. */
    data class OpenRoleManage(val launch: RoleManageLaunch, val activeType: String) : MainEvent
    data class Message(val text: String) : MainEvent
}

/**
 * 탭 셸 상태 — 탭 고르기 · 탭바 모드 · 유형 시트(웹 ActiveTypeSheet).
 *   ★ 2026-11-08 모든 회원·비회원이 같은 탭(MainTab) — 유형별 서버 탭 목록은 쓰지 않는다.
 */
class MainViewModel(
    private val getMyRoles: GetMyRolesUseCase,
    private val switchActiveType: SwitchActiveTypeUseCase,
    private val getRoleManageLaunch: GetRoleManageLaunchUseCase,
    private val detectRegion: com.muyeon.domain.usecase.region.DetectRegionUseCase,
    private val tokens: TokenStore,
    private val activeTypeStore: ActiveTypeStore,
    private val tabUpdates: com.muyeon.domain.usecase.home.TabUpdatesUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(
        MainUiState(
            activeType = currentType(),
            isLoggedIn = tokens.isLoggedIn,
            myHintDismissed = myTypeHintDismissed,
        ),
    )
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<MainEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<MainEvent> = _events.asSharedFlow()

    /** 탭 위 앱 화면 열기 요청(바깥 NavHost 경로) — 푸시·링크·웹 창에서 온 상세 주소. */
    // ★ 2026-11-08 Channel — 앱을 막 켠 순간(푸시·링크) 화면이 아직 받기 전이면 SharedFlow 는 그냥 버렸다(상세 대신 홈).
    //  Channel 은 받을 때까지 쥐고 있다가 한 번만 넘긴다.
    private val _routes = kotlinx.coroutines.channels.Channel<RouteRequest>(kotlinx.coroutines.channels.Channel.BUFFERED)
    val routes: kotlinx.coroutines.flow.Flow<RouteRequest> = _routes.receiveAsFlow()

    /** [returnToNotifications] — 알림에서 연 상세: 그 화면에서 뒤로 나오면 알림을 보던 자리 그대로 다시 연다. */
    fun openRoute(route: String, returnToNotifications: Boolean = false) { _routes.trySend(RouteRequest(route, returnToNotifications)) }

    data class RouteRequest(val route: String, val returnToNotifications: Boolean = false)

    /** ★ 12-09 주소로 탭을 열 때 — 탭 위에 쌓인 앱 화면(공지 상세 등)을 닫는다(iOS openPath 가 path 를 비우는 것과 같다). */
    private val _toTabs = kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED)
    val toTabs: kotlinx.coroutines.flow.Flow<Unit> = _toTabs.receiveAsFlow()
    fun backToTabs() { _toTabs.trySend(Unit) }

    /** 지금 탭을 다시 눌렀다(키) — 탭 화면이 맨 위로/다음 칩(웹 emitTabReselect). */
    private val _reselect = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val reselect: SharedFlow<String> = _reselect.asSharedFlow()

    init {
        refreshRoles()
        // ★ 2026-11-16 셸 밖 화면(공통 관문·채팅·견적 응답 …)의 유형 전환 요청 — 모두 이 셸의 전환 함수로 바꾼다
        //  (탭바 MY 이름·동그라미·글쓰기 메뉴·전환 토스트가 같이 바뀐다). ShellTypeSwitch 주석.
        viewModelScope.launch {
            com.muyeon.app.ui.common.ShellTypeSwitch.requests.collect { r ->
                when (r) {
                    is com.muyeon.app.ui.common.ShellTypeSwitch.Request.Switch -> r.done.complete(switchToAwait(r.type))
                    com.muyeon.app.ui.common.ShellTypeSwitch.Request.OpenRoleManage -> openRoleManage()
                }
            }
        }
        // ★ 2026-11-09 계정 바뀜(어느 길의 로그아웃·다른 계정 로그인이든) — 앞 계정 유형·동그라미 사진·MY 점을 버리고 새 계정 것으로.
        onAccountChanged { c ->
            _state.update {
                it.copy(isLoggedIn = c.loggedIn, activeType = currentType(), switchableTypes = emptyList(), typeImages = emptyMap(), myDot = false)
            }
            refreshRoles()
        }
    }

    private fun currentType(): String = ActiveType.visible(activeTypeStore.current())

    /** 화면 복귀 — 웹 창에서 로그인·로그아웃·유형 전환을 했을 수 있다. 바뀌었으면 다시 받는다. */
    fun onResume() {
        val type = currentType()
        val loggedIn = tokens.isLoggedIn
        val s = _state.value
        if (type != s.activeType || loggedIn != s.isLoggedIn) {
            // ★ 2026-11-16 다른 길(웹 창 등)에서 유형이 바뀌었다 — 탭 화면도 새로 그리게 typeEpoch 를 올린다.
            _state.update { it.copy(activeType = type, isLoggedIn = loggedIn, switchableTypes = if (loggedIn) it.switchableTypes else emptyList(),
                typeEpoch = if (type != it.activeType) it.typeEpoch + 1 else it.typeEpoch) }
        }
        refreshRoles()
    }

    /** 앱을 켰다·앞으로 돌아왔다(ON_START) — 공연 칸 새 글 점을 다시 본다. 실패면 점 없음. */
    fun onForeground() {
        viewModelScope.launch {
            val dot = tabUpdates.check(onTab = isPerfTab(_state.value.selectedKey))
            _state.update { it.copy(perfDot = dot && !isPerfTab(it.selectedKey)) }
        }
    }

    private fun isPerfTab(key: String) = key == MainTab.PERFORMANCE.key || key == MainTab.CASTING.key

    /** 대표 지역이 아직 없으면 좌표로 정한다(웹 RegionProvider 첫 실행과 같다). */
    fun detectRegionIfNeeded(coords: suspend () -> com.muyeon.domain.model.region.Coordinates?) {
        viewModelScope.launch { detectRegion(coords) }
    }

    private fun refreshRoles() {
        if (!tokens.isLoggedIn) return
        val epoch = com.muyeon.app.auth.accountEpochNow()
        viewModelScope.launch {
            val r = getMyRoles()
            if (r is ApiResult.Success && epoch == com.muyeon.app.auth.accountEpochNow()) {
                // ★ 2026-12-19 보유 유형 · capabilities 는 유형 판정 한 곳(ActiveRole)에 넣는다 — 셸이 따로 들고 있지 않는다.
                com.muyeon.app.webview.ActiveRole.applyRoles(r.data.held, r.data.capabilities)
                val type = ActiveType.visible(r.data.activeType)
                val changed = type != _state.value.activeType
                if (changed) activeTypeStore.save(type)
                _state.update { it.copy(switchableTypes = r.data.switchable, activeType = type, typeImages = r.data.images,
                    typeEpoch = if (changed) it.typeEpoch + 1 else it.typeEpoch) }
            }
        }
    }

    /** 탭 누름. 지금 탭이면 다시 누름 신호. */
    fun onTabTap(key: String) {
        val tab = MainTab.fromKey(key) ?: return
        if (_state.value.selectedKey == key) _reselect.tryEmit(key) else selectTab(tab)
    }

    /** 탭바 칸 누름 — ← 는 1계층의 직전 탭(홈·MY)으로, 나머지는 그 칸의 탭으로. */
    fun onBarItem(item: com.muyeon.app.ui.main.bar.BarItem) {
        val current = MainTab.fromKey(_state.value.selectedKey)
        // ★ 2026-11-09 공연 칸을 다시 누르면 공연 ↔ 캐스팅을 오간다(사용자 요청 — 공연·캐스팅 통합 탭).
        if (item == com.muyeon.app.ui.main.bar.BarItem.PERFORMANCE && (current == MainTab.PERFORMANCE || current == MainTab.CASTING)) {
            selectTab(if (current == MainTab.PERFORMANCE) MainTab.CASTING else MainTab.PERFORMANCE); return
        }
        // 지금 칸을 다시 눌렀다(커뮤니티 안 공연을 보다가 커뮤니티 칸 등) — 그 화면 맨 위로(다시 누름 신호).
        if (current != null && current.barItem == item && item != com.muyeon.app.ui.main.bar.BarItem.BACK) { _reselect.tryEmit(current.key); return }
        val tab = MainTab.forBarItem(item)
        if (tab == null) backToMain() else onTabTap(tab.key)
    }

    /** 2계층에서 1계층으로. 이미 1계층이면 false(뒤로가기 처리를 넘긴다). */
    fun backToMain(): Boolean {
        val s = _state.value
        val tab = MainTab.fromKey(s.selectedKey) ?: return false
        if (tab.mode == com.muyeon.app.ui.main.bar.BarMode.MAIN) return false
        selectTab(MainTab.fromKey(s.lastMainKey) ?: MainTab.HOME)
        return true
    }

    /** MY 에서 로그아웃 — 홈으로(웹 MyHome: logout → /home). */
    fun onLoggedOut() {
        _state.update { it.copy(isLoggedIn = false, activeType = ActiveType.GENERAL, switchableTypes = emptyList(), selectedKey = MainTab.HOME.key, lastMainKey = MainTab.HOME.key) }
    }

    /** ★ 12-09 주소로 스타일 탭 열기 — 탭을 고르고 스타일 화면에 기본 칩 요청(상태로 넘긴다, 전역 신호 아님). */
    fun openStyleDefault() {
        _state.update { it.copy(styleDefaultChipTick = it.styleDefaultChipTick + 1) }
        selectTab(MainTab.STYLE)
    }

    /** ★ 12-09 주소로 스타일 올리기 — 탭을 고르고 스타일 화면에 올리기 시트 요청(상태로 넘긴다). */
    fun openStyleUpload() {
        _state.update { it.copy(styleUploadTick = it.styleUploadTick + 1) }
        selectTab(MainTab.STYLE)
    }

    /** 탭 고르기(다른 화면·링크에서 돌아올 때 포함). 1계층 탭이면 ← 의 돌아갈 곳으로 기억한다. */
    fun selectTab(tab: MainTab) {
        // ★ 2026-11-08 웹 /lessons(전체 메뉴 '레슨 찾기' 등)는 홈의 레슨 쪽으로 — 예전 강사 목록 탭으로 가던 것.
        if (tab == MainTab.LESSONS) {
            com.muyeon.app.ui.home.HomeModeRequests.request(com.muyeon.app.ui.home.HomeMode.LESSONS)
            return selectTab(MainTab.HOME)
        }
        // 공연·캐스팅 칸을 열면 새 글을 본 것으로 — 점을 끈다.
        if (tab == MainTab.PERFORMANCE || tab == MainTab.CASTING) {
            tabUpdates.markSeen()
            _state.update { it.copy(perfDot = false) }
        }
        _state.update {
            it.copy(selectedKey = tab.key, selectEpoch = if (it.selectedKey != tab.key) it.selectEpoch + 1 else it.selectEpoch, lastMainKey = if (tab.mode == com.muyeon.app.ui.main.bar.BarMode.MAIN && tab != MainTab.LESSONS) tab.key else it.lastMainKey)
        }
    }

    /** MY 두 번 누르기 — 다음 유형으로 하나씩 돌아가며 바꾼다(인스타그램 계정 전환처럼, 2026-11-08 사용자 요청). */
    fun onMyDoubleTap() {
        val types = _state.value.switchableTypes
        if (types.size < 2) return
        val i = types.indexOf(_state.value.activeType)
        switchTo(types[(i + 1).mod(types.size)])
    }

    /** 유형 시트에서 고름. "MANAGE" = 유형 편집. */
    fun onTypePicked(type: String) {
        if (type == TYPE_MANAGE) openRoleManage() else switchTo(type)
    }

    private fun openRoleManage() {
        viewModelScope.launch {
            when (val r = getRoleManageLaunch()) {
                is ApiResult.Success -> _events.tryEmit(MainEvent.OpenRoleManage(r.data, _state.value.activeType))
                is ApiResult.Error -> _events.tryEmit(MainEvent.Message(r.message))
            }
        }
    }

    private fun switchTo(type: String) {
        viewModelScope.launch { switchToAwait(type) }
    }

    /** 단일 유형 전환 함수 — 시트·MY 두 번 누르기·공통 관문이 모두 여기를 지난다. 성공이면 true. */
    private suspend fun switchToAwait(type: String): Boolean {
        val target = type.trim().uppercase()
        val before = _state.value.activeType
        // 이미 그 유형이고 저장소(헤더용)도 같으면 할 일이 없다.
        if (target == before && ActiveType.visible(activeTypeStore.current()) == target) return true
        // 탭바 동그라미가 누르는 즉시 움직이게 먼저 바꾸고, 서버가 거절하면 되돌린다.
        _state.update { it.copy(activeType = ActiveType.visible(target)) }
        return when (switchActiveType(target)) {
            is ApiResult.Success -> {
                // 저장소(헤더용 유형)는 서버 저장 뒤에 바뀐다 — MY 가 이 값을 보고 다시 읽도록 한 번 더 알린다.
                _state.update { it.copy(activeType = ActiveType.visible(target), typeEpoch = it.typeEpoch + 1) }
                _events.tryEmit(MainEvent.TypeSwitched(target))
                // 방금 추가한 유형으로 바꾼 경우 — 보유 목록(동그라미·시트)도 새로 받는다.
                if (target !in _state.value.switchableTypes) refreshRoles()
                true
            }
            is ApiResult.Error -> {
                _state.update { it.copy(activeType = before) }
                _events.tryEmit(MainEvent.TypeSwitchFailed)
                false
            }
        }
    }

    /** MY 말풍선 X — 앱을 다시 켤 때까지 숨긴다. */
    fun dismissMyTypeHint() {
        myTypeHintDismissed = true
        _state.update { it.copy(myHintDismissed = true) }
    }

    companion object {
        const val TYPE_MANAGE = "MANAGE"
        /** 프로세스 동안만(앱을 다시 켜면 다시 보인다). */
        @Volatile private var myTypeHintDismissed = false
    }
}
