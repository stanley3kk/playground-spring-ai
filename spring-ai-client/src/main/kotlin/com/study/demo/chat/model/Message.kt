package com.study.demo.chat.model

import java.time.LocalDateTime

/**
 * Kafka로 전송될 메시지를 나타내는 데이터 클래스.
 */
data class Message(
    val id: String? = null,
    val content: String,
    val sender: String,
    val timestamp: LocalDateTime = LocalDateTime.now()
)