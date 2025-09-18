/**
 * 상품 정보를 나타내는 데이터 클래스.
 */
package com.study.demo.model

import java.time.LocalDateTime

/**
 * 상품 정보를 나타내는 데이터 클래스.
 */
data class Product(
    val id: String,
    val name: String,
    val price: Double,
    var inventory: Int,
    val createdAt: LocalDateTime = LocalDateTime.now(),
    val updatedAt: LocalDateTime = LocalDateTime.now()
)