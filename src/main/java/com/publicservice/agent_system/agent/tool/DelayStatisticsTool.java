package com.publicservice.agent_system.agent.tool;

import com.publicservice.agent_system.statistics.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** 지연 통계 도구 → 이미 만든 통계 API(StatisticsService)를 그대로 재사용 */
@Component
@RequiredArgsConstructor
public class DelayStatisticsTool implements AgentTool {

    private final StatisticsService statisticsService;

    @Override
    public String name() {
        return "get_delay_statistics";
    }

    @Override
    public String description() {
        return "부서별 또는 업무 유형별 민원 처리 지연 통계(전체 건수, 지연 건수, 지연율%, 완료 건 평균 처리 일수)를 조회한다. "
                + "기간은 접수일 기준이며 from 이상 to 미만이다. 기간을 모두 생략하면 지난달 통계를 돌려준다.";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "group_by", Map.of("type", "string", "enum", List.of("department", "service_type"),
                                "description", "department=부서별, service_type=업무 유형별"),
                        "from", Map.of("type", "string", "description", "시작일(포함), YYYY-MM-DD"),
                        "to", Map.of("type", "string", "description", "종료일(포함하지 않음), YYYY-MM-DD")),
                "required", List.of("group_by"));
    }

    @Override
    public Object execute(Map<String, Object> args) {
        LocalDate from = ToolArgs.optionalDate(args, "from");
        LocalDate to = ToolArgs.optionalDate(args, "to");
        return "service_type".equals(ToolArgs.optionalString(args, "group_by"))
                ? statisticsService.delaysByServiceType(from, to)
                : statisticsService.delaysByDepartment(from, to);
    }
}
