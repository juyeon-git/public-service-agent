package com.publicservice.agent_system.agent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 채팅 질문. 이전 대화는 화면이 보내지 않고 서버가 DB에서 꺼낸다
 * → 사용자가 "AI가 이렇게 말했었다"는 가짜 대화를 끼워 넣을 수 없음
 *
 * conversationId: 이어서 대화할 대화방 번호 (없으면 새 대화)
 */
public record AgentChatRequest(
        Long conversationId,

        @NotBlank(message = "질문을 입력하세요.")
        @Size(max = 1000, message = "질문은 1000자 이하여야 합니다.")
        String question
) {
}
