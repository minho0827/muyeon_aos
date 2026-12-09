package com.muyeon.app.ui.common.market

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.common.FormField
import com.muyeon.app.ui.common.FormTextField
import com.muyeon.app.ui.lesson.LocationSearchSheet

/** 나머지 주소(건물명·층·호수) 최대 글자 수 — 서버 addressDetail·academyAddressDetail 과 같은 값. */
const val ADDRESS_DETAIL_MAX = 100

/**
 * ★ 2026-12-09 주소 고르기 칸 — 채용공고 근무지·학원 주소.
 *  주소는 직접 쓰지 않고 카카오 검색(기존 레슨 장소 검색 시트, '직접입력' 줄 없음)으로만 고른다 → 좌표가 같이 온다.
 *  고르기 전에 저장된 자유 주소(옛 앱·웹)는 그대로 보여 주고, 바꾸려면 다시 검색.
 *  건물명·층·호수는 아래 '나머지 주소(선택)' 칸.
 *
 * @param onPick 검색 결과를 고르면 (도로명 주소(없으면 지번), 위도, 경도). 결과 전달은 이 콜백 하나뿐이다.
 */
@Composable
fun AddressPickFields(
    label: String,
    address: String,
    lat: Double?,
    lng: Double?,
    detail: String,
    onPick: (address: String, lat: Double?, lng: Double?) -> Unit,
    onDetailChange: (String) -> Unit,
    name: String = "",
    detailTag: String? = null,
) {
    // 시트 열림은 회전·다크모드 전환에도 유지. 연타해도 같은 값이라 시트는 하나만 뜬다.
    var showSearch by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FormField(label) {
            AddressBlock(name = name, address = address, lat = lat, lng = lng, onSearch = { showSearch = true })
        }
        FormField(stringResource(R.string.address_detail_label)) {
            FormTextField(
                detail, { v -> onDetailChange(v.take(ADDRESS_DETAIL_MAX)) },
                stringResource(R.string.address_detail_ph), max = ADDRESS_DETAIL_MAX, tag = detailTag,
            )
        }
    }
    if (showSearch) {
        LocationSearchSheet(
            initialQuery = address,
            placeholder = stringResource(R.string.address_search_ph),
            allowManual = false,
            onSelect = { p ->
                val picked = p.address?.takeIf { it.isNotBlank() } ?: p.name
                onPick(picked, p.lat, p.lng)
            },
            onDismiss = { showSearch = false },
        )
    }
}
