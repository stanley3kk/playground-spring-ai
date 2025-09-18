/**
 * 장바구니 비우기 요청을 나타내는 데이터 클래스.
 */
package com.study.demo.model

import java.time.LocalDateTime

/**
 * 장바구니 비우기 요청을 나타내는 데이터 클래스.
 */
data class CartClearingRequest(
    val id: String,
    val userId: String,
    val productId: String,
    val paymentId: String,
    val timestamp: LocalDateTime = LocalDateTime.now()
)