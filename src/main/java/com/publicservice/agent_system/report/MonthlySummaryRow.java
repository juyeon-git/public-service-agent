package com.publicservice.agent_system.report;

/** 월간 요약 집계 결과 (Native Query 인터페이스 프로젝션) */
public interface MonthlySummaryRow {
    long getTotalCount();

    long getCompletedCount();

    long getRejectedCount();

    long getOpenCount();

    long getDelayedCount();

    Double getAvgProcessingDays();
}
