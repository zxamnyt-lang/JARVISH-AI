package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.example.data.model.AssistantPersonality
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val category: String = CATEGORY_PREFERENCE,
    val personalityScope: String = SCOPE_ALL,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val CATEGORY_PROFILE = "profile"
        const val CATEGORY_PREFERENCE = "preference"
        const val CATEGORY_NOTE = "note"

        const val SCOPE_ALL = "all"
    }
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    fun observeAllMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    suspend fun getAllMemories(): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity): Long

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM memories WHERE personalityScope = :scope")
    suspend fun deleteMemoriesByScope(scope: String)

    @Query("DELETE FROM memories")
    suspend fun clearAllMemories()
}

data class DetectedMemoryCommand(
    val content: String,
    val category: String,
)

class MemoryRepository(private val memoryDao: MemoryDao) {
    val memories: Flow<List<MemoryEntity>> = memoryDao.observeAllMemories()

    suspend fun getAllSnapshot(): List<MemoryEntity> = memoryDao.getAllMemories()

    suspend fun saveMemory(
        content: String,
        category: String = MemoryEntity.CATEGORY_PREFERENCE,
        personalityScope: String = MemoryEntity.SCOPE_ALL,
    ): Long {
        val cleaned = content.trim()
        require(cleaned.isNotEmpty()) { "Memory content cannot be empty." }
        val now = System.currentTimeMillis()
        return memoryDao.insertMemory(
            MemoryEntity(
                content = cleaned.take(300),
                category = category,
                personalityScope = personalityScope,
                createdAt = now,
                updatedAt = now,
            )
        )
    }

    suspend fun deleteMemory(id: Long) {
        memoryDao.deleteMemoryById(id)
    }

    suspend fun clearMemoriesForScope(scope: String) {
        memoryDao.deleteMemoriesByScope(scope)
    }

    suspend fun clearAllMemories() {
        memoryDao.clearAllMemories()
    }

    companion object {
        private val ENGLISH_MEMORY_REGEX = Regex(
            """^(?:please\s+)?(?:remember\s+that|remember\s*:|save\s+to\s+memory\s*:?|don't\s+forget\s+that)\s+(.+)$""",
            RegexOption.IGNORE_CASE,
        )
        private val HINDI_MEMORY_REGEX = Regex(
            """^(?:कृपया\s+)?(?:याद\s+रखो\s+कि|याद\s+रखना\s+कि|याद\s+रखो|याद\s+रखना|मेमोरी\s+में\s+सेव\s+करो)\s*[:,\-]?\s*(.+)$""",
            RegexOption.IGNORE_CASE,
        )
        private val HINGLISH_MEMORY_REGEX = Regex(
            """^(?:please\s+)?(?:yaad\s+rakhna\s+ki|yaad\s+rakho\s+ki|yaad\s+rakhna|yaad\s+rakho|memory\s+me(?:in)?\s+save\s+karo)\s*[:,\-]?\s*(.+)$""",
            RegexOption.IGNORE_CASE,
        )
        private val NAME_HINT_REGEX = Regex(
            """\b(?:my name is|call me|i am|mera naam|मेरा नाम)\b""",
            RegexOption.IGNORE_CASE,
        )

        /**
         * Detects explicit user commands asking to save a fact to persistent memory.
         * Supports English, Hindi (Devanagari), and Hinglish. Never infers memories silently.
         */
        fun detectExplicitMemoryCommand(rawText: String): DetectedMemoryCommand? {
            val trimmed = rawText.trim()
            if (trimmed.length < 6) return null

            val match = ENGLISH_MEMORY_REGEX.find(trimmed)
                ?: HINDI_MEMORY_REGEX.find(trimmed)
                ?: HINGLISH_MEMORY_REGEX.find(trimmed)
                ?: return null

            val extracted = match.groupValues.getOrNull(1)?.trim()?.trimEnd('.')?.trim()
                ?: return null

            if (extracted.length < 2) return null

            val category = if (NAME_HINT_REGEX.containsMatchIn(extracted) || extracted.contains("मेरा नाम")) {
                MemoryEntity.CATEGORY_PROFILE
            } else {
                MemoryEntity.CATEGORY_PREFERENCE
            }
            return DetectedMemoryCommand(content = extracted.take(280), category = category)
        }

        /**
         * Builds a grounded memory instruction block containing ONLY explicitly saved items.
         */
        fun formatMemoriesForPrompt(
            memories: List<MemoryEntity>,
            personality: AssistantPersonality,
        ): String {
            val relevant = memories.filter {
                it.personalityScope == MemoryEntity.SCOPE_ALL ||
                    it.personalityScope.equals(personality.id, ignoreCase = true)
            }.take(30)

            return if (relevant.isEmpty()) {
                """
                Memory Rules (Strict):
                - There are currently NO saved user memories stored for ${personality.displayName}.
                - Only refer to facts mentioned inside the current conversation history.
                - Never pretend to remember past preferences, names, or facts that are not explicitly present in this conversation.
                """.trimIndent()
            } else {
                val bulletLines = relevant.joinToString("\n") { m ->
                    val scopeLabel = if (m.personalityScope == MemoryEntity.SCOPE_ALL) "shared" else m.personalityScope
                    "- [$scopeLabel • ${m.category}] ${m.content}"
                }
                """
                Saved User Memories for ${personality.displayName} (Explicitly saved on-device):
                $bulletLines
                Memory Rules (Strict):
                - You may naturally use ONLY the saved facts listed above and details from the current conversation history.
                - Do NOT claim to know facts saved privately for the other assistant.
                - Never pretend to remember anything that is NOT listed above or inside the current conversation.
                """.trimIndent()
            }
        }
    }
}
