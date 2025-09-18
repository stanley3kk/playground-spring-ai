package com.study.demo.config

import com.study.demo.component.MCPTool
import org.springframework.ai.tool.ToolCallbackProvider
import org.springframework.ai.tool.method.MethodToolCallbackProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class MCPServerConfig {

    @Bean
    fun mcpService(mcpService: MCPTool?): ToolCallbackProvider {
        return MethodToolCallbackProvider.builder().toolObjects(mcpService).build()
    }
}