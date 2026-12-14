package com.publicservice.agent_system.agent.conversation;

import com.publicservice.agent_system.employee.Employee;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** AI 대화방. 직원 본인만 볼 수 있다 */
@Entity
@Table(name = "agent_conversation")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AgentConversation {

    private static final int TITLE_MAX = 40;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "conversation_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /** 첫 질문으로 대화방을 만든다. 제목은 첫 질문 앞부분 */
    public static AgentConversation start(Employee employee, String firstQuestion, LocalDateTime now) {
        AgentConversation c = new AgentConversation();
        c.employee = employee;
        String oneLine = firstQuestion.replaceAll("\\s+", " ").trim();
        c.title = oneLine.length() > TITLE_MAX ? oneLine.substring(0, TITLE_MAX) + "…" : oneLine;
        c.createdAt = now;
        c.updatedAt = now;
        return c;
    }

    /** 새 메시지가 오가면 최근 대화로 올라오도록 */
    public void touch(LocalDateTime now) {
        this.updatedAt = now;
    }
}
