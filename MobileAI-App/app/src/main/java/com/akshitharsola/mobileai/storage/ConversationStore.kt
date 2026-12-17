package com.akshitharsola.mobileai.storage

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File
import java.util.UUID

class ConversationStore(private val dir: File) {

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    init {
        if (!dir.exists()) {
            dir.mkdirs()
        }
    }

    @Synchronized
    fun list(): List<Conversation> {
        val files = dir.listFiles { file -> file.isFile && file.extension == "json" } ?: return emptyList()
        return files.mapNotNull { file ->
            runCatching {
                gson.fromJson(file.readText(), Conversation::class.java)
            }.getOrNull()
        }.sortedByDescending { it.createdAt }
    }

    @Synchronized
    fun get(id: String): Conversation? {
        val file = fileForId(id) ?: return null
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            gson.fromJson(file.readText(), Conversation::class.java)
        }.getOrNull()
    }

    @Synchronized
    fun create(title: String, activeModel: String): Conversation {
        if (!dir.exists()) dir.mkdirs()
        val conversation = Conversation(
            id = UUID.randomUUID().toString(),
            title = title,
            createdAt = System.currentTimeMillis(),
            messages = mutableListOf(),
            activeModel = activeModel,
        )
        writeConversation(conversation)
        return conversation
    }

    @Synchronized
    fun appendMessage(id: String, message: ConversationMessage): Conversation? {
        val existing = get(id) ?: return null
        val updatedMessages = existing.messages.toMutableList().apply { add(message) }
        val updated = existing.copy(
            messages = updatedMessages,
            activeModel = message.model?.takeIf { it.isNotBlank() } ?: existing.activeModel,
        )
        writeConversation(updated)
        return updated
    }

    @Synchronized
    fun delete(id: String): Boolean {
        val file = fileForId(id) ?: return false
        return file.exists() && file.delete()
    }

    private fun writeConversation(conversation: Conversation) {
        val file = fileForId(conversation.id) ?: error("Invalid conversation id: ${conversation.id}")
        val tmp = File(dir, "${conversation.id}.json.tmp")
        tmp.writeText(gson.toJson(conversation))
        if (!tmp.renameTo(file)) {
            file.writeText(gson.toJson(conversation))
            tmp.delete()
        }
    }

    private fun fileForId(id: String): File? {
        if (id.isBlank() || id.contains("/") || id.contains("\\") || id.contains("..")) {
            return null
        }
        return File(dir, "$id.json")
    }
}
