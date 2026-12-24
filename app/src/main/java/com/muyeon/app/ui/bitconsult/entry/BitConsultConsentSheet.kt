package com.muyeon.app.ui.bitconsult.entry

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.muyeon.app.ui.bitconsult.common.CapsuleButton
import com.muyeon.app.ui.bitconsult.common.ConsultSheet
import com.muyeon.app.ui.bitconsult.common.ConsultTags
import com.muyeon.app.ui.bitconsult.common.LabeledLine
import com.muyeon.app.ui.bitconsult.model.EntryConsent

/** 처음 상담할 때 한 번 — 무엇을 저장하고 누구에게 보이는지. */
@Composable
fun BitConsultConsentSheet(consent: EntryConsent, starting: Boolean, onAgree: () -> Unit, onDismiss: () -> Unit) {
    ConsultSheet(
        title = consent.title,
        subtitle = consent.body,
        onDismiss = onDismiss,
        footer = {
            CapsuleButton(consent.agree, primary = true, onClick = onAgree, modifier = Modifier.testTag(ConsultTags.AGREE), enabled = !starting)
            CapsuleButton(consent.cancel, primary = false, onClick = onDismiss, enabled = !starting)
        },
    ) { consent.items.forEach { LabeledLine(it) } }
}
