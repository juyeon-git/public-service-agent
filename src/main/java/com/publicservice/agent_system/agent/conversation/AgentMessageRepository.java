package com.publicservice.agent_system.agent.conversation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentMessageRepository extends JpaRepository<AgentMessage, Long> {

    List<AgentMessage> findByConversation_IdOrderByIdAsc(Long conversationId);

    // AI에게 보낼 최근 대화 (최신순으로 가져와서 뒤집어 사용)
    List<AgentMessage> findTop10ByConversation_IdOrderByIdDesc(Long conversationId);
}
