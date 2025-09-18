package com.study.demo.config

import org.springframework.web.reactive.function.client.WebClient

class OllamaClient(private val webClient: WebClient) {

    fun getEmbedding(modelName: String, text: String): List<Float> {
        // 실제 Ollama API 호출 구현 (예시)
        val response = webClient.post()
            .uri("/embed")
            .bodyValue(mapOf("model" to modelName, "text" to text))
            .retrieve()
            .bodyToMono(OllamaEmbeddingResponse::class.java)
            .block() ?: throw RuntimeException("Ollama embedding API error")

        return response.embedding
    }

    // batch 임베딩 메서드 등 필요하면 추가
}

data class OllamaEmbeddingResponse(val embedding: List<Float>)
