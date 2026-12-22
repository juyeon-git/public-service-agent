package com.publicservice.agent_system.agent.tool;

import com.publicservice.agent_system.statistics.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class OverdueComplaintsTool implements AgentTool {

    private static final int MAX_ITEMS = 20;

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
        var all = statisticsService.overdueComplaints();
        var items = all.stream().limit(MAX_ITEMS).map(ComplaintSummary::from).toList();   // AI에게는 기한이 오래된 20건만
        return Map.of("count", all.size(), "items", items);
    }
}
