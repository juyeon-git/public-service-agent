package com.publicservice.agent_system.agent.tool;

import com.publicservice.agent_system.complaint.ComplaintService;
import com.publicservice.agent_system.complaint.ComplaintStatus;
import com.publicservice.agent_system.global.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ComplaintSearchTool implements AgentTool {

    private static final int MAX_LIMIT = 20;      // 한 번에 AI에게 넘기는 양을 제한

    private final ComplaintService complaintService;

    @Override
    public String name() {
        return "search_complaints";
    }

    @Override
    public String description() {
        return "민원 목록을 최신 접수순으로 조회한다. 상태로 거를 수 있다. 전체 건수(totalCount)와 최대 20건의 목록을 돌려준다. "
                + "상태: RECEIVED=접수, ASSIGNED=배정, IN_PROGRESS=처리중, COMPLETED=완료, REJECTED=반려";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "status", Map.of("type", "string",
                                "enum", Arrays.stream(ComplaintStatus.values()).map(Enum::name).toList(),
                                "description", "생략하면 전체 상태"),
                        "limit", Map.of("type", "integer", "description", "가져올 건수 (1~20, 기본 10)")));
    }

    @Override
    public Object execute(Map<String, Object> args) {
        String statusText = ToolArgs.optionalString(args, "status");
        ComplaintStatus status = null;
        if (statusText != null) {
            try {
                status = ComplaintStatus.valueOf(statusText);
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("INVALID_TOOL_ARGUMENT", "없는 상태 코드입니다: " + statusText);
            }
        }
        int limit = ToolArgs.optionalInt(args, "limit", 10, 1, MAX_LIMIT);

        var page = complaintService.findPage(status, 0, limit);         // 필요한 건수만 DB에서 가져옴
        List<ComplaintSummary> items = page.content().stream().map(ComplaintSummary::from).toList();
        return Map.of("totalCount", page.totalElements(), "items", items);
    }
}
