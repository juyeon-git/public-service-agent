package com.publicservice.agent_system.agent;

import java.util.List;

/** AI 답변 + 대화방 번호 + 답변을 만들려고 사용한 도구 목록 (어떤 데이터를 근거로 답했는지 화면에 표시) */
public record AgentChatResponse(Long conversationId, String answer, List<ToolCallLog> toolCalls) {

    public record ToolCallLog(String name, String arguments, boolean success) {
    }
}
