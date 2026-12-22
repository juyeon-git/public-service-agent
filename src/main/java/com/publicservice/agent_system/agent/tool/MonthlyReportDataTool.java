package com.publicservice.agent_system.agent.tool;

import com.publicservice.agent_system.report.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/** 채팅에서 "11월 처리 현황 요약해줘" 같은 질문에 쓰는 도구 (보고서의 숫자 부분을 그대로 재사용) */
@Component
@RequiredArgsConstructor
public class MonthlyReportDataTool implements AgentTool {

    private final ReportService reportService;

    @Override
    public String name() {
        return "get_monthly_report_data";
    }

    @Override
    public String description() {
        return "한 달 동안 접수된 민원의 처리 현황(접수·완료·반려·미완료·지연 건수, 지연율, 평균 처리 일수, 전월 비교), "
                + "부서별·업무 유형별 지연 통계, 현재 기한 초과 민원을 한 번에 조회한다. 월간 현황 요약이나 보고서 요청에 사용한다.";
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "month", Map.of("type", "string", "description", "YYYY-MM (생략하면 지난달)")),
                "required", List.of());
    }

    @Override
    public Object execute(Map<String, Object> args) {
        return reportService.collect(ToolArgs.optionalString(args, "month"));
    }
}
