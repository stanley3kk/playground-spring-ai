package com.study.demo.service.redis

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.core.ValueOperations
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * RedisService 단위 테스트
 */
@ExtendWith(MockitoExtension::class)
class RedisServiceTest {

    @Mock
    private lateinit var redisTemplate: RedisTemplate<String, String>

    @Mock
    private lateinit var valueOperations: ValueOperations<String, String>

    @InjectMocks
    private lateinit var redisService: RedisService

    /**
     * setValue 메서드 성공 케이스 테스트
     */
    @Test
    fun `setValue 성공 테스트`() {
        // 준비
        val key = "testKey"
        val value = "testValue"

        `when`(redisTemplate.opsForValue()).thenReturn(valueOperations)
        doNothing().`when`(valueOperations).set(key, value)

        // 실행
        val result = redisService.setValue(key, value)

        // 검증
        assertTrue(result)
        verify(redisTemplate).opsForValue()
        verify(valueOperations).set(key, value)
    }

    /**
     * setValue 메서드 실패 케이스 테스트
     */
    @Test
    fun `setValue 실패 테스트`() {
        // 준비
        val key = "testKey"
        val value = "testValue"

        `when`(redisTemplate.opsForValue()).thenThrow(RuntimeException("테스트 예외"))

        // 실행
        val result = redisService.setValue(key, value)

        // 검증
        assertFalse(result)
        verify(redisTemplate).opsForValue()
    }

    /**
     * getValue 메서드 성공 케이스 테스트
     */
    @Test
    fun `getValue 성공 테스트`() {
        // 준비
        val key = "testKey"
        val expectedValue = "testValue"

        `when`(redisTemplate.opsForValue()).thenReturn(valueOperations)
        `when`(valueOperations.get(key)).thenReturn(expectedValue)

        // 실행
        val result = redisService.getValue(key)

        // 검증
        assertEquals(expectedValue, result)
        verify(redisTemplate).opsForValue()
        verify(valueOperations).get(key)
    }

    /**
     * getValue 메서드 실패 케이스 테스트
     */
    @Test
    fun `getValue 실패 테스트`() {
        // 준비
        val key = "testKey"

        `when`(redisTemplate.opsForValue()).thenThrow(RuntimeException("테스트 예외"))

        // 실행
        val result = redisService.getValue(key)

        // 검증
        assertEquals(null, result)
        verify(redisTemplate).opsForValue()
    }

    /**
     * deleteValue 메서드 성공 케이스 테스트
     */
    @Test
    fun `deleteValue 성공 테스트`() {
        // 준비
        val key = "testKey"

        doReturn(1L).`when`(redisTemplate).delete(key)

        // 실행
        val result = redisService.deleteValue(key)

        // 검증
        assertTrue(result)
        verify(redisTemplate).delete(key)
    }

    /**
     * deleteValue 메서드 실패 케이스 테스트
     */
    @Test
    fun `deleteValue 실패 테스트`() {
        // 준비
        val key = "testKey"

        `when`(redisTemplate.delete(key)).thenThrow(RuntimeException("테스트 예외"))

        // 실행
        val result = redisService.deleteValue(key)

        // 검증
        assertFalse(result)
        verify(redisTemplate).delete(key)
    }
}
