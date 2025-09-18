/**
 * 장바구니 항목을 나타내는 데이터 클래스.
 */
package com.study.demo.model

import java.time.LocalDateTime

/**
 * 장바구니 항목을 나타내는 데이터 클래스.
 */
data class CartItem(
    val id: String,
    val userId: String,
    val productId: String,
    val quantity: Int,
    val createdAt: LocalDateTime = LocalDateTime.now(),
    val updatedAt: LocalDateTime = LocalDateTime.now()
)