package com.muyeon.app.ui.deposit.payout

import android.content.Context

/**
 * ★ 2026-12-14 정산 계좌 쓰던 내용(나가기 = 그대로 유지). 계좌번호가 들어 있어
 *   따로 된 파일(payout_draft)에 두고 클라우드 백업·기기 이전에서 뺀다(res/xml/backup_rules · data_extraction_rules).
 *   로그아웃하면 지운다(MyViewModel 로그아웃과 같은 자리는 아니고, 계정이 바뀌면 [owner] 가 달라 버린다).
 */
interface PayoutDraftStore {
    fun read(owner: Long?): PayoutForm?
    fun write(owner: Long?, form: PayoutForm?)
}

class PrefsPayoutDraftStore(context: Context) : PayoutDraftStore {
    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override fun read(owner: Long?): PayoutForm? {
        if (prefs.getLong(K_OWNER, -1L) != (owner ?: -1L)) return null
        val f = PayoutForm(prefs.getString(K_BANK, "").orEmpty(), prefs.getString(K_NUMBER, "").orEmpty(), prefs.getString(K_HOLDER, "").orEmpty())
        return f.takeUnless { it.isBlank }
    }

    override fun write(owner: Long?, form: PayoutForm?) {
        prefs.edit().apply {
            if (form == null || form.isBlank) clear()
            else putLong(K_OWNER, owner ?: -1L).putString(K_BANK, form.bankCode).putString(K_NUMBER, form.accountNumber).putString(K_HOLDER, form.holderName)
        }.apply()
    }

    companion object {
        const val FILE = "payout_draft"
        private const val K_OWNER = "owner"
        private const val K_BANK = "bank"
        private const val K_NUMBER = "number"
        private const val K_HOLDER = "holder"
    }
}
