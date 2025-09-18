package com.study.demo.chat

import com.study.demo.controller.SocketChatController
import io.modelcontextprotocol.client.McpSyncClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.model.ChatResponse
import org.springframework.ai.ollama.OllamaChatModel
import org.springframework.messaging.simp.SimpMessagingTemplate
import org.springframework.test.util.ReflectionTestUtils
import reactor.core.publisher.Flux
import org.junit.jupiter.api.Assertions.assertEquals

/**
 * SocketChatController에 대한 단위 테스트
 */
@ExtendWith(MockitoExtension::class)
class SocketChatControllerTest {

    @Mock
    private lateinit var mcpClients: List<McpSyncClient>

    @Mock
    private lateinit var chatModel: OllamaChatModel

    @Mock
    private lateinit var messagingTemplate: SimpMessagingTemplate

    @InjectMocks
    private lateinit var socketChatController: SocketChatController

    /**
     * 컨트롤러 초기화 테스트
     * 
     * 이 테스트는 컨트롤러가 의존성 주입을 통해 올바르게 초기화되는지 확인합니다.
     */
    @Test
    fun testControllerInitialization() {
        // 의존성이 올바르게 주입되었는지 확인
        val injectedChatModel = ReflectionTestUtils.getField(socketChatController, "chatModel")
        val injectedMessagingTemplate = ReflectionTestUtils.getField(socketChatController, "messagingTemplate")
        val injectedMcpClients = ReflectionTestUtils.getField(socketChatController, "mcpClients")

        assert(injectedChatModel == chatModel)
        assert(injectedMessagingTemplate == messagingTemplate)
        assert(injectedMcpClients == mcpClients)
    }

    /**
     * ChatClient 초기화 테스트
     * 
     * 이 테스트는 ChatClient 객체들이 컨트롤러 생성 시 올바르게 초기화되는지 확인합니다.
     */
    @Test
    fun testChatClientInitialization() {
        // ChatClient 객체들이 초기화되었는지 확인
        val syncChatClient = ReflectionTestUtils.getField(socketChatController, "syncChatClient")
        val asyncChatClient = ReflectionTestUtils.getField(socketChatController, "asyncChatClient")

        assert(syncChatClient != null)
        assert(asyncChatClient != null)
    }

    /**
     * handleChatSyncMessage 메소드 테스트
     * 
     * 이 테스트는 동기적 채팅 메시지 처리 메소드가 존재하는지 확인합니다.
     * 실제 ChatClient 호출은 모킹하지 않고 메소드가 존재하는지만 확인합니다.
     */
    @Test
    fun testHandleChatSyncMessageExists() {
        // 메소드가 존재하는지 확인
        val method = SocketChatController::class.java.getDeclaredMethod("handleChatSyncMessage", com.study.demo.model.ChatMessage::class.java)
        assertEquals(ChatResponse::class.java, method.returnType)
    }

    /**
     * handleChatMessage 메소드 테스트
     * 
     * 이 테스트는 비동기적 채팅 메시지 처리 메소드가 존재하는지 확인합니다.
     * 실제 ChatClient 호출은 모킹하지 않고 메소드가 존재하는지만 확인합니다.
     */
    @Test
    fun testHandleChatMessageExists() {
        // 메소드가 존재하는지 확인
        val method = SocketChatController::class.java.getDeclaredMethod("handleChatMessage", String::class.java)
        assertEquals(Unit::class.java, method.returnType)
    }
}
