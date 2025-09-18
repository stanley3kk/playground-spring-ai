/**
 * 결제 요청을 나타내는 데이터 클래스.
 */
package com.study.demo.model

import java.time.LocalDateTime

/**
 * 결제 요청을 나타내는 데이터 클래스.
 */
data class Payment(
    val id: String,
    val userId: String? = null,  // 사용자 ID (null 가능)
    val productId: String,
    val quantity: Int,
    val amount: Double,
    val status: PaymentStatus = PaymentStatus.PENDING,
    val timestamp: LocalDateTime = LocalDateTime.now()
)

/**
 * 결제 상태를 나타내는 열거형.
 */
enum class PaymentStatus {
    PENDING,    // 대기 중
    COMPLETED,  // 완료됨
    FAILED      // 실패함
}
