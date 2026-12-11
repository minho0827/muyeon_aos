package com.muyeon.app.ui.recruit.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.muyeon.app.R
import com.muyeon.app.ui.components.EmptyView
import com.muyeon.app.ui.theme.AppColors
import com.muyeon.app.ui.theme.Dimensions

@Composable
fun JobListLoading() = Column(
    Modifier.fillMaxSize().padding(top = Dimensions.emptyTop).testTag("recruit.loading"),
    Arrangement.Top, Alignment.CenterHorizontally,
) { CircularProgressIndicator(color = AppColors.Primary) }

@Composable
fun JobListEmpty(hasCondition: Boolean, onReset: () -> Unit) = LazyColumn(Modifier.fillMaxSize().testTag("recruit.empty")) {
    item {
        EmptyView(
            stringResource(if (hasCondition) R.string.recruit_hire_no_match else R.string.recruit_hire_empty),
            buttonText = stringResource(R.string.recruit_condition_reset).takeIf { hasCondition }, onButton = onReset,
        )
    }
}

@Composable
fun JobListError(message: String, onRetry: () -> Unit) = LazyColumn(Modifier.fillMaxSize().testTag("recruit.error")) {
    item {
        EmptyView(stringResource(R.string.recruit_load_failed), content = message, buttonText = stringResource(R.string.common_retry), onButton = onRetry)
    }
}
