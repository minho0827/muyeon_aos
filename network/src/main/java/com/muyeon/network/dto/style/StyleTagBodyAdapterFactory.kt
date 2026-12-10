package com.muyeon.network.dto.style

import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.Moshi
import java.lang.reflect.Type

/**
 * ★ 2026-12-10 상품 태그 보내기 — Moshi 는 null 칸을 빼고 보낸다. 소분류를 아는 서버([StyleTagBody.twoLevel])에는
 *   종류를 지운 것도 또렷이 알려야 해서 빈 종류 칸을 null 로 적는다(안 보내면 '예전 앱이 고친 글'과 구별되지 않는다).
 */
object StyleTagBodyAdapterFactory : JsonAdapter.Factory {
    override fun create(type: Type, annotations: Set<Annotation>, moshi: Moshi): JsonAdapter<*>? {
        if (type != StyleTagBody::class.java || annotations.isNotEmpty()) return null
        return Adapter(moshi.nextAdapter(this, type, annotations))
    }

    private class Adapter(private val plain: JsonAdapter<StyleTagBody>) : JsonAdapter<StyleTagBody>() {
        override fun fromJson(reader: JsonReader): StyleTagBody? = plain.fromJson(reader)

        override fun toJson(writer: JsonWriter, value: StyleTagBody?) {
            if (value == null) { plain.toJson(writer, null); return }
            writer.beginObject()
            val flat = writer.beginFlatten()
            plain.toJson(writer, value)
            writer.endFlatten(flat)
            if (value.twoLevel) {
                if (value.category == null) writer.explicitNull("category")
                if (value.categoryCode == null) writer.explicitNull("categoryCode")
            }
            writer.endObject()
        }

        private fun JsonWriter.explicitNull(name: String) {
            val was = serializeNulls
            serializeNulls = true
            name(name).nullValue()
            serializeNulls = was
        }
    }
}
