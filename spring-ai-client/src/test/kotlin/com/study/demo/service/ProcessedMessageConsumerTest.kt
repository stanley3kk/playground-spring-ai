package com.study.demo.service

import com.study.demo.model.Message
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.MockitoAnnotations
import org.mockito.junit.jupiter.MockitoExtension
import java.time.LocalDateTime
import java.util.UUID

/**
 * ProcessedMessageConsumer에 대한 단위 테스트
 */
@ExtendWith(MockitoExtension::class)
class ProcessedMessageConsumerTest {

    @InjectMocks
    private lateinit var processedMessageConsumer: ProcessedMessageConsumer

    @BeforeEach
    fun setup() {
        MockitoAnnotations.openMocks(this)
    }

    /**
     * 대문자 변환된 메시지 수신 테스트
     * 
     * 이 테스트는 대문자 변환된 메시지 수신 메소드가 예외 없이 실행되는지 확인합니다.
     */
    @Test
    fun testListenUppercase() {
        // 테스트 데이터 준비
        val message = Message(
            id = UUID.randomUUID().toString(),
            content = "대문자로 변환된 메시지",
            sender = "테스트 사용자",
            timestamp = LocalDateTime.now()
        )

        // 메소드 호출 - 예외가 발생하지 않아야 함
        processedMessageConsumer.listenUppercase(message)
        
        // 현재 구현에서는 로깅만 수행하므로 추가 검증은 필요하지 않음
    }

    /**
     * 필터링된 메시지 수신 테스트
     * 
     * 이 테스트는 필터링된 메시지 수신 메소드가 예외 없이 실행되는지 확인합니다.
     */
    @Test
    fun testListenFiltered() {
        // 테스트 데이터 준비
        val message = Message(
            id = UUID.randomUUID().toString(),
            content = "필터링된 메시지",
            sender = "테스트 사용자",
            timestamp = LocalDateTime.now()
        )

        // 메소드 호출 - 예외가 발생하지 않아야 함
        processedMessageConsumer.listenFiltered(message)
        
        // 현재 구현에서는 로깅만 수행하므로 추가 검증은 필요하지 않음
    }

    /**
     * 단어 카운트 결과 수신 테스트
     * 
     * 이 테스트는 단어 카운트 결과 수신 메소드가 예외 없이 실행되는지 확인합니다.
     */
    @Test
    fun testListenWordCount() {
        // 테스트 데이터 준비
        val wordCountJson = "{\"word\":\"테스트\",\"count\":2,\"timestamp\":1620000000000}"

        // 메소드 호출 - 예외가 발생하지 않아야 함
        processedMessageConsumer.listenWordCount(wordCountJson)
        
        // 현재 구현에서는 로깅만 수행하므로 추가 검증은 필요하지 않음
    }
}