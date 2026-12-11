package com.muyeon.app.ui.recruit.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.components.ChipOption
import com.muyeon.app.ui.home.HomeLabels
import com.muyeon.app.ui.lessons.LessonLabels
import com.muyeon.app.ui.recruit.RecruitLabels
import com.muyeon.domain.model.recruit.JobFilter

/** 채용 필터(경력·급여). */
@Composable
fun HireFilterSheet(filter: JobFilter, onApply: (JobFilter) -> Unit, onDismiss: () -> Unit) {
    val careers = RecruitLabels.CAREERS.map { ChipOption(it, LessonLabels.career(it)?.let { r -> stringResource(r) } ?: it) }
    val salaries = RecruitLabels.SALARIES.map { ChipOption(it, HomeLabels.salary(it)?.let { r -> stringResource(r) } ?: it) }
    RecruitFilterSheet(
        listOf(
            FilterGroup("career", stringResource(R.string.recruit_f_career), careers, true),
            FilterGroup("salary", stringResource(R.string.recruit_f_salary), salaries, true),
        ),
        mapOf("career" to filter.careers, "salary" to filter.salaries),
        onApply = { m -> onApply(JobFilter(m["career"].orEmpty(), m["salary"].orEmpty())) },
        onDismiss = onDismiss,
    )
}
