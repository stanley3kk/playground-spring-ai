package com.study.demo.service

import com.study.demo.model.Message
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.MockitoAnnotations
import org.mockito.junit.jupiter.MockitoExtension
import java.time.LocalDateTime

/**
 * MessageConsumer에 대한 단위 테스트
 */
@ExtendWith(MockitoExtension::class)
class MessageConsumerTest {

    @InjectMocks
    private lateinit var messageConsumer: MessageConsumer

    @BeforeEach
    fun setup() {
        MockitoAnnotations.openMocks(this)
    }

    /**
     * 메시지 수신 테스트
     * 
     * 이 테스트는 메시지 수신 메소드가 예외 없이 실행되는지 확인합니다.
     * 현재 MessageConsumer 클래스는 단순히 로깅만 수행하므로 복잡한 검증은 필요하지 않습니다.
     */
    @Test
    fun testListen() {
        // 테스트 데이터 준비
        val message = Message(
            id = "test-id",
            content = "테스트 메시지",
            sender = "테스트 사용자",
            timestamp = LocalDateTime.now()
        )

        // 메소드 호출 - 예외가 발생하지 않아야 함
        messageConsumer.listen(message)
        
        // 현재 구현에서는 로깅만 수행하므로 추가 검증은 필요하지 않음
        // 향후 비즈니스 로직이 추가되면 해당 로직에 대한 검증을 추가해야 함
    }
}