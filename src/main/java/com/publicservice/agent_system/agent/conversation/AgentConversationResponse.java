package com.publicservice.agent_system.agent.conversation;

import java.time.LocalDateTime;

public record AgentConversationResponse(Long id, String title, LocalDateTime updatedAt) {

    public static AgentConversationResponse from(AgentConversation c) {
        return new AgentConversationResponse(c.getId(), c.getTitle(), c.getUpdatedAt());
    }
}
