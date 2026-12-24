package com.muyeon.data.repository

import com.muyeon.data.common.safeApiCall
import com.muyeon.domain.common.ApiResult
import com.muyeon.domain.common.CursorPage
import com.muyeon.domain.model.recruit.JobCard
import com.muyeon.domain.model.recruit.JobQuery
import com.muyeon.domain.model.recruit.RecruitCategory
import com.muyeon.domain.model.recruit.SubFilter
import com.muyeon.domain.model.recruit.SubRow
import com.muyeon.domain.model.region.ActiveRegion
import com.muyeon.domain.repository.RecruitRepository
import com.muyeon.network.api.RecruitApi
import com.squareup.moshi.Moshi
import java.time.OffsetDateTime

class RecruitRepositoryImpl(private val api: RecruitApi, private val moshi: Moshi) : RecruitRepository {
    private fun ActiveRegion?.code() = this?.takeIf { it.kind == ActiveRegion.SIGUNGU }?.code
    private fun ActiveRegion?.sido() = this?.takeIf { it.kind == ActiveRegion.SIDO }?.code
    private fun Set<String>.joined() = takeIf { it.isNotEmpty() }?.sorted()?.joinToString(",")

    override suspend fun jobsPage(query: JobQuery, cursor: String?): ApiResult<CursorPage<JobCard>> =
        safeApiCall(moshi) {
            api.jobsPage(null, null, query.filter.careers.joined(), query.filter.salaries.joined(), cursor, PAGE, query.region?.code, query.category)
        }.map { CursorPage(it.items.orEmpty().mapNotNull { d -> d.toDomain() }, it.next) }

    override suspend fun jobCategories(): ApiResult<List<RecruitCategory>> =
        safeApiCall(moshi) { api.jobCategories() }.map { it.items.orEmpty().mapNotNull { d -> d.toDomain() }.distinctBy { c -> c.code } }

    override suspend fun jobsForMe(): ApiResult<List<JobCard>> =
        safeApiCall(moshi) { api.jobsForMe(FOR_ME) }.map { it.mapNotNull { d -> d.toDomain() } }

    override suspend fun jobsPower(): ApiResult<List<JobCard>> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            // 본문 읽기는 네트워크라 IO 에서.
            safeApiCall(moshi) { api.jobsPower() }.map { body -> body.use { parsePower(it.string()) } }
        }

    /** { items:[…] } 또는 […] — 모르는 모양은 빈 줄. */
    private fun parsePower(text: String): List<JobCard> = runCatching {
        val t = text.trim()
        val dtos = if (t.startsWith("[")) {
            moshi.adapter<List<com.muyeon.network.dto.recruit.JobCardDto>>(
                com.squareup.moshi.Types.newParameterizedType(List::class.java, com.muyeon.network.dto.recruit.JobCardDto::class.java),
            ).fromJson(t)
        } else moshi.adapter(com.muyeon.network.dto.recruit.PowerJobsDto::class.java).fromJson(t)?.items
        dtos.orEmpty().mapNotNull { it.toDomain(power = true) }.distinctBy { it.id }
    }.onFailure { android.util.Log.w("RecruitRepo", "jobs/power parse", it) }.getOrDefault(emptyList())

    override suspend fun subs(region: ActiveRegion?, filter: SubFilter): ApiResult<List<SubRow>> {
        val now = System.currentTimeMillis()
        return safeApiCall(moshi) {
            api.subs(region.code(), region.sido(), filter.field, filter.target, filter.salary, filter.scheduleType, filter.minClassCount)
        }.map { list -> list.mapNotNull { d -> d.toDomain(now, ::epochMs) } }
    }

    override suspend fun subPrefill(id: String): ApiResult<com.muyeon.domain.model.recruit.SubPrefill> =
        safeApiCall(moshi) { api.recruitPrefill(id) }.map { it.sub?.toDomain() ?: com.muyeon.domain.model.recruit.SubPrefill(null, null, null, null, null, null, null, null, emptyList()) }

    override suspend fun createSub(draft: com.muyeon.domain.model.recruit.SubDraft): ApiResult<Long> = with(draft) {
        safeApiCall(moshi) {
            api.createSub(com.muyeon.network.dto.recruit.SubCreateBody(title, academy, genre, target, fields, scheduleType, classDate, classTime, classCount,
                region, regionCode, salary, pay, description, career, image, coverDefaultId, status, aiRunId))
        }.map { it.id ?: 0L }
    }

    private fun epochMs(iso: String?): Long? = iso?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }

    private companion object {
        const val PAGE = 30
        const val FOR_ME = 10
    }
}
