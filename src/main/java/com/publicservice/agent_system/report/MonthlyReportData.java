package com.publicservice.agent_system.report;

import com.publicservice.agent_system.agent.tool.ComplaintSummary;
import com.publicservice.agent_system.statistics.DelayStatResponse;

import java.time.LocalDate;
import java.util.List;

/**
 * 월간 보고서의 "숫자" 부분. 전부 DB에서 계산한다 (AI가 만든 숫자는 하나도 없음).
 * previous*: 전월 대비 비교용
 */
public record MonthlyReportData(
        String month,                  // 2026-11
        LocalDate from,
        LocalDate to,                  // 포함하지 않음
        Summary summary,
        Summary previousSummary,
        List<DelayStatResponse> byDepartment,
        List<DelayStatResponse> byServiceType,
        List<ComplaintSummary> overdueNow     // 이 달에 접수된 민원 중, 작성 시점에 기한을 넘긴 미완료 민원
) {
    public record Summary(long totalCount, long completedCount, long rejectedCount, long openCount,
                          long delayedCount, double delayRate, Double avgProcessingDays) {

        static Summary from(MonthlySummaryRow row) {
            long total = row.getTotalCount();
            double rate = total == 0 ? 0.0 : Math.round(row.getDelayedCount() * 1000.0 / total) / 10.0;
            Double avg = row.getAvgProcessingDays() == null ? null : Math.round(row.getAvgProcessingDays() * 10) / 10.0;
            return new Summary(total, row.getCompletedCount(), row.getRejectedCount(), row.getOpenCount(),
                    row.getDelayedCount(), rate, avg);
        }
    }
}
