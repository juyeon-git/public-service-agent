package com.publicservice.agent_system.agent.tool;

import com.publicservice.agent_system.complaint.ComplaintResponse;

import java.time.LocalDateTime;

/**
 * AI에게 보내는 민원 정보.
 * 외부 AI 서비스로 나가는 데이터이므로 신청인 이름과 민원 본문(개인정보가 섞일 수 있음)은 넣지 않는다.
 */
public record ComplaintSummary(
        Long id,
        String title,
        String status,
        String serviceType,
        String department,
        String assignee,
        LocalDateTime receivedAt,
        LocalDateTime dueAt,
        LocalDateTime completedAt,
        boolean delayed
) {
    public static ComplaintSummary from(ComplaintResponse r) {
        return new ComplaintSummary(r.id(), r.title(), r.statusLabel(), r.serviceTypeName(),
                r.departmentName() == null ? "미배정" : r.departmentName(),
                r.assigneeName() == null ? "미배정" : r.assigneeName(),
                r.receivedAt(), r.dueAt(), r.completedAt(), r.delayed());
    }
}
