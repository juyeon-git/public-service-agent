package com.publicservice.agent_system.report;

import com.publicservice.agent_system.complaint.Complaint;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface ReportRepository extends Repository<Complaint, Long> {

    /**
     * 기간 안에 접수된 민원의 처리 현황 한 줄 요약.
     * 지연 기준은 통계 API(StatisticsRepository)와 똑같이 맞춘다.
     */
    @Query(value = """
            SELECT COUNT(*) AS "totalCount",
                   COUNT(*) FILTER (WHERE c.status = 'COMPLETED') AS "completedCount",
                   COUNT(*) FILTER (WHERE c.status = 'REJECTED') AS "rejectedCount",
                   COUNT(*) FILTER (WHERE c.status IN ('RECEIVED', 'ASSIGNED', 'IN_PROGRESS')) AS "openCount",
                   COUNT(*) FILTER (WHERE (c.completed_at IS NOT NULL AND c.completed_at > c.due_at)
                                       OR (c.completed_at IS NULL AND c.due_at < :now)) AS "delayedCount",
                   CAST(AVG(CASE WHEN c.status = 'COMPLETED'
                                 THEN EXTRACT(EPOCH FROM (c.completed_at - c.received_at)) / 86400
                            END) AS DOUBLE PRECISION) AS "avgProcessingDays"
            FROM complaint c
            WHERE c.received_at >= :from
              AND c.received_at <  :to
            """, nativeQuery = true)
    MonthlySummaryRow summarize(@Param("from") LocalDateTime from,
                                @Param("to") LocalDateTime to,
                                @Param("now") LocalDateTime now);
}
