package com.publicservice.agent_system.agent.tool;

import com.publicservice.agent_system.complaint.ComplaintService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ComplaintDetailTool implements AgentTool {

    private final ComplaintService complaintService;

    @Override
    public String name() {
        return "get_complaint_detail";
    }

    @Override
    public String description() {
        return "민원 번호로 민원 한 건의 상태, 담당 부서·담당자, 처리기한, 지연 여부, 처리 이력을 조회한다.";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "complaint_id", Map.of("type", "integer", "description", "민원 번호")),
                "required", List.of("complaint_id"));
    }

    @Override
    public Object execute(Map<String, Object> args) {
        Long id = ToolArgs.requiredLong(args, "complaint_id");
        var complaint = ComplaintSummary.from(complaintService.findById(id));   // 없으면 NotFoundException
        var histories = complaintService.findHistories(id).stream()
                .map(h -> Map.of(
                        "status", h.toStatusLabel(),
                        "changedBy", h.changedByName() == null ? "시스템" : h.changedByName(),
                        "changedAt", h.changedAt().toString(),
                        "memo", h.memo() == null ? "" : h.memo()))
                .toList();
        return Map.of("complaint", complaint, "histories", histories);
    }
}
