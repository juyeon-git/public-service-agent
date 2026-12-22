package com.publicservice.agent_system.agent;

import java.util.List;

/**
 * AI 답변 + 대화방 번호 + 답변 근거
 *  - toolCalls: 답변을 만들려고 사용한 도구
 *  - sources: 답변에 사용한 업무 문서 조각 (출처)
 */
public record AgentChatResponse(Long conversationId, String answer, List<ToolCallLog> toolCalls, List<Source> sources) {

    public record ToolCallLog(String name, String arguments, boolean success) {
    }

    public record Source(String title, String section, String content, double similarity) {
    }
}
