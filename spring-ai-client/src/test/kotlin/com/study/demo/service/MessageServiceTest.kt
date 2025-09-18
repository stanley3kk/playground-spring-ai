package com.study.demo.service

import com.study.demo.model.Message
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentCaptor
import org.mockito.Captor
import org.mockito.Mock
import org.mockito.Mockito
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.support.SendResult
import org.springframework.messaging.Message as SpringMessage
import java.util.concurrent.CompletableFuture

/**
 * MessageService에 대한 단위 테스트
 */
@ExtendWith(MockitoExtension::class)
class MessageServiceTest {

    @Mock
    private lateinit var kafkaTemplate: KafkaTemplate<String, Message>

    @Captor
    private lateinit var messageCaptor: ArgumentCaptor<Message>

    @Captor
    private lateinit var keyCaptor: ArgumentCaptor<String>

    @Captor
    private lateinit var topicCaptor: ArgumentCaptor<String>

    private lateinit var messageService: MessageService

    private val messageTopic = "messages"

    @BeforeEach
    fun setup() {
        messageService = MessageService(kafkaTemplate, messageTopic)
    }

    /**
     * 메시지 전송 테스트 - ID가 있는 경우
     */
    @Test
    fun testSendMessageWithId() {
        // 테스트 데이터 준비
        val message = Message(
            id = "test-id",
            content = "테스트 메시지",
            sender = "테스트 사용자"
        )

        // kafkaTemplate.send 메소드 모킹
        val mockSendResult = Mockito.mock(SendResult::class.java) as SendResult<String, Message>
        val future = CompletableFuture.completedFuture(mockSendResult)
        Mockito.`when`(kafkaTemplate.send(
            Mockito.anyString(),
            Mockito.anyString(),
            Mockito.any(Message::class.java)
        )).thenReturn(future)

        // 메소드 호출
        val result = messageService.sendMessage(message)

        // 검증
        Mockito.verify(kafkaTemplate).send(
            topicCaptor.capture(),
            keyCaptor.capture(),
            messageCaptor.capture()
        )

        assertEquals(messageTopic, topicCaptor.value)
        assertEquals("test-id", keyCaptor.value)
        assertEquals(message, messageCaptor.value)
        // CompletableFuture 객체 자체를 비교하지 않고 메소드 호출만 검증
    }

    /**
     * 메시지 전송 테스트 - ID가 없는 경우
     */
    @Test
    fun testSendMessageWithoutId() {
        // 테스트 데이터 준비
        val message = Message(
            id = null,
            content = "테스트 메시지",
            sender = "테스트 사용자"
        )

        // kafkaTemplate.send 메소드 모킹
        val mockSendResult = Mockito.mock(SendResult::class.java) as SendResult<String, Message>
        val future = CompletableFuture.completedFuture(mockSendResult)
        Mockito.`when`(kafkaTemplate.send(
            Mockito.anyString(),
            Mockito.anyString(),
            Mockito.any(Message::class.java)
        )).thenReturn(future)

        // 메소드 호출
        val result = messageService.sendMessage(message)

        // 검증
        Mockito.verify(kafkaTemplate).send(
            topicCaptor.capture(),
            keyCaptor.capture(),
            messageCaptor.capture()
        )

        assertEquals(messageTopic, topicCaptor.value)
        assertNotNull(keyCaptor.value)
        assertEquals(keyCaptor.value, messageCaptor.value.id)
        assertEquals(message.content, messageCaptor.value.content)
        assertEquals(message.sender, messageCaptor.value.sender)
        assertEquals(future, result)
    }
}
