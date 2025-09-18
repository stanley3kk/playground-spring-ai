/**
 * 사용자의 장바구니를 나타내는 데이터 클래스.
 */
package com.study.demo.model

import java.time.LocalDateTime

/**
 * 사용자의 장바구니를 나타내는 데이터 클래스.
 */
data class Cart(
    val userId: String,
    val items: MutableList<CartItem> = mutableListOf(),
    val createdAt: LocalDateTime = LocalDateTime.now(),
    val updatedAt: LocalDateTime = LocalDateTime.now()
)