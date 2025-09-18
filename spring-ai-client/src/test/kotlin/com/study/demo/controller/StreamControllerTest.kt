package com.study.demo.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.study.demo.model.Message
import com.study.demo.model.WordCount
import com.study.demo.service.KafkaStreamsService
import com.study.demo.service.MessageProcessorService
import com.study.demo.service.MessageService
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.http.MediaType
import org.springframework.kafka.support.SendResult
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.util.concurrent.CompletableFuture
import org.mockito.ArgumentMatchers.any

/**
 * StreamController 테스트 클래스.
 */
@ExtendWith(MockitoExtension::class)
class StreamControllerTest {

    private lateinit var mockMvc: MockMvc

    @Mock
    private lateinit var messageService: MessageService

    @Mock
    private lateinit var messageProcessorService: MessageProcessorService

    @Mock
    private lateinit var kafkaStreamsService: KafkaStreamsService

    @InjectMocks
    private lateinit var streamController: StreamController

    private val objectMapper = ObjectMapper()

    @BeforeEach
    fun setup() {
        mockMvc = MockMvcBuilders.standaloneSetup(streamController).build()
    }

    /**
     * processMessage 엔드포인트 테스트.
     */
    @Test
    fun testProcessMessage() {
        // given
        val message = Message(content = "테스트 메시지", sender = "테스터")
        val mockSendResult = mock(SendResult::class.java) as SendResult<String, Message>

        `when`(messageService.sendMessage(any())).thenReturn(CompletableFuture.completedFuture(mockSendResult))

        // when & then
        mockMvc.perform(
            post("/api/streams/process")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(message))
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.content").value("테스트 메시지"))
            .andExpect(jsonPath("$.sender").value("테스터"))
            .andExpect(jsonPath("$.id").exists())

        verify(messageService, times(1)).sendMessage(any())
    }

    /**
     * getWordCounts 엔드포인트 테스트 (기존 방식).
     */
    @Test
    fun testGetWordCountsLegacy() {
        // given
        val wordCounts = mapOf(
            "테스트" to 2L,
            "메시지" to 1L
        )

        `when`(messageProcessorService.getWordCounts()).thenReturn(wordCounts)

        // when & then
        mockMvc.perform(get("/api/streams/word-counts")
                .param("useStreams", "false"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].word").exists())
            .andExpect(jsonPath("$[0].count").exists())
            .andExpect(jsonPath("$[1].word").exists())
            .andExpect(jsonPath("$[1].count").exists())

        verify(messageProcessorService, times(1)).getWordCounts()
        verify(kafkaStreamsService, never()).getWordCounts()
    }

    /**
     * getWordCounts 엔드포인트 테스트 (Kafka Streams 방식).
     */
    @Test
    fun testGetWordCountsWithStreams() {
        // given
        val wordCounts = listOf(
            WordCount("테스트", 2L),
            WordCount("메시지", 1L)
        )

        `when`(kafkaStreamsService.getWordCounts()).thenReturn(wordCounts)

        // when & then
        mockMvc.perform(get("/api/streams/word-counts"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].word").value("테스트"))
            .andExpect(jsonPath("$[0].count").value(2))
            .andExpect(jsonPath("$[1].word").value("메시지"))
            .andExpect(jsonPath("$[1].count").value(1))

        verify(kafkaStreamsService, times(1)).getWordCounts()
        verify(messageProcessorService, never()).getWordCounts()
    }

    /**
     * getWordCount 엔드포인트 테스트 (특정 단어 조회 - 존재하는 단어).
     */
    @Test
    fun testGetWordCount() {
        // given
        val wordCount = WordCount("테스트", 2L)

        `when`(kafkaStreamsService.getWordCount("테스트")).thenReturn(wordCount)

        // when & then
        mockMvc.perform(get("/api/streams/word-counts/테스트"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.word").value("테스트"))
            .andExpect(jsonPath("$.count").value(2))

        verify(kafkaStreamsService, times(1)).getWordCount("테스트")
    }

    /**
     * getWordCount 엔드포인트 테스트 (특정 단어 조회 - 존재하지 않는 단어).
     */
    @Test
    fun testGetWordCountNotFound() {
        // given
        `when`(kafkaStreamsService.getWordCount("없는단어")).thenReturn(null)

        // when & then
        mockMvc.perform(get("/api/streams/word-counts/없는단어"))
            .andExpect(status().isNotFound)

        verify(kafkaStreamsService, times(1)).getWordCount("없는단어")
    }

    /**
     * getKafkaStreamsState 엔드포인트 테스트.
     */
    @Test
    fun testGetKafkaStreamsState() {
        // given
        `when`(kafkaStreamsService.getKafkaStreamsState()).thenReturn("RUNNING")

        // when & then
        mockMvc.perform(get("/api/streams/state"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.state").value("RUNNING"))

        verify(kafkaStreamsService, times(1)).getKafkaStreamsState()
    }

    /**
     * testWordCount 엔드포인트 테스트.
     */
    @Test
    fun testWordCountEndpoint() {
        // given
        val mockSendResult = mock(SendResult::class.java) as SendResult<String, Message>

        `when`(messageService.sendMessage(any())).thenReturn(CompletableFuture.completedFuture(mockSendResult))

        // when & then
        mockMvc.perform(
            post("/api/streams/word-count-test")
                .param("text", "테스트 메시지 단어 카운트")
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.content").value("테스트 메시지 단어 카운트"))
            .andExpect(jsonPath("$.sender").value("word-count-tester"))
            .andExpect(jsonPath("$.id").exists())

        verify(messageService, times(1)).sendMessage(any())
    }

    /**
     * testUppercase 엔드포인트 테스트.
     */
    @Test
    fun testUppercaseEndpoint() {
        // given
        val mockSendResult = mock(SendResult::class.java) as SendResult<String, Message>

        `when`(messageService.sendMessage(any())).thenReturn(CompletableFuture.completedFuture(mockSendResult))

        // when & then
        mockMvc.perform(
            post("/api/streams/uppercase-test")
                .param("text", "대문자로 변환할 텍스트")
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.content").value("대문자로 변환할 텍스트"))
            .andExpect(jsonPath("$.sender").value("uppercase-tester"))
            .andExpect(jsonPath("$.id").exists())

        verify(messageService, times(1)).sendMessage(any())
    }

    /**
     * testFilter 엔드포인트 테스트.
     */
    @Test
    fun testFilterEndpoint() {
        // given
        val mockSendResult = mock(SendResult::class.java) as SendResult<String, Message>

        `when`(messageService.sendMessage(any())).thenReturn(CompletableFuture.completedFuture(mockSendResult))

        // when & then
        mockMvc.perform(
            post("/api/streams/filter-test")
                .param("text", "필터링 테스트")
        )
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.content").value("필터링 테스트"))
            .andExpect(jsonPath("$.sender").value("filter-tester"))
            .andExpect(jsonPath("$.id").exists())

        verify(messageService, times(1)).sendMessage(any())
    }
}
