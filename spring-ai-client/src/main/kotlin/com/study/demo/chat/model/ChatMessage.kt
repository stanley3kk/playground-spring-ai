package com.study.demo.chat.model

data class ChatMessage(
    val sender: String,
    val content: String,
    val timestamp: Long
)