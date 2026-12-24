package com.muyeon.app.ui.jobposting.form

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.muyeon.app.R
import com.muyeon.app.ui.blocks.BlockEditorColumn
import com.muyeon.app.ui.blocks.BlockEditorController
import com.muyeon.app.ui.common.MuyeonTone
import com.muyeon.app.ui.common.RequiredForm
import com.muyeon.app.ui.common.RequiredHint
import com.muyeon.app.ui.common.market.AddressPickFields
import com.muyeon.app.ui.common.requiredField
import com.muyeon.app.ui.jobposting.JobChips
import com.muyeon.app.ui.jobposting.JobField
import com.muyeon.app.ui.jobposting.JobForm
import com.muyeon.app.ui.jobposting.JobFormOptions
import com.muyeon.app.ui.jobposting.JobYesNo
import com.muyeon.app.ui.quote.RegionPickRow
import com.muyeon.app.ui.resume.ResumeOptions
import com.muyeon.app.ui.subwizard.components.SubTimeField
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.AppTypography

typealias JobEdit = ((JobForm) -> JobForm) -> Unit

private fun List<String>?.flip(v: String): List<String>? = orEmpty().let { if (v in it) it - v else it + v }.ifEmpty { null }

/** 묶음 하나 — 큰 제목 + 칸들. */
@Composable
internal fun JobFormGroup(title: String, trailing: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = AppTypography.Title18, color = AppColors.TextHead, modifier = Modifier.weight(1f))
            trailing?.invoke()
        }
        content()
    }
}

/** 필수 칸 — 빠졌을 때 여기로 스크롤하고 빨간 안내. */
@Composable
private fun Must(required: RequiredForm, key: String, label: String, filled: Boolean, content: @Composable () -> Unit) {
    Column(Modifier.requiredField(required, key, label, filled), verticalArrangement = Arrangement.spacedBy(4.dp)) { content(); RequiredHint(required, key) }
}

@Composable
private fun FieldLabel(text: String, required: Boolean = false) = Row {
    Text(text, style = AppTypography.Body14SemiBold, color = AppColors.TextHead)
    if (required) Text(" *", style = AppTypography.Body14SemiBold, color = AppColors.Primary)
}

/** ① 어떤 강사 — 장르 · 모집 분야 · 수업 대상. */
@Composable
internal fun JobTeacherSection(form: JobForm, required: RequiredForm, edit: JobEdit) = JobFormGroup(stringResource(R.string.job_form_s_teacher)) {
    val genre = stringResource(R.string.job_f_genre); val fields = stringResource(R.string.job_f_fields)
    Must(required, "genre", genre, !form.genre.isNullOrEmpty()) {
        JobChips("$genre *", JobFormOptions.genres.map { it to it }, setOfNotNull(form.genre)) { v -> edit { it.copy(genre = if (it.genre == v) null else v) } }
    }
    Must(required, "fields", fields, !form.fields.isNullOrEmpty()) {
        JobChips("$fields *", ResumeOptions.teachingFields, form.fields.orEmpty().toSet()) { v -> edit { it.copy(fields = it.fields.flip(v)) } }
    }
    JobChips(stringResource(R.string.job_f_target), ResumeOptions.classTargets, setOfNotNull(form.target)) { v -> edit { it.copy(target = if (it.target == v) null else v) } }
}

/** ② 근무 조건 — 학원명 · 주소(필수, 상세 주소는 선택) · 지역 · 요일 · 시간(10분 단위) · 급여 · 고용 형태 · 마감일. */
@Composable
internal fun JobWorkSection(form: JobForm, token: String?, required: RequiredForm, onDeadline: () -> Unit, edit: JobEdit) = JobFormGroup(stringResource(R.string.job_form_s_work)) {
    val academy = stringResource(R.string.job_f_academy); val address = stringResource(R.string.job_address_label)
    Must(required, "academy", academy, !form.academy.isNullOrBlank()) {
        JobField(academy, form.academy.orEmpty(), stringResource(R.string.job_f_academy_hint), required = true) { v -> edit { it.copy(academy = v) } }
    }
    Must(required, "address", address, !form.address.isNullOrBlank()) {
        AddressPickFields(
            label = "$address *", address = form.address.orEmpty(), lat = form.lat, lng = form.lng,
            detail = form.addressDetail.orEmpty(), name = form.academy.orEmpty(),
            onPick = { a, la, ln -> edit { it.copy(address = a, lat = la, lng = ln) } }, onDetailChange = { v -> edit { it.copy(addressDetail = v) } },
        )
    }
    val region = stringResource(R.string.job_f_region)
    Must(required, "region", region, !form.region.isNullOrEmpty()) {
        FieldLabel(region, required = true)
        RegionPickRow(token = token, placeholder = stringResource(R.string.job_f_region_hint), name = form.region.orEmpty()) { name, code -> edit { it.copy(region = name, regionCode = code) } }
    }
    val days = form.days.orEmpty().split("·").filter { it.isNotEmpty() }
    JobChips(stringResource(R.string.job_f_days), JobFormOptions.weekDays.map { it to it }, days.toSet()) { d ->
        val next = if (d in days) days - d else days + d
        edit { it.copy(days = JobFormOptions.weekDays.filter { w -> w in next }.joinToString("·").ifEmpty { null }) }
    }
    Column(Modifier.testTag("job.time"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val (start, end) = timeSides(form.time)
        FieldLabel(stringResource(R.string.job_f_time))
        SubTimeField(start, end, { s -> edit { it.copy(time = timeText(s, end)) } }, { e -> edit { it.copy(time = timeText(start, e)) } })
    }
    JobChips(stringResource(R.string.job_f_salary), JobFormOptions.salaryRanges, setOfNotNull(form.salary)) { v -> edit { it.copy(salary = if (it.salary == v) null else v) } }
    JobChips(stringResource(R.string.job_f_employment), JobFormOptions.employments, setOfNotNull(form.employment)) { v -> edit { it.copy(employment = if (it.employment == v) null else v) } }
    Must(required, "deadline", stringResource(R.string.job_f_deadline), !form.deadline.isNullOrBlank()) {
        DeadlineRow(form.deadline, onPick = onDeadline) { on -> edit { it.copy(deadline = if (on) "-" else null) } }
    }
}

/** ③ 공고 내용 — 제목(자동) · 내용, 오른쪽 [AI로 쓰기]. */
@Composable
internal fun JobContentSection(form: JobForm, required: RequiredForm, editor: BlockEditorController, locked: Boolean, ai: @Composable () -> Unit, edit: JobEdit) =
    JobFormGroup(stringResource(R.string.job_form_s_content), trailing = ai) {
        val title = stringResource(R.string.job_f_title)
        Must(required, "title", title, form.title.isNotBlank()) {
            JobField(title, form.title, stringResource(R.string.job_f_title_hint), required = true) { v -> edit { it.copy(title = v) } }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FieldLabel(stringResource(R.string.job_form_body))
            BlockEditorColumn(editor, form.blocks.orEmpty(), stringResource(R.string.block_job_first), locked = locked, tag = "job.blocks", inset = 0.dp)
        }
    }

/** ⑤ 추가 작성(선택) — 접힘. 채운 칸 수를 보여 준다. */
@Composable
internal fun JobMoreSection(form: JobForm, open: Boolean, onToggle: () -> Unit, edit: JobEdit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MuyeonTone.OR50).clickable(role = Role.Button, onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 14.dp).testTag("job.more"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val n = form.moreCount()
            Text(stringResource(R.string.job_form_s_more), style = AppTypography.Section16, color = AppColors.TextHead)
            Text(
                if (n > 0) stringResource(R.string.job_form_more_count, n) else stringResource(R.string.job_form_more_hint),
                style = AppTypography.Caption12, color = if (n > 0) MuyeonTone.OR700 else AppColors.TextSub,
            )
        }
        Text(stringResource(if (open) R.string.job_form_more_close else R.string.job_form_more_open), style = AppTypography.Body14SemiBold, color = MuyeonTone.OR700)
    }
    if (open) JobMoreFields(form, edit)
}

@Composable
private fun JobMoreFields(form: JobForm, edit: JobEdit) = Column(Modifier.testTag("job.moreFields"), verticalArrangement = Arrangement.spacedBy(18.dp)) {
    JobField(stringResource(R.string.job_f_subway), form.subway.orEmpty(), stringResource(R.string.job_f_subway_hint)) { v -> edit { it.copy(subway = v) } }
    JobField(stringResource(R.string.job_f_headcount), form.headcount?.toString().orEmpty(), stringResource(R.string.job_f_headcount_hint), keyboard = KeyboardType.Number) { v -> edit { it.copy(headcount = v.toIntOrNull()) } }
    JobField(stringResource(R.string.job_f_pay), form.pay.orEmpty(), stringResource(R.string.job_f_pay_hint)) { v -> edit { it.copy(pay = v) } }
    JobChips(stringResource(R.string.job_f_career), JobFormOptions.careerLevels, form.careerLevels.orEmpty().toSet()) { v ->
        // 상관없음(ANY)은 단독 — 고르면 나머지 해제, 다른 경력을 고르면 상관없음 해제.
        edit { f -> f.copy(careerLevels = if (v == "ANY") listOf("ANY").takeIf { "ANY" !in f.careerLevels.orEmpty() } else (f.careerLevels.orEmpty() - "ANY").flip(v)) }
    }
    JobField(stringResource(R.string.job_f_career_text), form.careerText.orEmpty(), stringResource(R.string.job_f_career_text_hint)) { v -> edit { it.copy(careerText = v.ifBlank { null }) } }
    JobField(stringResource(R.string.job_f_apply), form.applyMethod.orEmpty(), stringResource(R.string.job_f_apply_hint)) { v -> edit { it.copy(applyMethod = v.take(APPLY_METHOD_MAX).ifBlank { null }) } }
    JobPreferenceFields(form, edit)
}

/** 원하는 강사 조건 — 웹 JobCreate 와 같은 항목. */
@Composable
private fun JobPreferenceFields(form: JobForm, edit: JobEdit) {
    val p = form.pref
    JobChips(stringResource(R.string.job_p_fields), ResumeOptions.teachingFields, p.fields.orEmpty().toSet()) { v -> edit { it.copy(pref = it.pref.copy(fields = it.pref.fields.flip(v))) } }
    JobYesNo(stringResource(R.string.job_p_arthigh), p.artHigh) { v -> edit { it.copy(pref = it.pref.copy(artHigh = v)) } }
    JobYesNo(stringResource(R.string.job_p_university), p.university) { v -> edit { it.copy(pref = it.pref.copy(university = v)) } }
    JobField(stringResource(R.string.job_p_university_name), p.universityName.orEmpty(), stringResource(R.string.job_p_university_hint)) { v -> edit { it.copy(pref = it.pref.copy(universityName = v.ifBlank { null })) } }
    JobYesNo(stringResource(R.string.job_p_company), p.company) { v -> edit { it.copy(pref = it.pref.copy(company = v)) } }
    JobYesNo(stringResource(R.string.job_p_cert), p.certRequired) { v -> edit { it.copy(pref = it.pref.copy(certRequired = v)) } }
    JobYesNo(stringResource(R.string.job_p_video), p.videoRequired) { v -> edit { it.copy(pref = it.pref.copy(videoRequired = v)) } }
    JobField(stringResource(R.string.job_p_note), p.note.orEmpty(), stringResource(R.string.job_p_note_hint)) { v -> edit { it.copy(pref = it.pref.copy(note = v.ifBlank { null })) } }
}
