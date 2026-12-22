package com.publicservice.agent_system.agent.conversation;

import com.publicservice.agent_system.agent.AgentChatResponse.Source;
import com.publicservice.agent_system.agent.AgentChatResponse.ToolCallLog;

import java.time.LocalDateTime;
import java.util.List;

/** role: 화면에서 쓰기 쉽게 소문자 (user / assistant) */
public record AgentMessageResponse(Long id, String role, String content,
                                   List<ToolCallLog> toolCalls, List<Source> sources, LocalDateTime createdAt) {
}
