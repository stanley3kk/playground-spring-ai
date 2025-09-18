package com.study.demo.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.reactive.function.client.WebClient

@Configuration
class OllamaClientConfig {

    @Value("\${spring.ai.ollama.base-url}")
    lateinit var ollamaBaseUrl: String

    @Bean
    fun webClient(): WebClient {
        return WebClient.builder()
            .baseUrl(ollamaBaseUrl)
            .build()
    }

    @Bean
    fun ollamaClient(webClient: WebClient): OllamaClient {
        return OllamaClient(webClient)
    }
}
