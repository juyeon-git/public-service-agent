package com.publicservice.agent_system.report;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 월간 보고서 = DB 숫자(data) + AI 작성 의견(aiAnalysis)
 *  - keyFacts: AI에게 준 핵심 사실 (서버가 계산해 문장으로 만든 것)
 *  - aiWarnings: AI 의견에 데이터에 없는 숫자가 있으면 경고 (자동 검증)
 *  - aiAnalysis가 null이면 AI 호출 실패 → aiError에 사유. 숫자 부분은 그대로 사용 가능
 */
public record MonthlyReportResponse(
        MonthlyReportData data,
        List<String> keyFacts,
        String aiAnalysis,
        List<String> aiWarnings,
        String aiError,
        String generatedBy,
        LocalDateTime generatedAt
) {
}
