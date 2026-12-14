package com.publicservice.agent_system.agent.conversation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AgentConversationRepository extends JpaRepository<AgentConversation, Long> {

    // 내 대화 목록 (최근 30개)
    List<AgentConversation> findTop30ByEmployee_IdOrderByUpdatedAtDesc(Long employeeId);

    // 대화방 번호 + 소유자로 조회 → 남의 대화는 "없는 것"으로 취급
    Optional<AgentConversation> findByIdAndEmployee_Id(Long id, Long employeeId);
}
