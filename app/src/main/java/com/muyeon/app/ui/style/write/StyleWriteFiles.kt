package com.muyeon.app.ui.style.write

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.muyeon.app.ui.common.UploadImagePreparer
import com.muyeon.domain.common.SessionEvents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * ★ 2026-12-06 스타일 올리기 — 기기 안 파일(사진·쓰던 글 JSON). 모두 cacheDir/style_draft/<계정>/ 아래.
 *   - 시스템 사진 고르기로 받은 사진은 바로 줄여(긴 변 2048, 방향 바로) "src_*.jpg" 로 복사한다(나중에 권한이 사라져도 쓰도록).
 *   - [다음]에서 고른 비율로 가운데를 잘라 "crop_*.jpg" 로. 서버 업로드는 [등록] 뒤 띠(StyleUploader)가 한 장씩.
 *   - [등록]하면 글 폴더를 upload/<시각>/ 로 옮긴다(새 글을 바로 시작해도 올리는 사진이 지워지지 않게).
 *   계정이 바뀌면 그 계정 폴더는 그대로 두고 다른 폴더를 쓴다(로그아웃한 사람의 글이 다음 사람에게 보이지 않게).
 */
class StyleWriteFiles(private val context: Context) {
    /** 쓰던 글 저장·지우기는 한 줄로 차례대로(늦게 시작한 저장이 먼저 끝나 옛 값으로 덮지 않게). 화면이 닫혀도 끝난다. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val serial = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    fun saveLater(d: StyleDraftSnapshot) { serial.launch { saveDraft(d) } }
    fun deleteLater() { serial.launch { deleteDraft() } }

    private fun root() = File(context.cacheDir, "style_draft/" + (SessionEvents.state.value.userKey ?: "guest"))
    private fun draftDir() = File(root(), "draft").apply { mkdirs() }
    private fun draftJson() = File(draftDir(), "draft.json")

    fun hasDraft(): Boolean = runCatching { StyleDraftCodec.decode(draftJson().takeIf { it.exists() }?.readText())?.hasContent == true }.getOrDefault(false)

    suspend fun loadDraft(): StyleDraftSnapshot? = withContext(Dispatchers.IO) {
        val d = StyleDraftCodec.decode(runCatching { draftJson().takeIf { it.exists() }?.readText() }.getOrNull()) ?: return@withContext null
        // cacheDir 는 OS 가 지울 수 있다 — 사라진 사진은 뺀다.
        val picks = d.picks.filter { File(it.path).exists() }
        val keep = d.images.indices.filter { i -> d.images[i].photo.url.let { u -> !isLocalPhoto(u) || File(Uri.parse(u).path.orEmpty()).exists() } }
        d.copy(
            picks = picks,
            selection = d.selection.copy(
                selected = d.selection.selected.filter { id -> picks.any { it.id == id } },
                preview = d.selection.preview?.takeIf { id -> picks.any { it.id == id } } ?: picks.firstOrNull()?.id,
            ),
            images = keep.map { d.images[it] },
            sources = keep.mapNotNull { d.sources.getOrNull(it) },
        ).let { if (it.images.isEmpty() && it.step != StyleWriteStep.PICK) it.copy(step = StyleWriteStep.PICK) else it }
    }

    suspend fun saveDraft(d: StyleDraftSnapshot) = withContext(Dispatchers.IO) {
        runCatching { if (d.hasContent) draftJson().writeText(StyleDraftCodec.encode(d)) else draftJson().delete() }
    }

    /** 쓰던 글 지우기 — JSON 과 사진 파일 모두. */
    suspend fun deleteDraft() = withContext(Dispatchers.IO) { runCatching { draftDir().deleteRecursively() } }

    /** 시스템 고르기 사진 → 줄여서 src_*.jpg. 실패면 null. */
    suspend fun import(uri: Uri, id: String): StylePick? {
        val bytes = UploadImagePreparer.prepare(context, uri) ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val f = File(draftDir(), "src_$id.jpg")
                f.writeBytes(bytes)
                val (w, h) = sizeOf(f)
                StylePick(id, f.absolutePath, w, h)
            }.getOrNull()
        }
    }

    /** 고른 사진을 [ratio] 로 가운데 자르기 → crop_*.jpg. (파일 주소, 폭, 높이) 또는 null. */
    suspend fun crop(pick: StylePick, ratio: StyleRatio): Triple<String, Int, Int>? = withContext(Dispatchers.Default) {
        runCatching {
            val src = BitmapFactory.decodeFile(pick.path) ?: return@runCatching null
            val r = centerCropRect(src.width, src.height, ratio.aspect)
            val out = if (r[2] == src.width && r[3] == src.height) src else Bitmap.createBitmap(src, r[0], r[1], r[2], r[3])
            val f = File(draftDir(), "crop_${pick.id}_${ratio.name.lowercase()}.jpg")
            f.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            val result = Triple(fileUri(f.absolutePath), out.width, out.height)
            if (out !== src) out.recycle()
            src.recycle()
            result
        }.getOrNull()
    }

    /**
     * [등록] — 글 폴더를 upload/<시각>/ 로 옮기고 사진 주소를 새 자리로 바꾼다. 쓰던 글 JSON 은 같이 옮겨진다(다음 [+]에 묻지 않는다).
     *   옮기기에 실패하면 그대로 둔 주소를 돌려준다(올리기는 된다).
     */
    suspend fun detachForUpload(snapshot: StyleDraftSnapshot): Pair<StyleDraftSnapshot, File?> = withContext(Dispatchers.IO) {
        val from = draftDir()
        val to = File(root(), "upload/${System.currentTimeMillis()}")
        val moved = runCatching { to.parentFile?.mkdirs(); from.renameTo(to) }.getOrDefault(false)
        if (!moved) return@withContext snapshot to null
        val fromPath = from.absolutePath
        fun re(u: String) = if (isLocalPhoto(u)) u.replace(fromPath, to.absolutePath) else u
        val s = snapshot.copy(
            images = snapshot.images.map { it.copy(photo = it.photo.copy(url = re(it.photo.url))) },
            picks = snapshot.picks.map { it.copy(path = re(it.path)) },
        )
        runCatching { File(to, "draft.json").writeText(StyleDraftCodec.encode(s)) }
        s to to
    }

    /** 올리기를 그만두거나 실패한 뒤 닫으면 — 지금 쓰던 글이 없을 때만 쓰던 글로 되돌린다(다음 [+]에 이어 쓰기). */
    suspend fun restoreFromUpload(dir: File?) = withContext(Dispatchers.IO) {
        if (dir == null || !dir.exists()) return@withContext
        if (hasDraft()) { dir.deleteRecursively(); return@withContext }
        val target = File(root(), "draft")
        runCatching {
            target.deleteRecursively()
            if (dir.renameTo(target)) {
                val json = File(target, "draft.json")
                StyleDraftCodec.decode(json.readText())?.let { d ->
                    val a = dir.absolutePath
                    val b = target.absolutePath
                    fun re(u: String) = u.replace(a, b)
                    json.writeText(StyleDraftCodec.encode(d.copy(
                        step = StyleWriteStep.COMPOSE,
                        images = d.images.map { it.copy(photo = it.photo.copy(url = re(it.photo.url))) },
                        picks = d.picks.map { it.copy(path = re(it.path)) },
                    )))
                }
            }
        }
    }

    suspend fun deleteUpload(dir: File?) = withContext(Dispatchers.IO) { runCatching { dir?.deleteRecursively() } }

    /** 올릴 바이트 — 기기 사진 주소(file://)면 파일, 아니면 null. */
    suspend fun bytesOf(url: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { File(Uri.parse(url).path ?: return@runCatching null).readBytes() }.getOrNull()
    }

    private fun sizeOf(f: File): Pair<Int, Int> {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, o)
        return o.outWidth.coerceAtLeast(1) to o.outHeight.coerceAtLeast(1)
    }

    private companion object {
        const val JPEG_QUALITY = 90
    }
}
