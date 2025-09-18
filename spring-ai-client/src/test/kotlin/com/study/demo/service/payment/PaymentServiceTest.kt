/**
 * PaymentService 테스트.
 */
package com.study.demo.service.payment

import com.study.demo.model.Payment
import com.study.demo.model.Product
import com.study.demo.service.product.ProductService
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
import org.springframework.kafka.support.SendResult
import java.util.concurrent.CompletableFuture

/**
 * PaymentService 단위 테스트.
 */
@ExtendWith(MockitoExtension::class)
class PaymentServiceTest {

    @Mock
    private lateinit var kafkaTemplate: KafkaTemplate<String, Payment>

    @Mock
    private lateinit var productService: ProductService

    @Mock
    private lateinit var sendResult: SendResult<String, Payment>

    @Captor
    private lateinit var paymentCaptor: ArgumentCaptor<Payment>

    @Captor
    private lateinit var topicCaptor: ArgumentCaptor<String>

    @Captor
    private lateinit var keyCaptor: ArgumentCaptor<String>

    private lateinit var paymentService: PaymentService

    private val paymentTopic = "payments-test"

    @BeforeEach
    fun setUp() {
        // PaymentService 생성
        paymentService = PaymentService(
            kafkaTemplate = kafkaTemplate,
            productService = productService,
            paymentTopic = paymentTopic
        )
    }

    /**
     * 결제 요청 생성 성공 테스트.
     */
    @Test
    fun testCreatePaymentSuccess() {
        // 테스트 데이터 준비
        val userId = "user1"
        val productId = "product1"
        val quantity = 2
        val price = 500.0

        val product = Product(
            id = productId,
            name = "테스트 상품",
            price = price,
            inventory = 10
        )

        // productService.getProduct 모의 설정
        `when`(productService.getProduct(productId)).thenReturn(product)

        // kafkaTemplate.send 모의 설정
        val future = CompletableFuture.completedFuture(sendResult)
        `when`(kafkaTemplate.send(anyString(), anyString(), any())).thenReturn(future)

        // createPayment 메서드 호출
        val result = paymentService.createPayment(userId, productId, quantity)

        // 결과 검증
        assertNotNull(result)
        result?.let {
            assertEquals(userId, it.userId)
            assertEquals(productId, it.productId)
            assertEquals(quantity, it.quantity)
            assertEquals(price * quantity, it.amount)
        }

        // 메서드 호출 검증
        verify(productService).getProduct(productId)
        verify(kafkaTemplate).send(
            topicCaptor.capture(),
            keyCaptor.capture(),
            paymentCaptor.capture()
        )

        // 토픽 검증
        assertEquals(paymentTopic, topicCaptor.value)

        // 결제 요청 검증
        val payment = paymentCaptor.value
        assertEquals(userId, payment.userId)
        assertEquals(productId, payment.productId)
        assertEquals(quantity, payment.quantity)
        assertEquals(price * quantity, payment.amount)
    }

    /**
     * 상품이 없는 경우 결제 요청 생성 실패 테스트.
     */
    @Test
    fun testCreatePaymentFailureProductNotFound() {
        // 테스트 데이터 준비
        val userId = "user1"
        val productId = "non-existent-product"
        val quantity = 2

        // productService.getProduct 모의 설정 (상품 없음)
        `when`(productService.getProduct(productId)).thenReturn(null)

        // createPayment 메서드 호출
        val result = paymentService.createPayment(userId, productId, quantity)

        // 결과 검증
        assertNull(result)

        // 메서드 호출 검증
        verify(productService).getProduct(productId)
        verify(kafkaTemplate, never()).send(anyString(), anyString(), any())
    }

    /**
     * Kafka 전송 실패 시에도 결제 요청 생성 성공 테스트.
     */
    @Test
    fun testCreatePaymentSuccessWithKafkaSendFailure() {
        // 테스트 데이터 준비
        val userId = "user1"
        val productId = "product1"
        val quantity = 2
        val price = 500.0

        val product = Product(
            id = productId,
            name = "테스트 상품",
            price = price,
            inventory = 10
        )

        // productService.getProduct 모의 설정
        `when`(productService.getProduct(productId)).thenReturn(product)

        // kafkaTemplate.send 모의 설정 (예외 발생)
        `when`(kafkaTemplate.send(anyString(), anyString(), any())).thenThrow(RuntimeException("테스트 오류"))

        // createPayment 메서드 호출
        val result = paymentService.createPayment(userId, productId, quantity)

        // 결과 검증 - Kafka 전송 실패해도 결제 요청은 생성됨
        assertNotNull(result)
        result?.let {
            assertEquals(userId, it.userId)
            assertEquals(productId, it.productId)
            assertEquals(quantity, it.quantity)
            assertEquals(price * quantity, it.amount)
        }

        // 메서드 호출 검증
        verify(productService).getProduct(productId)
        verify(kafkaTemplate).send(anyString(), anyString(), any())
    }
}