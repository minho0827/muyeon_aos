package com.muyeon.app.ui.onboarding

import com.muyeon.app.ui.common.fadeAlpha

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.muyeon.app.theme.customFontFamily
import com.muyeon.app.webview.ActiveRole
import kotlinx.coroutines.launch
import com.muyeon.app.ui.common.MuyeonColors
import com.muyeon.app.ui.quote.QuoteUi
import org.json.JSONObject

/**
 * 회원유형 관리 — iOS `Onboarding/Role/RoleManageView.swift` **1:1 이식**.
 *  계정 1개 = 역할 N개(대표역할 없음). '전환'이 아니라 유형 '관리'.
 *
 * 상호작용 규약(iOS 와 동일 — 임의로 바꾸면 두 앱이 달라진다):
 *  - **탭** = 열린 카드면 활동 유형 전환, 잠긴 카드면 관리 시트
 *  - **길게 누르기** = 관리 시트(추가·인증·해제)
 *  - HOBBY 카드는 활동 유형 `GENERAL` 에 대응한다(코드가 다르므로 매핑 필수)
 *
 * ⚠️ 실제 API 는 **웹 콜백**이 수행한다(`__onRoleManageAdd`/`__onRoleRemove`/
 *   `__onRoleManageVerify`/`__onActiveTypeChanged`). 이 화면은 UI + 낙관적 갱신만 담당한다.
 *   ★ 추가·해제·유형선택은 콜백을 보낸 뒤에도 화면을 닫지 않는다 — 연속으로 조작할 수 있어야 한다.
 *     인증 서류 제출만 예외로, 제출 뒤 이 화면까지 함께 닫는다(OnboardingActivity 참고).
 *
 * @param business 인증(서류 제출 → 관리자 승인) 후에만 부여되는 유형인가.
 *  ★ 2026-10-12 인증 개편 — 학원·공연팀·공간만 서류 인증 대상이다. 강사·무용수는 휴대폰 본인 인증으로
 *    바로 부여되고(서버가 판정, 본인 인증 전이면 웹이 본인확인으로 안내), 전공·경력 서류는 선택 '전문 정보 확인'이다.
 *    iOS `RoleManageView.options` 와 같은 값이어야 한다.
 */
data class RoleOption(val code: String, val emoji: String, val title: String, val business: Boolean)

private fun roleOption(i: com.muyeon.domain.model.member.ActiveTypeInfo) = RoleOption(i.type, i.emoji, i.long, i.documentVerification)

private val ROLE_OPTIONS = listOf(
    // ★ 2026-10-12 강사·무용수는 본인 인증으로 바로 부여(서버 IDENTITY_REQUIRED_ROLES) — 서류 인증 대상 아님(iOS 와 같은 값).
    //  ★ 2026-11-16 그림 글자·이름·서류 인증 여부는 유형 정보 표(com.muyeon.domain.model.member.ActiveTypeInfos)에서 읽는다.
    roleOption(com.muyeon.domain.model.member.ActiveTypeInfos.TEACHER),
    roleOption(com.muyeon.domain.model.member.ActiveTypeInfos.DANCER),
    roleOption(com.muyeon.domain.model.member.ActiveTypeInfos.ACADEMY),
    roleOption(com.muyeon.domain.model.member.ActiveTypeInfos.TEAM),
    // 공간보유자 유형은 회원 기반 확대 후 이 위치에서 재오픈한다(iOS `RoleManageView.options` 와 같다 — 2026-11-04 AOS 에만 남아 있던 것 제거).
    RoleOption("HOBBY", "✨", "일반회원", false),
)

// iOS 와 동일 수치 — 곡선 패널이 히어로 이미지를 파고드는 깊이/단차.
private val HERO_HEIGHT = 430.dp
private val PANEL_OVERLAP = 140.dp
private val CURVE_DEPTH = 42.dp

/** 웹이 브릿지로 전달하는 역할 데이터. */
data class RoleManagePayload(
    val granted: Set<String>,
    val status: Map<String, String>,
    val activeType: String,
    /** 역할 → 이미 제출한 서류 URL. 재제출 화면에서 미리보기로 다시 채워 준다. */
    val documents: Map<String, List<String>> = emptyMap(),
) {
    companion object {
        /**
         * @param json 웹 `data.roles` — `{"held":[...],"roles":[{role,granted,status,documents}]}` **문자열**
         * @param activeType `data.activeType` — roles JSON 안이 아니라 바깥 평평한 키로 온다
         *
         * 서버가 함께 주는 `needsVerification` 은 읽지 않는다 — 인증 대상을 '추가'만 할 수 있고
         *   해제하지는 못하는데, 일반회원을 뺀 모든 유형이 이미 ROLE_OPTIONS 에서 인증 대상이라
         *   합치면 결과가 같다. (iOS 는 서버가 새 유형을 늘릴 때를 대비해 합집합을 취한다)
         *
         * ★ 예전엔 data 객체 전체를 넘겨받아 여기서 held/roles 를 찾다 실패했다.
         *   그러면 보유·인증상태가 통째로 비어 사업 역할이 전부 자물쇠로 보인다(2026-08-13 수정).
         */
        fun parse(json: String?, activeType: String = "GENERAL"): RoleManagePayload {
            if (json.isNullOrEmpty()) return RoleManagePayload(emptySet(), emptyMap(), activeType)
            return runCatching {
                val o = JSONObject(json)
                val granted = mutableSetOf<String>()
                val status = mutableMapOf<String, String>()
                val documents = mutableMapOf<String, List<String>>()
                o.optJSONArray("held")?.let { arr -> (0 until arr.length()).forEach { granted.add(arr.optString(it)) } }
                // ★ 11-04 닫아 둔 공간보유자 유형은 보유·전환 목록에서 뺀다(iOS derive 와 같다).
                o.optJSONArray("roles")?.let { arr ->
                    (0 until arr.length()).forEach { i ->
                        val r = arr.optJSONObject(i) ?: return@forEach
                        val code = r.optString("role")
                        if (r.optBoolean("granted", false)) granted.add(code)
                        r.optString("status").takeIf { it.isNotEmpty() }?.let { status[code] = it }
                        r.optJSONArray("documents")?.let { da ->
                            val urls = (0 until da.length()).mapNotNull {
                                da.optJSONObject(it)?.optString("url")?.ifEmpty { null }
                            }
                            if (urls.isNotEmpty()) documents[code] = urls
                        }
                    }
                }
                granted.remove("SPACE")
                RoleManagePayload(granted, status, activeType.ifEmpty { "GENERAL" }, documents)
            }.getOrDefault(RoleManagePayload(emptySet(), emptyMap(), activeType))
        }

        /** 서버 응답(GET·POST /me/roles) — activeType 이 본문 안에 있다. 파싱 실패면 null. */
        fun parseServer(json: String?): RoleManagePayload? {
            if (json.isNullOrBlank()) return null
            val o = runCatching { JSONObject(json) }.getOrNull() ?: return null
            if (o.optJSONArray("held") == null) return null
            val active = o.optString("activeType").takeIf { it.isNotBlank() && it != "null" } ?: "GENERAL"
            return parse(json, active)
        }
    }
}

@Composable
fun RoleManageScreen(
    payload: RoleManagePayload,
    heroImageUrl: String?,
    onClose: () -> Unit,
    // ★ 2026-10-19 추가·초기값은 서버로 직접 — 웹 콜백을 나갈 때 보내면 같은 화면에서 '추가 → 전환'이 늘 실패했다.
    loadRoles: suspend () -> RoleManagePayload?,               // GET /me/roles(열 때 서버 값으로 맞춤)
    addRole: suspend (String) -> ActiveRole.AddResult,         // POST /me/roles
    onIdentityRequired: (String) -> Unit,                      // 본인인증 전 → 화면 닫고 웹 본인확인 안내로
    onAddFailed: (String) -> Unit,                             // 그 밖의 추가 실패 안내
    onRemove: (String) -> Unit,       // 해제 → __onRoleRemove
    // 사업 인증 → 인증 화면. 서류를 제출했으면 콜백(true)으로 낙관적 '심사중' 전환(iOS 동일).
    onVerify: (String, (Boolean) -> Unit) -> Unit,
    onSelectActive: (String, (Boolean) -> Unit) -> Unit, // 활동 유형 선택(서버 저장 결과 콜백) → __onActiveTypeChanged
) {
    var granted by remember { mutableStateOf(payload.granted) }
    var status by remember { mutableStateOf(payload.status) }
    var activeSel by remember { mutableStateOf(payload.activeType) }
    var pending by remember { mutableStateOf<RoleOption?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // 강사는 견적 요청을 받는다 — 유형을 막 추가한 지금 알림 허용을 묻는다(iOS RoleManageView 와 같음, 2026-10-25).
    val context = androidx.compose.ui.platform.LocalContext.current
    var askPush by remember { mutableStateOf(false) }

    // 서버 역할 → 화면 상태. 보유하지 않은 활성유형은 일반으로(iOS derive 와 같다).
    fun apply(p: RoleManagePayload) {
        granted = p.granted
        status = p.status
        activeSel = if (p.activeType == "GENERAL" || p.granted.contains(p.activeType)) p.activeType else "GENERAL"
    }
    LaunchedEffect(Unit) { loadRoles()?.let { if (!busy) apply(it) } }

    Box(Modifier.fillMaxSize().background(MuyeonColors.surface)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // 히어로 위에 곡선 패널을 겹친다 — 대비로 굴곡이 보이고 배경 이미지가 크게 남는다.
            Box(Modifier.fillMaxWidth()) {
                HeroHeader(heroImageUrl)
                Column(Modifier.padding(top = HERO_HEIGHT - PANEL_OVERLAP)) {
                    ProfilePanel(
                        granted = granted,
                        status = status,
                        activeSel = activeSel,
                        onTap = { opt ->
                            if (isActiveEligible(opt, granted, status)) {
                                val code = activeCode(opt)
                                if (!busy && code != activeSel) {
                                    val before = activeSel
                                    activeSel = code
                                    busy = true
                                    // 서버 저장이 실패하면 선택 표시를 되돌린다(화면만 바뀌고 실제론 그대로인 상태 방지).
                                    onSelectActive(code) { ok -> if (!ok) activeSel = before; busy = false }
                                }
                            } else {
                                pending = opt
                            }
                        },
                        onLongPress = { pending = it },
                    )
                }
            }
        }

        RoleCloseButton(onClose, Modifier.align(Alignment.TopStart).padding(top = 8.dp, start = 14.dp))

        pending?.let { opt ->
            RoleActionSheet(
                opt = opt,
                isGranted = granted.contains(opt.code),
                st = status[opt.code] ?: "NONE",
                isLastHeld = granted.size <= 1,
                onDismiss = { pending = null },
                onRemoveClick = {
                    granted = granted - opt.code
                    pending = null
                    onRemove(opt.code)
                },
                onAddClick = {
                    val code = opt.code
                    pending = null
                    if (!busy) {
                        val before = activeSel
                        granted = granted + code   // 저장 중 표시 — 실패하면 되돌린다
                        busy = true
                        scope.launch {
                            when (val r = addRole(code)) {
                                is ActiveRole.AddResult.Added -> {
                                    RoleManagePayload.parseServer(r.rolesJson)?.let { apply(it) }
                                    // 추가된 유형으로 바로 전환(종전 웹 __onRoleManageAdd 와 같은 동작). 승인 전 유형은 그대로.
                                    if (granted.contains(code)) {
                                        val target = activeCode(opt)
                                        activeSel = target
                                        onSelectActive(target) { ok ->
                                            if (!ok) activeSel = before
                                            busy = false
                                            if (ok && code == "TEACHER" && com.muyeon.app.utils.PushPrimer.shouldAsk(context)) {
                                                com.muyeon.app.utils.PushPrimer.markAsked(context)
                                                askPush = true
                                            }
                                        }
                                        return@launch
                                    }
                                }
                                ActiveRole.AddResult.IdentityRequired -> {
                                    granted = granted - code
                                    onIdentityRequired(code)
                                }
                                is ActiveRole.AddResult.Failed -> {
                                    granted = granted - code
                                    onAddFailed(r.message)
                                }
                            }
                            busy = false
                        }
                    }
                },
                onVerifyClick = {
                    val code = opt.code
                    pending = null
                    // ★ 심사중 표시는 '서류 제출 완료' 콜백을 받은 뒤에만. 인증 화면을 그냥 닫았는데
                    //   심사중으로 보이면 사용자가 제출한 줄 알고 기다리게 된다.
                    onVerify(code) { submitted -> if (submitted) status = status + (code to "PENDING") }
                },
            )
        }

        if (askPush) {
            NotificationConsentSheet(onFinish = { g ->
                askPush = false
                com.muyeon.app.webview.WebCallbacks.notificationConsent(context, g)
            })
        }
    }
}

// ── 상태 판정 (iOS activeCode / isActiveEligible / isLocked / badge 1:1) ──

/** HOBBY 카드 = 활동 유형 GENERAL(고객). 코드가 달라 매핑하지 않으면 영원히 선택되지 않는다. */
private fun activeCode(opt: RoleOption): String = if (opt.code == "HOBBY") "GENERAL" else opt.code

/** 활동 유형으로 고를 수 있는가 — 일반(항상) / 보유 개인역할 / 승인완료 사업역할. */
private fun isActiveEligible(opt: RoleOption, granted: Set<String>, status: Map<String, String>): Boolean {
    if (opt.code == "HOBBY") return true
    if (!granted.contains(opt.code)) return false
    return !opt.business || status[opt.code] == "APPROVED"
}

/** 잠금 = 사업역할 & 미보유 & 승인 이력 없음. */
private fun isLocked(opt: RoleOption, granted: Set<String>, status: Map<String, String>): Boolean {
    if (!opt.business || granted.contains(opt.code)) return false
    return (status[opt.code] ?: "NONE") != "APPROVED"
}

private fun badge(
    opt: RoleOption, active: Boolean, granted: Set<String>, status: Map<String, String>,
): Pair<String, Color> {
    if (active) return "● 활동중" to MuyeonColors.primary
    if (granted.contains(opt.code)) return "보유" to MuyeonColors.primary
    if (opt.business) return when (status[opt.code]) {
        "PENDING" -> "심사중" to MuyeonColors.primary
        "REJECTED" -> "반려" to MuyeonColors.danger
        "APPROVED" -> "인증완료" to MuyeonColors.textSub
        else -> "인증 필요" to MuyeonColors.textSub
    }
    if (opt.code == "HOBBY") return "" to MuyeonColors.textSub   // 일반(고객)은 미보유 표기 안 함
    return "미보유" to MuyeonColors.tileLocked
}

// ── 구성 뷰 ──

@Composable
private fun HeroHeader(heroImageUrl: String?) {
    Box(
        // ★ 바탕을 항상 어둡게 깐다(iOS AsyncImage 의 default phase = color101116 과 동일).
        //   이미지가 없을 때만이 아니라 **로딩 중·실패에도** 이 색이 보여야 한다.
        //   비워두면 흰 배경이 비쳐 그 위의 흰 문구가 통째로 사라진다.
        Modifier.fillMaxWidth().height(HERO_HEIGHT).background(MuyeonColors.textHead),
        contentAlignment = Alignment.BottomCenter,
    ) {
        QuoteUi.imageUrl(heroImageUrl)?.let {
            AsyncImage(it, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(), placeholder = com.muyeon.app.ui.components.imageLoadingPainter())
        }
        // 하단으로 갈수록 어두워져 흰 문구가 읽힌다.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.5f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.35f),
                ),
            ),
        )
        Text(
            "회원유형을 선택하세요",
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp,
            lineHeight = 18.sp, color = Color.White,
            modifier = Modifier
                // 곡선 정점(중앙) 위 10dp — iOS 와 같은 기준.
                .padding(bottom = CURVE_DEPTH + 10.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.28f))
                .padding(horizontal = 30.dp, vertical = 14.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfilePanel(
    granted: Set<String>,
    status: Map<String, String>,
    activeSel: String,
    onTap: (RoleOption) -> Unit,
    onLongPress: (RoleOption) -> Unit,
) {
    val curve = remember { PanelTopCurveShape(PANEL_OVERLAP, CURVE_DEPTH) }
    Column(
        Modifier.fillMaxWidth()
            .shadow(8.dp, curve, clip = false)
            .background(MuyeonColors.surface, curve),
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp)
                .padding(top = PANEL_OVERLAP - 36.dp),   // 첫 줄이 곡선 모서리에 살짝 걸치도록
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            ROLE_OPTIONS.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { opt ->
                        RoleTile(
                            opt = opt,
                            granted = granted,
                            status = status,
                            active = activeSel == activeCode(opt),
                            modifier = Modifier.weight(1f).combinedClickable(
                                onClick = { onTap(opt) },
                                onLongClick = { onLongPress(opt) },
                            ),
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Text(
            "카드를 탭하면 그 유형으로 활동이 전환돼요(하단 탭·홈이 바뀜).\n" +
                "길게 누르면 추가·인증·해제. 학원·공연팀은 인증을 마치면 추가돼요.",
            fontFamily = customFontFamily, fontSize = 12.sp, lineHeight = 17.sp,
            color = MuyeonColors.textSub, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
                .padding(top = 24.dp, start = 24.dp, end = 24.dp, bottom = 40.dp),
        )
    }
}

@Composable
private fun RoleTile(
    opt: RoleOption,
    granted: Set<String>,
    status: Map<String, String>,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val isGranted = granted.contains(opt.code)
    val locked = isLocked(opt, granted, status)
    val (label, labelColor) = badge(opt, active, granted, status)
    val fill = when {
        active -> MuyeonColors.primary
        isGranted -> MuyeonColors.tileHeld.copy(alpha = 0.6f)
        locked -> MuyeonColors.tileLocked   // 회색으로 감싸 '미오픈'
        else -> MuyeonColors.tileIdle
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(fill)
                .then(
                    if (active || isGranted) {
                        Modifier.border(if (active) 3.dp else 2.dp, MuyeonColors.primary, RoundedCornerShape(18.dp))
                    } else Modifier,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (locked) {
                Icon(Icons.Filled.Lock, "잠김", tint = Color.White, modifier = Modifier.size(26.dp))
            } else {
                Text(opt.emoji, fontSize = 34.sp, lineHeight = 40.sp)
            }
        }
        Text(
            opt.title,
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 17.sp,
            color = if (active) MuyeonColors.primary else MuyeonColors.textHead,
            textAlign = TextAlign.Center, maxLines = 1,
        )
        // 빈 값도 자리를 유지해야 타일 높이가 어긋나지 않는다(iOS 동일).
        Text(
            label.ifEmpty { " " },
            fontFamily = customFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp,
            color = labelColor, modifier = Modifier.height(14.dp),
        )
    }
}

@Composable
private fun RoleCloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(40.dp).clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Close, "닫기", tint = Color.White, modifier = Modifier.size(15.dp))
    }
}

/**
 * 관리 시트 — iOS 커스텀 시트 1:1(Material3 ModalBottomSheet 아님).
 * 딤 40% + 상단 라운드 28 + 드래그 핸들 + 이모지/제목/설명 + 주 액션 + 닫기.
 */
@Composable
private fun RoleActionSheet(
    opt: RoleOption,
    isGranted: Boolean,
    st: String,
    isLastHeld: Boolean,
    onDismiss: () -> Unit,
    onRemoveClick: () -> Unit,
    onAddClick: () -> Unit,
    onVerifyClick: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(shown, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(MuyeonColors.surface)
                    // 시트 본문 탭이 딤(닫기)으로 새지 않도록 흡수.
                    .clickable(enabled = false) {}
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 34.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Spacer(Modifier.height(10.dp))
                Box(Modifier.width(40.dp).height(4.dp).clip(RoundedCornerShape(50))
                    .background(MuyeonColors.tileLocked))
                Text(opt.emoji, fontSize = 40.sp, lineHeight = 46.sp)
                Text(
                    opt.title,
                    fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                    lineHeight = 21.sp, color = MuyeonColors.textHead,
                )
                Text(
                    sheetDesc(opt, isGranted, st),
                    fontFamily = customFontFamily, fontSize = 13.sp, lineHeight = 19.sp,
                    color = MuyeonColors.textSub, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                Spacer(Modifier.height(4.dp))
                when {
                    isGranted && isLastHeld ->
                        RoleCtaButton("기본 유형은 해제할 수 없어요", RoleCtaStyle.GHOST, enabled = false) {}
                    isGranted ->
                        RoleCtaButton("회원유형 해제", RoleCtaStyle.DESTRUCTIVE, onClick = onRemoveClick)
                    !opt.business ->
                        RoleCtaButton("회원유형 추가", onClick = onAddClick)
                    st == "APPROVED" ->
                        RoleCtaButton("회원유형 전환", onClick = onAddClick)
                    else -> RoleCtaButton(
                        if (st == "PENDING" || st == "REJECTED") "서류 다시 제출" else "인증하고 추가",
                        onClick = onVerifyClick,
                    )
                }
                RoleCtaButton("닫기", RoleCtaStyle.GHOST, onClick = onDismiss)
            }
        }
    }
}

private fun sheetDesc(opt: RoleOption, isGranted: Boolean, st: String): String {
    if (isGranted) return "지금 가지고 있는 회원유형이에요."
    // ★ 2026-10-12 강사·무용수 — 본인 인증 회원은 서류 없이 바로 추가(전공·경력 확인은 선택)
    if (opt.code in com.muyeon.domain.usecase.auth.CompleteRoleOnboardingUseCase.IDENTITY_ROLES) return "본인인증을 마쳤다면 서류 없이 바로 추가할 수 있어요. 전공·경력 확인은 나중에 원할 때 신청하면 돼요."
    if (!opt.business) return "바로 추가할 수 있는 회원유형이에요."
    return when (st) {
        "APPROVED" -> "이미 인증을 마쳐서 다시 인증하지 않고 바로 바꿀 수 있어요."
        "PENDING" -> "인증 심사 중이에요. 서류를 다시 제출할 수 있어요."
        "REJECTED" -> "인증이 반려됐어요. 서류를 다시 제출해 주세요."
        // ★ 2026-10-22 학원은 사업자등록번호가 국세청에서 확인되면 바로 승인된다.
        else -> if (opt.code == com.muyeon.domain.model.member.ActiveType.ACADEMY) "사업자등록번호를 넣으면 추가돼요. 개업일자까지 맞으면 바로, 아니면 관리자 확인 후 추가돼요."
            else "서류를 내고 승인을 받으면 추가되는 회원유형이에요."
    }
}

private enum class RoleCtaStyle { PRIMARY, DESTRUCTIVE, GHOST }

/** iOS `RoleCtaButton` 이식 — height 56, radius 28, primary 는 주황 그라데이션. */
@Composable
private fun RoleCtaButton(
    title: String,
    style: RoleCtaStyle = RoleCtaStyle.PRIMARY,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    val fg = when (style) {
        RoleCtaStyle.PRIMARY -> Color.White
        RoleCtaStyle.DESTRUCTIVE -> MuyeonColors.danger
        RoleCtaStyle.GHOST -> MuyeonColors.textSub
    }
    Box(
        Modifier.fillMaxWidth().height(56.dp).fadeAlpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .then(
                when (style) {
                    RoleCtaStyle.PRIMARY -> Modifier.background(
                        Brush.horizontalGradient(listOf(MuyeonColors.primary, MuyeonColors.primaryDeep)),
                    )
                    RoleCtaStyle.DESTRUCTIVE -> Modifier.background(MuyeonColors.danger.copy(alpha = 0.08f))
                    RoleCtaStyle.GHOST -> Modifier.background(MuyeonColors.surface)
                        .border(1.dp, MuyeonColors.border, shape)
                },
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            title,
            fontFamily = customFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp,
            lineHeight = 20.sp, color = fg,
        )
    }
}

/**
 * 프로필 패널의 곡선 상단 — iOS `PanelTopCurve` 이식.
 * 중앙이 위로 볼록(∩). 양쪽 끝은 y=base, 중앙은 base-depth 로 솟는다.
 */
private class PanelTopCurveShape(private val base: Dp, private val depth: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val b = with(density) { base.toPx() }
        val d = with(density) { depth.toPx() }
        val ctrlY = b - d * 4f / 3f   // 중앙 y 가 base-depth 가 되도록 제어점 보정(3차 베지어)
        val p = Path().apply {
            moveTo(0f, b)
            cubicTo(0f, ctrlY, size.width, ctrlY, size.width, b)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(p)
    }
}
