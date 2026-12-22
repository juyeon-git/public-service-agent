package com.publicservice.agent_system.agent.conversation;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "agent_message")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AgentMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "message_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private AgentConversation conversation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AgentMessageRole role;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "tool_calls", columnDefinition = "TEXT")
    private String toolCallsJson;       // AI가 사용한 도구 기록 (JSON 문자열)

    @Column(name = "sources", columnDefinition = "TEXT")
    private String sourcesJson;         // 답변의 출처 문서 (JSON 문자열)

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public static AgentMessage of(AgentConversation conversation, AgentMessageRole role,
                                  String content, String toolCallsJson, String sourcesJson, LocalDateTime now) {
        AgentMessage m = new AgentMessage();
        m.conversation = conversation;
        m.role = role;
        m.content = content;
        m.toolCallsJson = toolCallsJson;
        m.sourcesJson = sourcesJson;
        m.createdAt = now;
        return m;
    }
}
