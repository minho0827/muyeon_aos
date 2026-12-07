package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.ErrorKind
import com.muyeon.domain.common.UserFacingError
import com.muyeon.domain.model.shop.ShopBrandProfile
import com.muyeon.domain.model.shop.ShopBrandProfileSaveResult
import com.muyeon.domain.repository.ShopBrandProfileRepository
import com.muyeon.network.api.ShopBrandProfileApi
import com.muyeon.network.dto.shop.ShopBrandProfileBody
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException

/** ★ 2026-12-07 내 브랜드 정보 저장소. 저장은 검사 오류의 칸 이름(field)까지 읽어 화면에 넘긴다(상품 관리 저장과 같은 방식). */
class ShopBrandProfileRepositoryImpl(
    private val api: ShopBrandProfileApi,
    private val moshi: Moshi,
) : ShopBrandProfileRepository {
    override suspend fun profile(brandId: Long): ApiResult<ShopBrandProfile> =
        when (val r = safeApiCall(moshi) { api.profile(brandId) }) {
            is ApiResult.Success -> r.data.toDomain()?.let { ApiResult.Success(it) }
                ?: ApiResult.Error(IllegalStateException("bad body"), UserFacingError.server, kind = ErrorKind.SERVER)
            is ApiResult.Error -> r
        }

    override suspend fun save(p: ShopBrandProfile): ShopBrandProfileSaveResult = try {
        val res = api.update(p.id, ShopBrandProfileBody.of(p))
        if (res.isSuccessful) {
            res.body()?.toDomain()?.let { ShopBrandProfileSaveResult.Saved(it) } ?: ShopBrandProfileSaveResult.Failed(UserFacingError.server)
        } else {
            val err = errorOf(res.errorBody()?.string())
            when (res.code()) {
                400 -> ShopBrandProfileSaveResult.Invalid(err.field, err.message ?: UserFacingError.server)
                403, 404 -> ShopBrandProfileSaveResult.Forbidden(err.message ?: UserFacingError.server)
                else -> ShopBrandProfileSaveResult.Failed(err.message?.takeIf { res.code() in 400..499 } ?: UserFacingError.server)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ShopBrandProfileSaveResult.Failed(UserFacingError.server)
    }

    private data class Err(val message: String?, val field: String?)

    /** `{ statusCode, message(문자열|배열), code, field }` — field 는 검사에 걸린 칸 이름. */
    private fun errorOf(raw: String?): Err = runCatching {
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val map = moshi.adapter<Map<String, Any?>>(type).fromJson(raw ?: return Err(null, null))
        val msg = when (val m = map?.get("message")) { is String -> m; is List<*> -> m.filterIsInstance<String>().firstOrNull(); else -> null }
        Err(msg?.takeIf { it.isNotBlank() }, (map?.get("field") as? String)?.takeIf { it.isNotBlank() })
    }.getOrDefault(Err(null, null))
}
