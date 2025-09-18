package com.study.demo.service

import com.study.demo.model.WordCount
import org.apache.kafka.streams.KafkaStreams
import org.apache.kafka.streams.StoreQueryParameters
import org.apache.kafka.streams.state.QueryableStoreTypes
import org.apache.kafka.streams.state.ReadOnlyKeyValueStore
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.kafka.config.StreamsBuilderFactoryBean
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * KafkaStreamsService 단위 테스트
 */
@ExtendWith(MockitoExtension::class)
class KafkaStreamsServiceTest {

    @Mock
    private lateinit var streamsBuilderFactoryBean: StreamsBuilderFactoryBean

    @Mock
    private lateinit var kafkaStreams: KafkaStreams

    @Mock
    private lateinit var wordCountStore: ReadOnlyKeyValueStore<String, Long>

    @InjectMocks
    private lateinit var kafkaStreamsService: KafkaStreamsService

    @BeforeEach
    fun setup() {
        `when`(streamsBuilderFactoryBean.kafkaStreams).thenReturn(kafkaStreams)
        `when`(kafkaStreams.state()).thenReturn(KafkaStreams.State.RUNNING)
    }

    /**
     * getWordCounts 메서드 테스트
     * 정상적으로 단어 카운트 목록을 반환하는지 확인합니다.
     */
    @Test
    fun `단어 카운트 목록 조회 테스트`() {
        // Given
        val keyValueIterator = mock(org.apache.kafka.streams.state.KeyValueIterator::class.java) as org.apache.kafka.streams.state.KeyValueIterator<String, Long>
        val keyValue1 = mock(org.apache.kafka.streams.KeyValue::class.java) as org.apache.kafka.streams.KeyValue<String, Long>
        val keyValue2 = mock(org.apache.kafka.streams.KeyValue::class.java) as org.apache.kafka.streams.KeyValue<String, Long>

        `when`(keyValue1.key).thenReturn("hello")
        `when`(keyValue1.value).thenReturn(3L)
        `when`(keyValue2.key).thenReturn("world")
        `when`(keyValue2.value).thenReturn(2L)

        `when`(keyValueIterator.hasNext()).thenReturn(true, true, false)
        `when`(keyValueIterator.next()).thenReturn(keyValue1, keyValue2)

        `when`(kafkaStreams.store(any(StoreQueryParameters::class.java))).thenReturn(wordCountStore)
        `when`(wordCountStore.all()).thenReturn(keyValueIterator)

        // When
        val result = kafkaStreamsService.getWordCounts()

        // Then
        assertEquals(2, result.size)
        assertEquals("hello", result[0].word)
        assertEquals(3L, result[0].count)
        assertEquals("world", result[1].word)
        assertEquals(2L, result[1].count)

        verify(keyValueIterator).close()
    }

    /**
     * getWordCount 메서드 테스트
     * 존재하는 단어의 카운트를 정상적으로 반환하는지 확인합니다.
     */
    @Test
    fun `특정 단어 카운트 조회 테스트 - 존재하는 단어`() {
        // Given
        `when`(kafkaStreams.store(any(StoreQueryParameters::class.java))).thenReturn(wordCountStore)
        `when`(wordCountStore.get("hello")).thenReturn(3L)

        // When
        val result = kafkaStreamsService.getWordCount("hello")

        // Then
        assertEquals("hello", result?.word)
        assertEquals(3L, result?.count)
    }

    /**
     * getWordCount 메서드 테스트
     * 존재하지 않는 단어에 대해 null을 반환하는지 확인합니다.
     */
    @Test
    fun `특정 단어 카운트 조회 테스트 - 존재하지 않는 단어`() {
        // Given
        `when`(kafkaStreams.store(any(StoreQueryParameters::class.java))).thenReturn(wordCountStore)
        `when`(wordCountStore.get("nonexistent")).thenReturn(null)

        // When
        val result = kafkaStreamsService.getWordCount("nonexistent")

        // Then
        assertNull(result)
    }

    /**
     * getKafkaStreamsState 메서드 테스트
     * Kafka Streams 상태를 정상적으로 반환하는지 확인합니다.
     */
    @Test
    fun `Kafka Streams 상태 조회 테스트`() {
        // Given
        `when`(kafkaStreams.state()).thenReturn(KafkaStreams.State.RUNNING)

        // When
        val result = kafkaStreamsService.getKafkaStreamsState()

        // Then
        assertEquals("RUNNING", result)
    }

    /**
     * Kafka Streams가 초기화되지 않은 경우 테스트
     */
    @Test
    fun `Kafka Streams가 초기화되지 않은 경우 테스트`() {
        // Given
        `when`(streamsBuilderFactoryBean.kafkaStreams).thenReturn(null)

        // When
        val result = kafkaStreamsService.getKafkaStreamsState()

        // Then
        assertEquals("NOT_INITIALIZED", result)
    }
}