package com.study.demo.service

import com.study.demo.model.Message
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.support.SendResult
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.CompletableFuture
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyString
import org.mockito.ArgumentCaptor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * MessageProcessorService 테스트 클래스.
 */
@ExtendWith(MockitoExtension::class)
class MessageProcessorServiceTest {

    @Mock
    private lateinit var kafkaTemplate: KafkaTemplate<String, Message>

    @Mock
    private lateinit var stringKafkaTemplate: KafkaTemplate<String, String>

    private lateinit var messageProcessorService: MessageProcessorService

    // 테스트용 토픽 이름
    private val messageTopic = "messages"
    private val messageUppercaseTopic = "messages-uppercase"
    private val messageFilteredTopic = "messages-filtered"
    private val wordCountTopic = "word-counts"

    private lateinit var testMessage: Message
    private lateinit var mockSendResult: SendResult<String, Message>
    private lateinit var mockStringSendResult: SendResult<String, String>

    @BeforeEach
    fun setup() {
        testMessage = Message(
            id = UUID.randomUUID().toString(),
            content = "테스트 메시지 내용",
            sender = "테스트 사용자",
            timestamp = LocalDateTime.now()
        )

        mockSendResult = mock(SendResult::class.java) as SendResult<String, Message>
        mockStringSendResult = mock(SendResult::class.java) as SendResult<String, String>

        val messageFuture = CompletableFuture.completedFuture(mockSendResult)
        val stringFuture = CompletableFuture.completedFuture(mockStringSendResult)

        `when`(kafkaTemplate.send(anyString(), anyString(), any(Message::class.java))).thenReturn(messageFuture)
        `when`(stringKafkaTemplate.send(anyString(), anyString(), anyString())).thenReturn(stringFuture)

        // MessageProcessorService 객체 생성 및 토픽 이름 주입
        messageProcessorService = MessageProcessorService(
            kafkaTemplate,
            stringKafkaTemplate,
            messageTopic,
            messageUppercaseTopic,
            messageFilteredTopic,
            wordCountTopic
        )
    }

    /**
     * 대문자 변환 처리 테스트.
     */
    @Test
    fun testProcessToUppercase() {
        // when
        messageProcessorService.processToUppercase(testMessage)

        // then
        val messageCaptor = ArgumentCaptor.forClass(Message::class.java)
        verify(kafkaTemplate, times(1)).send(
            eq(messageUppercaseTopic),
            anyString(),
            messageCaptor.capture()
        )

        val capturedMessage = messageCaptor.value
        assertEquals(testMessage.content.uppercase(), capturedMessage.content)
        assertEquals(testMessage.sender, capturedMessage.sender)
    }

    /**
     * 필터링 처리 테스트 - 조건에 맞는 메시지.
     */
    @Test
    fun testProcessFilterWithMatchingMessage() {
        // given
        val longMessage = testMessage.copy(content = "이것은 5글자 이상의 메시지입니다")

        // when
        messageProcessorService.processFilter(longMessage)

        // then
        verify(kafkaTemplate, times(1)).send(
            eq(messageFilteredTopic),
            anyString(),
            eq(longMessage)
        )
    }

    /**
     * 필터링 처리 테스트 - 조건에 맞지 않는 메시지.
     */
    @Test
    fun testProcessFilterWithNonMatchingMessage() {
        // given
        val shortMessage = testMessage.copy(content = "짧음")

        // when
        messageProcessorService.processFilter(shortMessage)

        // then
        verify(kafkaTemplate, never()).send(
            eq(messageFilteredTopic),
            anyString(),
            any(Message::class.java)
        )
    }

    /**
     * 단어 카운트 처리 테스트.
     */
    @Test
    fun testProcessWordCount() {
        // given
        val messageWithWords = testMessage.copy(content = "단어 카운트 테스트 단어")

        // when
        messageProcessorService.processWordCount(messageWithWords)

        // then
        verify(stringKafkaTemplate, times(3)).send(
            eq(wordCountTopic),
            anyString(),
            anyString()
        )

        // 단어 카운트 맵 확인
        val wordCounts = messageProcessorService.getWordCounts()
        assertTrue(wordCounts.containsKey("단어"))
        assertTrue(wordCounts.containsKey("카운트"))
        assertTrue(wordCounts.containsKey("테스트"))
        assertEquals(2, wordCounts["단어"])
        assertEquals(1, wordCounts["카운트"])
        assertEquals(1, wordCounts["테스트"])
    }

    /**
     * getWordCounts 메소드 테스트.
     */
    @Test
    fun testGetWordCounts() {
        // given
        val messageWithWords = testMessage.copy(content = "단어 카운트 테스트")
        messageProcessorService.processWordCount(messageWithWords)

        // when
        val wordCounts = messageProcessorService.getWordCounts()

        // then
        assertEquals(3, wordCounts.size)
        assertTrue(wordCounts.containsKey("단어"))
        assertTrue(wordCounts.containsKey("카운트"))
        assertTrue(wordCounts.containsKey("테스트"))
        assertEquals(1, wordCounts["단어"])
        assertEquals(1, wordCounts["카운트"])
        assertEquals(1, wordCounts["테스트"])
    }
}
