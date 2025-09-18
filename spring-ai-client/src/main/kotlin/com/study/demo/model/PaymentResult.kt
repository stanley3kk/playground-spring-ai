/**
 * 결제 처리 결과를 나타내는 데이터 클래스.
 */
package com.study.demo.model

import java.time.LocalDateTime

/**
 * 결제 처리 결과를 나타내는 데이터 클래스.
 */
data class PaymentResult(
    val paymentId: String,
    val productId: String,
    val success: Boolean,
    val message: String,
    val updatedInventory: Int? = null,
    val timestamp: LocalDateTime = LocalDateTime.now()
)