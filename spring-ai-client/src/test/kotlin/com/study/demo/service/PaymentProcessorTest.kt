/**
 * PaymentProcessor 테스트.
 */
package com.study.demo.service

import com.study.demo.model.CartClearingRequest
import com.study.demo.model.Payment
import com.study.demo.model.PaymentResult
import com.study.demo.model.Product
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentCaptor
import org.mockito.Captor
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.test.util.ReflectionTestUtils
import java.time.LocalDateTime
import java.util.UUID

/**
 * PaymentProcessor 단위 테스트.
 */
@ExtendWith(MockitoExtension::class)
class PaymentProcessorTest {

    @Mock
    private lateinit var productService: ProductService

    @Mock
    private lateinit var kafkaTemplate: KafkaTemplate<String, CartClearingRequest>

    @Captor
    private lateinit var cartClearingRequestCaptor: ArgumentCaptor<CartClearingRequest>

    @Captor
    private lateinit var topicCaptor: ArgumentCaptor<String>

    @Captor
    private lateinit var keyCaptor: ArgumentCaptor<String>

    private lateinit var paymentProcessor: PaymentProcessor

    private val paymentTopic = "payment-test"
    private val paymentResultTopic = "payment-result-test"
    private val cartClearingTopic = "cart-clearing-test"

    @BeforeEach
    fun setUp() {
        // PaymentProcessor 생성
        paymentProcessor = PaymentProcessor(
            productService = productService,
            kafkaTemplate = kafkaTemplate,
            paymentTopic = paymentTopic,
            paymentResultTopic = paymentResultTopic,
            cartClearingTopic = cartClearingTopic
        )
    }

    /**
     * 결제 성공 시 장바구니 비우기 요청 전송 테스트.
     */
    @Test
    fun testProcessPaymentSuccessWithCartClearing() {
        // 테스트 데이터 준비
        val paymentId = UUID.randomUUID().toString()
        val userId = "user1"
        val productId = "product1"
        val quantity = 2

        val payment = Payment(
            id = paymentId,
            userId = userId,
            productId = productId,
            quantity = quantity,
            amount = 1000.0
        )

        val product = Product(
            id = productId,
            name = "테스트 상품",
            price = 500.0,
            inventory = 10
        )

        // productService.decreaseInventory 모의 설정
        `when`(productService.decreaseInventory(productId, quantity)).thenReturn(product)

        // kafkaTemplate.send 모의 설정
        `when`(kafkaTemplate.send(anyString(), anyString(), any())).thenReturn(null)

        // processPayment 메서드 직접 호출 (private 메서드이므로 리플렉션 사용)
        val result = ReflectionTestUtils.invokeMethod<PaymentResult>(
            paymentProcessor,
            "processPayment",
            payment
        )

        // 결과 검증
        verify(productService).decreaseInventory(productId, quantity)
        verify(kafkaTemplate).send(
            topicCaptor.capture(),
            keyCaptor.capture(),
            cartClearingRequestCaptor.capture()
        )

        // 토픽 검증
        assertEquals(cartClearingTopic, topicCaptor.value)

        // 요청 검증
        val request = cartClearingRequestCaptor.value
        assertEquals(userId, request.userId)
        assertEquals(productId, request.productId)
        assertEquals(paymentId, request.paymentId)

        // 결제 결과 검증
        assertNotNull(result)
        result?.let {
            assertEquals(paymentId, it.paymentId)
            assertEquals(productId, it.productId)
            assertTrue(it.success)
        }
    }

    /**
     * 결제 실패 시 장바구니 비우기 요청 미전송 테스트.
     */
    @Test
    fun testProcessPaymentFailureWithoutCartClearing() {
        // 테스트 데이터 준비
        val paymentId = UUID.randomUUID().toString()
        val userId = "user1"
        val productId = "product1"
        val quantity = 2

        val payment = Payment(
            id = paymentId,
            userId = userId,
            productId = productId,
            quantity = quantity,
            amount = 1000.0
        )

        // productService.decreaseInventory 모의 설정 (재고 부족)
        `when`(productService.decreaseInventory(productId, quantity)).thenReturn(null)

        // processPayment 메서드 직접 호출 (private 메서드이므로 리플렉션 사용)
        val result = ReflectionTestUtils.invokeMethod<PaymentResult>(
            paymentProcessor,
            "processPayment",
            payment
        )

        // 결과 검증
        verify(productService).decreaseInventory(productId, quantity)
        verify(kafkaTemplate, never()).send(anyString(), anyString(), any())

        // 결제 결과 검증
        assertNotNull(result)
        result?.let {
            assertEquals(paymentId, it.paymentId)
            assertEquals(productId, it.productId)
            assertFalse(it.success)
        }
    }

    /**
     * 장바구니 비우기 요청 전송 실패 시에도 결제 성공 테스트.
     */
    @Test
    fun testProcessPaymentSuccessWithCartClearingFailure() {
        // 테스트 데이터 준비
        val paymentId = UUID.randomUUID().toString()
        val userId = "user1"
        val productId = "product1"
        val quantity = 2

        val payment = Payment(
            id = paymentId,
            userId = userId,
            productId = productId,
            quantity = quantity,
            amount = 1000.0
        )

        val product = Product(
            id = productId,
            name = "테스트 상품",
            price = 500.0,
            inventory = 10
        )

        // productService.decreaseInventory 모의 설정
        `when`(productService.decreaseInventory(productId, quantity)).thenReturn(product)

        // kafkaTemplate.send 모의 설정 (예외 발생)
        `when`(kafkaTemplate.send(anyString(), anyString(), any())).thenThrow(RuntimeException("테스트 오류"))

        // processPayment 메서드 직접 호출 (private 메서드이므로 리플렉션 사용)
        val result = ReflectionTestUtils.invokeMethod<PaymentResult>(
            paymentProcessor,
            "processPayment",
            payment
        )

        // 결과 검증
        verify(productService).decreaseInventory(productId, quantity)
        verify(kafkaTemplate).send(anyString(), anyString(), any())

        // 결제 결과 검증 - 장바구니 비우기 실패해도 결제는 성공
        assertNotNull(result)
        result?.let {
            assertEquals(paymentId, it.paymentId)
            assertEquals(productId, it.productId)
            assertTrue(it.success)
        }
    }
}