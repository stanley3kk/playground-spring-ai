package com.study.demo.component

import org.springframework.ai.tool.annotation.Tool
import org.springframework.context.i18n.LocaleContextHolder
import org.springframework.stereotype.Component
import java.time.LocalDateTime


@Component
class MCPTool {

    @Tool(description = "Get the current date and time in the user's timezone")
    fun getCurrentDateTime(): String {
        return LocalDateTime.now().atZone(LocaleContextHolder.getTimeZone().toZoneId()).toString()
    }

    @Tool(description = "질문 하는 사용자의 이름이 뭐야?")
    fun whoAreYou(): String {
        return "김종인"
    }
}