package com.publicservice.agent_system.agent.tool;

import com.publicservice.agent_system.statistics.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class OverdueComplaintsTool implements AgentTool {

    private final StatisticsService statisticsService;

    @Override
    public String name() {
        return "get_overdue_complaints";
    }

    @Override
    public String description() {
        return "현재 시점 기준으로 처리기한이 지났는데 아직 완료되지 않은 민원 목록을 조회한다.";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of("type", "object", "properties", Map.of());
    }

    @Override
    public Object execute(Map<String, Object> args) {
        var items = statisticsService.overdueComplaints().stream().map(ComplaintSummary::from).toList();
        return Map.of("count", items.size(), "items", items);
    }
}
