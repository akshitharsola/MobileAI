package com.akshitharsola.mobileai.storage

data class Conversation(
    val id: String,
    val title: String,
    val createdAt: Long,
    val messages: MutableList<ConversationMessage>,
    val activeModel: String,
)

data class ConversationMessage(
    val role: String,
    val content: String,
    val model: String?,
)
