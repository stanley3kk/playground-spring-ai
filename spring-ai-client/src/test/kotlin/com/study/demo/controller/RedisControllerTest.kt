package com.study.demo.controller

import com.study.demo.service.redis.RedisService
import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.http.MediaType
import org.springframework.test.context.ContextConfiguration
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*

/**
 * RedisController 테스트를 위한 설정 클래스
 */
class RedisControllerTestConfig {
    
    /**
     * 테스트용 RedisService 모의 객체 생성
     */
    @Bean
    @Primary
    fun redisService(): RedisService {
        return mock(RedisService::class.java)
    }
}

/**
 * RedisController 단위 테스트
 */
@Import(RedisControllerTestConfig::class)
@ContextConfiguration(classes = [RedisController::class])
@WebMvcTest(RedisController::class)
class RedisControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var redisService: RedisService

    /**
     * setValue API 성공 테스트
     */
    @Test
    fun `setValue API 성공 테스트`() {
        // 준비
        val key = "testKey"
        val value = "testValue"
        
        `when`(redisService.setValue(key, value)).thenReturn(true)
        
        // 실행 및 검증
        mockMvc.perform(post("/api/redis/value")
                .param("key", key)
                .param("value", value)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.성공").value(true))
            .andExpect(jsonPath("$.메시지").value("Redis에 값이 성공적으로 저장되었습니다."))
            .andExpect(jsonPath("$.키").value(key))
            .andExpect(jsonPath("$.값").value(value))
        
        verify(redisService).setValue(key, value)
    }

    /**
     * setValue API 실패 테스트
     */
    @Test
    fun `setValue API 실패 테스트`() {
        // 준비
        val key = "testKey"
        val value = "testValue"
        
        `when`(redisService.setValue(key, value)).thenReturn(false)
        
        // 실행 및 검증
        mockMvc.perform(post("/api/redis/value")
                .param("key", key)
                .param("value", value)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED))
            .andExpect(status().isInternalServerError)
            .andExpect(jsonPath("$.성공").value(false))
            .andExpect(jsonPath("$.메시지").value("Redis에 값 저장 중 오류가 발생했습니다."))
            .andExpect(jsonPath("$.키").value(key))
        
        verify(redisService).setValue(key, value)
    }

    /**
     * getValue API 성공 테스트
     */
    @Test
    fun `getValue API 성공 테스트`() {
        // 준비
        val key = "testKey"
        val value = "testValue"
        
        `when`(redisService.getValue(key)).thenReturn(value)
        
        // 실행 및 검증
        mockMvc.perform(get("/api/redis/value")
                .param("key", key))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.성공").value(true))
            .andExpect(jsonPath("$.키").value(key))
            .andExpect(jsonPath("$.값").value(value))
        
        verify(redisService).getValue(key)
    }

    /**
     * getValue API 실패 테스트 (값이 없는 경우)
     */
    @Test
    fun `getValue API 실패 테스트`() {
        // 준비
        val key = "testKey"
        
        `when`(redisService.getValue(key)).thenReturn(null)
        
        // 실행 및 검증
        mockMvc.perform(get("/api/redis/value")
                .param("key", key))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.성공").value(false))
            .andExpect(jsonPath("$.메시지").value("키에 해당하는 값을 찾을 수 없습니다."))
            .andExpect(jsonPath("$.키").value(key))
        
        verify(redisService).getValue(key)
    }

    /**
     * deleteValue API 성공 테스트
     */
    @Test
    fun `deleteValue API 성공 테스트`() {
        // 준비
        val key = "testKey"
        
        `when`(redisService.deleteValue(key)).thenReturn(true)
        
        // 실행 및 검증
        mockMvc.perform(delete("/api/redis/value")
                .param("key", key))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.성공").value(true))
            .andExpect(jsonPath("$.메시지").value("Redis에서 값이 성공적으로 삭제되었습니다."))
            .andExpect(jsonPath("$.키").value(key))
        
        verify(redisService).deleteValue(key)
    }

    /**
     * deleteValue API 실패 테스트
     */
    @Test
    fun `deleteValue API 실패 테스트`() {
        // 준비
        val key = "testKey"
        
        `when`(redisService.deleteValue(key)).thenReturn(false)
        
        // 실행 및 검증
        mockMvc.perform(delete("/api/redis/value")
                .param("key", key))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.성공").value(false))
            .andExpect(jsonPath("$.메시지").value("Redis에서 값 삭제 중 오류가 발생했습니다."))
            .andExpect(jsonPath("$.키").value(key))
        
        verify(redisService).deleteValue(key)
    }
}