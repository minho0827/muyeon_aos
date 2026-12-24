package com.muyeon.app.ui.jobposting

import org.junit.Assert.assertEquals
import org.junit.Test

class FieldLabelTest {
    @Test fun 묶음_코드는_한글로() {
        assertEquals("성인 취미반", com.muyeon.app.ui.resume.ResumeOptions.fieldLabel("ADULT_HOBBY"))
        assertEquals("취미반", com.muyeon.app.ui.resume.ResumeOptions.fieldLabel("HOBBY"))
        assertEquals("성인취미", com.muyeon.app.ui.resume.ResumeOptions.fieldLabel("BALLET_ADULT"))
        assertEquals("XYZ_ABC", com.muyeon.app.ui.resume.ResumeOptions.fieldLabel("XYZ_ABC"))
    }
}
