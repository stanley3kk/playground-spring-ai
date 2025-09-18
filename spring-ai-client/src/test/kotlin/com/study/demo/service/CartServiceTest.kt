/**
 * CartService 테스트.
 */
package com.study.demo.service

import com.study.demo.model.CartItem
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.junit.jupiter.MockitoExtension

/**
 * CartService 단위 테스트.
 */
@ExtendWith(MockitoExtension::class)
class CartServiceTest {

    @InjectMocks
    private lateinit var cartService: CartService

    private val userId = "user1"
    private val productId = "product1"
    private val quantity = 2

    @BeforeEach
    fun setUp() {
        cartService = CartService()
    }

    /**
     * 장바구니 조회 테스트.
     */
    @Test
    fun testGetCart() {
        // 장바구니 조회
        val cart = cartService.getCart(userId)

        // 검증
        assertNotNull(cart)
        assertEquals(userId, cart.userId)
        assertTrue(cart.items.isEmpty())
    }

    /**
     * 장바구니에 상품 추가 테스트.
     */
    @Test
    fun testAddToCart() {
        // 장바구니에 상품 추가
        val cart = cartService.addToCart(userId, productId, quantity)

        // 검증
        assertNotNull(cart)
        assertEquals(userId, cart.userId)
        assertEquals(1, cart.items.size)
        assertEquals(productId, cart.items[0].productId)
        assertEquals(quantity, cart.items[0].quantity)
    }

    /**
     * 장바구니에 같은 상품 추가 시 수량 증가 테스트.
     */
    @Test
    fun testAddSameProductToCart() {
        // 장바구니에 상품 추가
        cartService.addToCart(userId, productId, quantity)

        // 같은 상품 추가
        val additionalQuantity = 3
        val cart = cartService.addToCart(userId, productId, additionalQuantity)

        // 검증
        assertNotNull(cart)
        assertEquals(1, cart.items.size)
        assertEquals(productId, cart.items[0].productId)
        assertEquals(quantity + additionalQuantity, cart.items[0].quantity)
    }

    /**
     * 장바구니에서 상품 제거 테스트.
     */
    @Test
    fun testRemoveFromCart() {
        // 장바구니에 상품 추가
        cartService.addToCart(userId, productId, quantity)

        // 장바구니에서 상품 제거
        val cart = cartService.removeFromCart(userId, productId)

        // 검증
        assertNotNull(cart)
        assertTrue(cart.items.isEmpty())
    }

    /**
     * 장바구니 비우기 테스트.
     */
    @Test
    fun testClearCart() {
        // 장바구니에 상품 추가
        cartService.addToCart(userId, productId, quantity)
        cartService.addToCart(userId, "product2", 1)

        // 장바구니 비우기
        val cart = cartService.clearCart(userId)

        // 검증
        assertNotNull(cart)
        assertTrue(cart.items.isEmpty())
    }

    /**
     * 결제 완료 후 장바구니에서 상품 제거 테스트.
     */
    @Test
    fun testRemoveProductAfterPayment() {
        // 장바구니에 상품 추가
        cartService.addToCart(userId, productId, quantity)
        cartService.addToCart(userId, "product2", 1)

        // 결제 완료 후 장바구니에서 상품 제거
        val cart = cartService.removeProductAfterPayment(userId, productId)

        // 검증
        assertNotNull(cart)
        assertEquals(1, cart.items.size)
        assertEquals("product2", cart.items[0].productId)
    }
}