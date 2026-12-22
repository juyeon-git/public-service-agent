package com.publicservice.agent_system.report;

import com.publicservice.agent_system.agent.tool.ComplaintSummary;
import com.publicservice.agent_system.statistics.DelayStatResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("월간 보고서: 핵심 사실 작성과 AI 숫자 검증")
class ReportServiceTest {

    private MonthlyReportData september() {
        var summary = new MonthlyReportData.Summary(9, 7, 1, 1, 5, 55.6, 10.5);
        var previous = new MonthlyReportData.Summary(0, 0, 0, 0, 0, 0.0, null);
        var byDept = List.of(
                new DelayStatResponse("장학지원부", 4, 2, 50.0, 6.7),
                new DelayStatResponse("고객지원부", 1, 1, 100.0, 38.6),
                new DelayStatResponse("보증심사부", 2, 1, 50.0, 8.3));
        var byType = List.of(
                new DelayStatResponse("전기요금 이의신청", 1, 1, 100.0, 38.6),
                new DelayStatResponse("학자금 대출 상담", 1, 1, 100.0, 6.8),
                new DelayStatResponse("장학금 신청", 3, 1, 33.3, 6.6));
        var overdue = List.of(new ComplaintSummary(8L, "보증 한도 문의", "처리중", "보증 상담", "보증심사부", "박민수",
                LocalDateTime.of(2026, 9, 28, 10, 0), LocalDateTime.of(2026, 10, 8, 10, 0), null, true));
        return new MonthlyReportData("2026-09", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 10, 1),
                summary, previous, byDept, byType, overdue);
    }

    @Test
    @DisplayName("지연율이 가장 높은 부서는 서버가 계산해서 핵심 사실에 넣는다")
    void topDepartmentFact() {
        List<String> facts = ReportService.keyFacts(september());

        assertTrue(facts.contains("지연율이 가장 높은 부서: 고객지원부 100.0% (1건 중 1건 지연)"));
        assertTrue(facts.stream().noneMatch(f -> f.contains("가장 높은 부서") && f.contains("보증심사부")),
                "50%인 보증심사부는 '가장 높은 부서'에 들어가면 안 된다");
    }

    @Test
    @DisplayName("최댓값이 같은 항목이 여러 개면 모두 넣는다")
    void tiedTopServiceTypes() {
        String fact = ReportService.keyFacts(september()).stream()
                .filter(f -> f.startsWith("지연율이 가장 높은 업무 유형"))
                .findFirst().orElseThrow();

        assertTrue(fact.contains("전기요금 이의신청"));
        assertTrue(fact.contains("학자금 대출 상담"));
    }

    @Test
    @DisplayName("AI 문장에 핵심 사실에 없는 숫자가 있으면 경고한다")
    void detectUnknownNumber() {
        List<String> facts = ReportService.keyFacts(september());
        String ai = "■ 지연 분석\n- 고객지원부 지연율 100%, 보증심사부 지연율 100%임. 지연이 30% 증가함.";

        List<String> warnings = ReportService.verifyNumbers(ai, facts);

        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("30"));
    }

    @Test
    @DisplayName("핵심 사실의 숫자, 목록 번호, 연도·월만 쓰면 경고가 없다")
    void noWarningForKnownNumbers() {
        List<String> facts = ReportService.keyFacts(september());
        String ai = "■ 주요 현황\n- 2026-09 접수 9건, 지연 5건(지연율 55.6%), 평균 처리 10.5일임.\n1. 고객지원부 확인 필요";

        assertTrue(ReportService.verifyNumbers(ai, facts).isEmpty());
    }

    @Test
    @DisplayName("기한 초과 민원이 없으면 '없음'으로 쓴다")
    void noOverdue() {
        MonthlyReportData d = september();
        MonthlyReportData empty = new MonthlyReportData(d.month(), d.from(), d.to(), d.summary(),
                d.previousSummary(), d.byDepartment(), d.byServiceType(), List.of());

        assertTrue(ReportService.keyFacts(empty).contains("이 달 접수 민원 중 기한을 넘긴 미완료 민원: 없음"));
    }
}
