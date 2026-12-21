package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val languageCode: String = "auto",
    val personalityId: String = "jarvis",
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["sessionId"])],
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val isUser: Boolean,
    val text: String,
    val languageTag: String = "en-US",
    val personalityId: String = "jarvis",
    val isSampleResponse: Boolean = false,
    val sourcesJson: String = "",
    val timestamp: Long = System.currentTimeMillis(),
)

data class GroundingSource(
    val title: String,
    val uri: String,
    val domain: String = "",
)

object GroundingSourceCodec {
    fun encode(sources: List<GroundingSource>): String {
        if (sources.isEmpty()) return ""
        val array = org.json.JSONArray()
        sources.take(6).forEach { src ->
            if (isSafeWebUrl(src.uri)) {
                array.put(
                    org.json.JSONObject().apply {
                        put("title", src.title.take(80))
                        put("uri", src.uri)
                        put("domain", src.domain.take(60))
                    }
                )
            }
        }
        return if (array.length() == 0) "" else array.toString()
    }

    fun decode(json: String): List<GroundingSource> {
        if (json.isBlank()) return emptyList()
        return try {
            val array = org.json.JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val uri = obj.optString("uri").trim()
                    if (!isSafeWebUrl(uri)) continue
                    val title = obj.optString("title").trim().ifBlank { obj.optString("domain").ifBlank { "Source" } }
                    val domain = obj.optString("domain").trim()
                    add(GroundingSource(title = title, uri = uri, domain = domain))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun isSafeWebUrl(raw: String): Boolean {
        val lower = raw.trim().lowercase()
        return lower.startsWith("https://") || lower.startsWith("http://")
    }
}
