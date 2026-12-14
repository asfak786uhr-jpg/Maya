package com.example.maya.memory

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class DecryptedMessage(
    val id: Long,
    val role: String,
    val text: String,
    val isPlaceholderAi: Boolean,
    val verificationBadge: String?,
    val timestamp: Long
)

data class DecryptedMemoryNote(
    val id: Long,
    val category: String,
    val title: String,
    val body: String,
    val tags: String,
    val updatedAt: Long
)

class MemoryRepository(private val dao: MayaDao) {

    val messages: Flow<List<DecryptedMessage>> = dao.observeMessages().map { list ->
        list.map {
            DecryptedMessage(
                id = it.id,
                role = it.role,
                text = MayaCryptoManager.decrypt(it.encryptedText),
                isPlaceholderAi = it.isPlaceholderAi,
                verificationBadge = it.verificationBadge,
                timestamp = it.timestamp
            )
        }
    }

    val memoryNotes: Flow<List<DecryptedMemoryNote>> = dao.observeMemoryNotes().map { list ->
        list.map {
            DecryptedMemoryNote(
                id = it.id,
                category = it.category,
                title = MayaCryptoManager.decrypt(it.encryptedTitle),
                body = MayaCryptoManager.decrypt(it.encryptedBody),
                tags = it.tags,
                updatedAt = it.updatedAt
            )
        }
    }

    suspend fun addMessage(
        role: String,
        text: String,
        isPlaceholderAi: Boolean = false,
        verificationBadge: String? = null
    ) {
        dao.insertMessage(
            ConversationMessageEntity(
                role = role,
                encryptedText = MayaCryptoManager.encrypt(text),
                isPlaceholderAi = isPlaceholderAi,
                verificationBadge = verificationBadge
            )
        )
    }

    suspend fun clearConversation() {
        dao.clearMessages()
    }

    suspend fun saveNote(
        id: Long = 0,
        category: String,
        title: String,
        body: String,
        tags: String = ""
    ): Long {
        return dao.upsertMemoryNote(
            MemoryNoteEntity(
                id = id,
                category = category,
                encryptedTitle = MayaCryptoManager.encrypt(title.trim()),
                encryptedBody = MayaCryptoManager.encrypt(body.trim()),
                tags = tags.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteNote(id: Long) {
        dao.deleteMemoryNote(id)
    }

    suspend fun exportEncryptedBackup(context: Context, destinationUri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val notes = dao.getAllMemoryNotesOnce()
                val arr = JSONArray()
                notes.forEach { n ->
                    arr.put(
                        JSONObject().apply {
                            put("category", n.category)
                            put("title", MayaCryptoManager.decrypt(n.encryptedTitle))
                            put("body", MayaCryptoManager.decrypt(n.encryptedBody))
                            put("tags", n.tags)
                            put("updatedAt", n.updatedAt)
                        }
                    )
                }
                val wrapper = JSONObject().apply {
                    put("schema", "maya_vault_backup_v1")
                    put("exportedAt", System.currentTimeMillis())
                    put("encryptedPayload", MayaCryptoManager.encrypt(arr.toString()))
                }
                context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    out.write(wrapper.toString(2).toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open output stream for backup file")
                notes.size
            }
        }

    suspend fun restoreEncryptedBackup(context: Context, sourceUri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    input.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Unable to read backup file")
                val wrapper = JSONObject(raw)
                val encryptedPayload = wrapper.getString("encryptedPayload")
                val decryptedJson = MayaCryptoManager.decrypt(encryptedPayload)
                if (decryptedJson == "[Encrypted entry unavailable]") {
                    error("Backup was encrypted with a different device key and cannot be decrypted here.")
                }
                val arr = JSONArray(decryptedJson)
                var restored = 0
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    saveNote(
                        category = obj.optString("category", "NOTE"),
                        title = obj.optString("title", "Restored Entry"),
                        body = obj.optString("body", ""),
                        tags = obj.optString("tags", "")
                    )
                    restored++
                }
                restored
            }
        }
}
