package com.study.demo.model

/**
 * 단어 카운트 결과를 나타내는 데이터 클래스.
 */
data class WordCount(
    val word: String,
    val count: Long,
    val timestamp: Long = System.currentTimeMillis()
)