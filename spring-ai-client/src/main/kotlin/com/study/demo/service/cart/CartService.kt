/**
 * 장바구니 관리 서비스.
 */
package com.study.demo.service.cart

import com.study.demo.model.Cart
import com.study.demo.model.CartItem
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * 장바구니 관리 및 처리를 담당하는 서비스.
 */
@Service
class CartService {
    private val logger = LoggerFactory.getLogger(CartService::class.java)

    // 장바구니 저장소 (실제 환경에서는 데이터베이스를 사용해야 함)
    private val carts = ConcurrentHashMap<String, Cart>()

    /**
     * 사용자의 장바구니를 조회합니다.
     *
     * @param userId 사용자 ID
     * @return 사용자의 장바구니 또는 새로 생성된 장바구니
     */
    fun getCart(userId: String): Cart {
        logger.info("장바구니 조회: 사용자 ID={}", userId)
        return carts.getOrPut(userId) { Cart(userId) }
    }

    /**
     * 장바구니에 상품을 추가합니다.
     *
     * @param userId 사용자 ID
     * @param productId 상품 ID
     * @param quantity 수량
     * @return 업데이트된 장바구니
     */
    fun addToCart(userId: String, productId: String, quantity: Int): Cart {
        logger.info("장바구니에 상품 추가: 사용자 ID={}, 상품 ID={}, 수량={}", userId, productId, quantity)

        val cart = getCart(userId)

        // 이미 장바구니에 있는 상품인지 확인
        val existingItem = cart.items.find { it.productId == productId }

        if (existingItem != null) {
            // 기존 항목 제거
            cart.items.remove(existingItem)

            // 새 수량으로 항목 추가
            val newItem = CartItem(
                id = existingItem.id,
                userId = userId,
                productId = productId,
                quantity = existingItem.quantity + quantity,
                createdAt = existingItem.createdAt,
                updatedAt = LocalDateTime.now()
            )
            cart.items.add(newItem)
        } else {
            // 새 항목 추가
            val newItem = CartItem(
                id = UUID.randomUUID().toString(),
                userId = userId,
                productId = productId,
                quantity = quantity
            )
            cart.items.add(newItem)
        }

        // 장바구니 저장
        carts[userId] = cart

        return cart
    }

    /**
     * 장바구니에서 상품을 제거합니다.
     *
     * @param userId 사용자 ID
     * @param productId 상품 ID
     * @return 업데이트된 장바구니
     */
    fun removeFromCart(userId: String, productId: String): Cart {
        logger.info("장바구니에서 상품 제거: 사용자 ID={}, 상품 ID={}", userId, productId)

        val cart = getCart(userId)
        cart.items.removeIf { it.productId == productId }

        // 장바구니 저장
        carts[userId] = cart

        return cart
    }

    /**
     * 장바구니를 비웁니다.
     *
     * @param userId 사용자 ID
     * @return 비워진 장바구니
     */
    fun clearCart(userId: String): Cart {
        logger.info("장바구니 비우기: 사용자 ID={}", userId)

        val cart = getCart(userId)
        cart.items.clear()

        // 장바구니 저장
        carts[userId] = cart

        return cart
    }

    /**
     * 결제 완료 후 장바구니에서 결제된 상품을 제거합니다.
     *
     * @param userId 사용자 ID
     * @param productId 상품 ID
     * @return 업데이트된 장바구니
     */
    fun removeProductAfterPayment(userId: String, productId: String): Cart {
        logger.info("결제 완료 후 장바구니에서 상품 제거: 사용자 ID={}, 상품 ID={}", userId, productId)
        return removeFromCart(userId, productId)
    }
}
