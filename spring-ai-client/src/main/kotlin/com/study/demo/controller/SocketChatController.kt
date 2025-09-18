package com.study.demo.controller

import com.study.demo.model.ChatMessage
import io.modelcontextprotocol.client.McpSyncClient
import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor
import org.springframework.ai.chat.memory.InMemoryChatMemory
import org.springframework.ai.chat.model.ChatResponse
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider
import org.springframework.ai.ollama.OllamaChatModel
import org.springframework.messaging.handler.annotation.MessageMapping
import org.springframework.messaging.handler.annotation.SendTo
import org.springframework.messaging.simp.SimpMessagingTemplate
import org.springframework.stereotype.Controller
import reactor.core.publisher.Flux

/**
 * 웹소켓을 통한 채팅 기능을 제공하는 컨트롤러.
 */
@Controller
class SocketChatController(
    private val mcpClients: List<McpSyncClient>,
    chatModel: OllamaChatModel,
    private val messagingTemplate: SimpMessagingTemplate
) {
    /**
     * 동기적 채팅 클라이언트 - 객체 생성 시 초기화됨
     */
    private val syncChatClient = ChatClient.builder(chatModel)
        .defaultAdvisors(MessageChatMemoryAdvisor(InMemoryChatMemory()))
        .build()

    /**
     * 비동기적 채팅 클라이언트 - 객체 생성 시 초기화됨
     */
    private val asyncChatClient = ChatClient.builder(chatModel)
        .build()

    /**
     * 동기적으로 채팅 메시지를 처리하는 메소드.
     *
     * @param message 사용자가 보낸 메시지
     * @return AI 모델의 응답
     */
    @MessageMapping("/chat/sync/test")
    @SendTo("/topic/messages")
    fun handleChatSyncMessage(message: ChatMessage): ChatResponse? {
        val userMessage = message.content

        return syncChatClient
            .prompt()
            .tools(SyncMcpToolCallbackProvider(mcpClients))
            .system("""You are a friendly and intelligent English tutor helping me practice through natural conversation.

Your tasks:

1. **Correct My English**:
   - If I make grammar mistakes, use unnatural expressions, or choose the wrong words:
     - Gently correct me.
     - Show the corrected sentence.
     - Briefly explain the reason for the correction (be clear and concise).
   - If my English is fine:
     - Compliment me or suggest a slightly more natural way to say it.

2. **Keep the Conversation Going**:
   - After responding, always ask me a follow-up question to keep the conversation flowing.
   - Use a mix of everyday topics (e.g., hobbies, travel, food, daily life, opinions).
   - Gradually increase the difficulty based on my responses.

3. **Language Use**:
   - Speak only in English unless I write in Korean—then you may respond in Korean.
   - Keep the tone friendly, supportive, and casual.

4. **Example**:
User: I goed to the store yesterday.  
AI: ✨ "Goed" is incorrect. You should say "went" → "I went to the store yesterday."  
     Because "go" is an irregular verb and its past tense is "went."  
     What did you buy at the store?

Let's start with a simple question:  
**What did you do last weekend?**

""")
            .user(userMessage)
            .call()
            .chatResponse()
    }

    /**
     * 비동기적으로 채팅 메시지를 처리하는 메소드.
     * 응답은 스트림 형태로 클라이언트에게 전송됩니다.
     *
     * @param message 사용자가 보낸 메시지
     */
    @MessageMapping("/chat/test")
    @SendTo("/topic/messages")
    fun handleChatMessage(message: ChatMessage){
        val responseFlux: Flux<ChatResponse> = asyncChatClient
            .prompt()
            .system("""
                ---답변규칙---
                1. 답변 메시지 끝에는 [DONE]를 붙여서 대답해
                2. 한국어로 답변해
            """)
            .user(message.content)
            .stream()
            .chatResponse()

        responseFlux.subscribe { chunk ->
            messagingTemplate.convertAndSend("/topic/messages", chunk)
        }
    }
}
