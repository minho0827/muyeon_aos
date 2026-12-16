package com.muyeon.app.ui.benefits

import android.content.Context
import android.net.Uri
import com.muyeon.app.ui.chat.ChatImageCompressor
import com.muyeon.app.ui.common.NativeHttp
import com.muyeon.domain.common.ApiResult

/** ★ 2026-12-16 SNS 인증 스크린샷 — 채팅 사진과 같은 줄이기 → 앱 공용 /uploads/image. */
class ProofImageUploaderImpl(private val context: Context) : ProofImageUploader {
    override suspend fun upload(uri: String): ApiResult<String> {
        val bytes = runCatching { ChatImageCompressor.compress(context, Uri.parse(uri)) }.getOrNull()
            ?: return ApiResult.Error(IllegalStateException("decode"), context.getString(com.muyeon.app.R.string.benefits_sns_read_failed))
        return NativeHttp(context).uploadImage(bytes).fold(
            onSuccess = { ApiResult.Success(it) },
            onFailure = { ApiResult.Error(it, it.message?.takeIf { m -> m.isNotBlank() } ?: context.getString(com.muyeon.app.R.string.benefits_sns_upload_failed)) },
        )
    }
}
