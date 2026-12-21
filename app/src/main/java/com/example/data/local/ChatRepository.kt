package com.example.data.local

import kotlinx.coroutines.flow.Flow

class ChatRepository(private val dao: ChatDao) {
    val sessions: Flow<List<ChatSessionEntity>> = dao.observeSessions()

    fun messagesForSession(sessionId: Long): Flow<List<ChatMessageEntity>> =
        dao.observeMessages(sessionId)

    suspend fun createSession(
        title: String,
        languageCode: String,
        personalityId: String,
    ): Long = dao.insertSession(
        ChatSessionEntity(
            title = title.trim().ifBlank { "New Conversation" },
            languageCode = languageCode,
            personalityId = personalityId,
            updatedAt = System.currentTimeMillis(),
        )
    )

    suspend fun addMessage(
        sessionId: Long,
        isUser: Boolean,
        text: String,
        languageTag: String,
        personalityId: String,
        isSampleResponse: Boolean = false,
        sourcesJson: String = "",
        updateTitleIfFirst: Boolean = false,
    ): Long {
        val now = System.currentTimeMillis()
        val id = dao.insertMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                isUser = isUser,
                text = text,
                languageTag = languageTag,
                personalityId = personalityId,
                isSampleResponse = isSampleResponse,
                sourcesJson = sourcesJson,
                timestamp = now,
            )
        )
        if (updateTitleIfFirst) {
            val snippet = text.replace("\n", " ").trim().take(38).let {
                if (text.trim().length > 38) "$it…" else it
            }
            dao.updateSessionMeta(sessionId, snippet.ifBlank { "Conversation" }, now, personalityId)
        } else {
            dao.touchSession(sessionId, now, personalityId)
        }
        return id
    }

    suspend fun deleteSession(sessionId: Long) = dao.deleteSession(sessionId)

    suspend fun clearAllSessions() = dao.deleteAllSessions()
}
