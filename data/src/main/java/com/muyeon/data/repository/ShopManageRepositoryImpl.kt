package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.data.common.safeUnitCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.ErrorKind
import com.muyeon.domain.common.UserFacingError
import com.muyeon.domain.model.shop.SHOP_MANAGE_LOCKED
import com.muyeon.domain.model.shop.ShopManageBrand
import com.muyeon.domain.model.shop.ShopManageProduct
import com.muyeon.domain.model.shop.ShopManageRow
import com.muyeon.domain.model.shop.ShopManageSaveResult
import com.muyeon.domain.model.shop.ShopManageStatus
import com.muyeon.domain.model.shop.ShopPage
import com.muyeon.domain.repository.ShopManageRepository
import com.muyeon.network.api.ShopManageApi
import com.muyeon.network.dto.shop.ShopManageProductDto
import com.muyeon.network.dto.shop.ShopManageStatusBody
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException

/** ★ 2026-12-06 내 브랜드 상품 관리 저장소. 저장은 검사 오류의 칸 이름(field)까지 읽어 화면에 넘긴다. */
class ShopManageRepositoryImpl(
    private val api: ShopManageApi,
    private val moshi: Moshi,
) : ShopManageRepository {
    override suspend fun brands(): ApiResult<List<ShopManageBrand>> =
        safeApiCall(moshi) { api.brands() }.map { d -> d.items.orEmpty().mapNotNull { it.toDomain() } }

    override suspend fun products(brandId: Long?, status: ShopManageStatus?, q: String?, cursor: String?, limit: Int): ApiResult<ShopPage<ShopManageRow>> =
        safeApiCall(moshi) { api.products(brandId, status?.code, q?.trim()?.takeIf { it.isNotEmpty() }, cursor, limit.coerceIn(1, 40)) }
            .map { p -> ShopPage(p.items.orEmpty().mapNotNull { it.toDomain() }, p.nextCursor?.takeIf { it.isNotBlank() }, p.total ?: 0) }

    override suspend fun product(id: Long): ApiResult<ShopManageProduct> =
        when (val r = safeApiCall(moshi) { api.product(id) }) {
            is ApiResult.Success -> r.data.toDomain()?.let { ApiResult.Success(it) }
                ?: ApiResult.Error(IllegalStateException("bad body"), UserFacingError.server, kind = ErrorKind.SERVER)
            is ApiResult.Error -> r
        }

    override suspend fun save(p: ShopManageProduct): ShopManageSaveResult = try {
        val body = ShopManageProductDto.body(p)
        val res = if (p.id == null) api.create(body) else api.update(p.id!!, body)
        if (res.isSuccessful) {
            val id = res.body()?.id ?: p.id
            if (id != null) ShopManageSaveResult.Saved(id) else ShopManageSaveResult.Failed(UserFacingError.server)
        } else {
            val err = errorOf(res.errorBody()?.string())
            when {
                res.code() == 400 -> ShopManageSaveResult.Invalid(err.field, err.message ?: UserFacingError.server)
                res.code() == 403 && err.code == SHOP_MANAGE_LOCKED -> ShopManageSaveResult.Locked(err.message ?: UserFacingError.server)
                res.code() == 403 -> ShopManageSaveResult.Forbidden(err.message ?: UserFacingError.server)
                else -> ShopManageSaveResult.Failed(err.message?.takeIf { res.code() in 400..499 } ?: UserFacingError.server)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ShopManageSaveResult.Failed(UserFacingError.server)
    }

    override suspend fun setStatus(id: Long, status: ShopManageStatus): ApiResult<Unit> =
        safeUnitCall(moshi) { api.status(id, ShopManageStatusBody(status.code)) }

    private data class Err(val message: String?, val field: String?, val code: String? = null)

    /** `{ statusCode, message(문자열|배열), code, field }` — field 는 검사에 걸린 칸 이름. */
    private fun errorOf(raw: String?): Err = runCatching {
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        val map = moshi.adapter<Map<String, Any?>>(type).fromJson(raw ?: return Err(null, null))
        val msg = when (val m = map?.get("message")) { is String -> m; is List<*> -> m.filterIsInstance<String>().firstOrNull(); else -> null }
        Err(msg?.takeIf { it.isNotBlank() }, (map?.get("field") as? String)?.takeIf { it.isNotBlank() }, map?.get("code") as? String)
    }.getOrDefault(Err(null, null))
}
