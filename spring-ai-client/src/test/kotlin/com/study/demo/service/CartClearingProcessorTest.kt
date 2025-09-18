/**
 * CartClearingProcessor 테스트.
 */
package com.study.demo.service

import com.study.demo.model.Cart
import com.study.demo.model.CartClearingRequest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.Mockito.verify
import org.mockito.junit.jupiter.MockitoExtension
import java.util.UUID
import org.springframework.test.util.ReflectionTestUtils

/**
 * CartClearingProcessor 단위 테스트.
 */
@ExtendWith(MockitoExtension::class)
class CartClearingProcessorTest {

    @Mock
    private lateinit var cartService: CartService

    private lateinit var cartClearingProcessor: CartClearingProcessor

    private val cartClearingTopic = "cart-clearing-test"
    private val cartClearingResultTopic = "cart-clearing-result-test"

    @BeforeEach
    fun setUp() {
        // CartClearingProcessor 생성
        cartClearingProcessor = CartClearingProcessor(
            cartService = cartService,
            cartClearingTopic = cartClearingTopic,
            cartClearingResultTopic = cartClearingResultTopic
        )
    }

    /**
     * 장바구니 비우기 성공 테스트.
     */
    @Test
    fun testProcessCartClearingSuccess() {
        // 테스트 데이터 준비
        val requestId = UUID.randomUUID().toString()
        val userId = "user1"
        val productId = "product1"
        val paymentId = "payment1"

        val request = CartClearingRequest(
            id = requestId,
            userId = userId,
            productId = productId,
            paymentId = paymentId
        )

        // cartService.removeProductAfterPayment 모의 설정
        val emptyCart = Cart(userId)
        `when`(cartService.removeProductAfterPayment(userId, productId)).thenReturn(emptyCart)

        // processCartClearing 메서드 직접 호출 (private 메서드이므로 리플렉션 사용)
        val result = ReflectionTestUtils.invokeMethod<Any>(
            cartClearingProcessor,
            "processCartClearing",
            request
        )

        // cartService.removeProductAfterPayment 호출 검증
        verify(cartService).removeProductAfterPayment(userId, productId)
        
        // 결과 검증
        assertTrue(result.toString().contains("success=true"))
        assertTrue(result.toString().contains("requestId=$requestId"))
        assertTrue(result.toString().contains("userId=$userId"))
        assertTrue(result.toString().contains("productId=$productId"))
        assertTrue(result.toString().contains("paymentId=$paymentId"))
    }

    /**
     * 장바구니 비우기 실패 테스트.
     */
    @Test
    fun testProcessCartClearingFailure() {
        // 테스트 데이터 준비
        val requestId = UUID.randomUUID().toString()
        val userId = "user1"
        val productId = "product1"
        val paymentId = "payment1"

        val request = CartClearingRequest(
            id = requestId,
            userId = userId,
            productId = productId,
            paymentId = paymentId
        )

        // cartService.removeProductAfterPayment 모의 설정 (예외 발생)
        val errorMessage = "테스트 오류"
        `when`(cartService.removeProductAfterPayment(userId, productId)).thenThrow(RuntimeException(errorMessage))

        // processCartClearing 메서드 직접 호출 (private 메서드이므로 리플렉션 사용)
        val result = ReflectionTestUtils.invokeMethod<Any>(
            cartClearingProcessor,
            "processCartClearing",
            request
        )

        // cartService.removeProductAfterPayment 호출 검증
        verify(cartService).removeProductAfterPayment(userId, productId)
        
        // 결과 검증
        assertTrue(result.toString().contains("success=false"))
        assertTrue(result.toString().contains("requestId=$requestId"))
        assertTrue(result.toString().contains("userId=$userId"))
        assertTrue(result.toString().contains("productId=$productId"))
        assertTrue(result.toString().contains("paymentId=$paymentId"))
        assertTrue(result.toString().contains(errorMessage))
    }
}