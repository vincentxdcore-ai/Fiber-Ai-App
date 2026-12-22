package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.core.EmojiSanitizer
import com.example.data.local.ArtifactEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.FiberDao
import com.example.data.local.MessageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

class FiberRepository(
    private val context: Context,
    private val dao: FiberDao
) {
    fun observeConversations(): Flow<List<ConversationEntity>> = dao.observeConversations()

    fun searchConversations(query: String): Flow<List<ConversationEntity>> = dao.searchConversations(query)

    fun observeMessages(conversationId: String): Flow<List<MessageEntity>> = dao.observeMessages(conversationId)

    fun observeArtifacts(): Flow<List<ArtifactEntity>> = dao.observeArtifacts()

    suspend fun getMessages(conversationId: String): List<MessageEntity> = dao.getMessages(conversationId)

    suspend fun saveConversationAndMessage(
        conversationId: String,
        title: String,
        modelId: String,
        message: MessageEntity
    ) {
        val existing = dao.getConversation(conversationId)
        val updated = existing?.copy(
            preview = message.content.take(110).replace("\n", " "),
            modelId = modelId,
            updatedAt = System.currentTimeMillis()
        ) ?: ConversationEntity(
            id = conversationId,
            title = title.take(54).ifBlank { "New conversation" },
            preview = message.content.take(110).replace("\n", " "),
            modelId = modelId,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertConversation(updated)
        dao.upsertMessage(message)

        if (message.role == "assistant") {
            val extracted = EmojiSanitizer.extractCodeArtifacts(message.content)
            if (extracted.isNotEmpty()) {
                val artifacts = extracted.mapIndexed { idx, (lang, code) ->
                    ArtifactEntity(
                        id = "${message.id}_art_$idx",
                        conversationId = conversationId,
                        title = "${lang.replaceFirstChar { it.uppercase() }} snippet",
                        language = lang,
                        code = code,
                        createdAt = System.currentTimeMillis()
                    )
                }
                dao.upsertArtifacts(artifacts)
            }
        }
    }

    suspend fun saveArtifactStandalone(title: String, language: String, code: String) {
        dao.upsertArtifacts(
            listOf(
                ArtifactEntity(
                    id = UUID.randomUUID().toString(),
                    conversationId = "studio",
                    title = title,
                    language = language,
                    code = code
                )
            )
        )
    }

    suspend fun setPinned(id: String, pinned: Boolean) = dao.setConversationPinned(id, pinned)

    suspend fun renameConversation(id: String, newTitle: String) {
        val cleaned = newTitle.trim().take(60)
        if (cleaned.isNotEmpty()) {
            dao.renameConversation(id, cleaned)
        }
    }

    suspend fun deleteConversation(id: String) = dao.deleteConversation(id)

    suspend fun deleteArtifact(id: String) = dao.deleteArtifact(id)

    suspend fun clearAllConversations() = dao.clearAllConversations()

    suspend fun loadScaledBitmap(uriString: String?, maxDim: Int = 1024): Bitmap? =
        withContext(Dispatchers.IO) {
            if (uriString.isNullOrBlank()) return@withContext null
            runCatching {
                val uri = Uri.parse(uriString)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                var sample = 1
                val largest = maxOf(bounds.outWidth, bounds.outHeight)
                while (largest / sample > maxDim) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }.getOrNull()
        }
}
