package com.study.demo.config

import io.micrometer.observation.ObservationRegistry
import org.springframework.ai.ollama.OllamaEmbeddingModel
import org.springframework.ai.ollama.api.OllamaApi
import org.springframework.ai.ollama.api.OllamaOptions
import org.springframework.ai.ollama.management.ModelManagementOptions
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class EmbeddingModelConfig {

    @Value("\${spring.ai.ollama.base-url}") // application.yml에서 값 가져오기
    private lateinit var ollamaBaseUrl: String

    @Bean
    fun embeddingModel(): OllamaEmbeddingModel {
        val ollamaApi =  OllamaApi(ollamaBaseUrl)
        return OllamaEmbeddingModel(
            ollamaApi,
            OllamaOptions.builder().model("jeffh/intfloat-multilingual-e5-large:f16").build(),
            ObservationRegistry.NOOP,
            ModelManagementOptions.defaults()
        )
    }
}
