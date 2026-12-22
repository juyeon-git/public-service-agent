package com.publicservice.agent_system.report;

import com.publicservice.agent_system.agent.openai.OpenAiClient;
import com.publicservice.agent_system.agent.openai.OpenAiDto.Message;
import com.publicservice.agent_system.agent.tool.ComplaintSummary;
import com.publicservice.agent_system.auth.LoginEmployee;
import com.publicservice.agent_system.global.exception.BadRequestException;
import com.publicservice.agent_system.global.exception.ExternalApiException;
import com.publicservice.agent_system.statistics.DelayStatResponse;
import com.publicservice.agent_system.statistics.StatisticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 월간 민원 처리 현황 보고서
 *  ① 숫자는 전부 DB에서 계산 (기존 통계 기능 재사용)
 *  ② 서버가 숫자를 "핵심 사실" 문장으로 정리 (최고 지연율 부서 등 비교도 서버가 계산)
 *  ③ AI는 핵심 사실만 받아 "요약·분석·개선 제안" 문장을 쓴다
 *  ④ AI 문장 속 숫자가 핵심 사실에 있는 숫자인지 자동 검증 → 없으면 경고
 * 이 클래스는 @Transactional을 붙이지 않는다 (AI 호출 동안 DB 연결을 붙잡지 않기 위해).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");

    private final ReportRepository reportRepository;
    private final StatisticsService statisticsService;
    private final OpenAiClient openAiClient;

    /** 보고서의 숫자 부분만 (AI 도구에서도 사용) */
    public MonthlyReportData collect(String month) {
        YearMonth ym = parseMonth(month);
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.plusMonths(1).atDay(1);
        LocalDateTime now = LocalDateTime.now();

        var current = MonthlyReportData.Summary.from(
                reportRepository.summarize(from.atStartOfDay(), to.atStartOfDay(), now));
        var previous = MonthlyReportData.Summary.from(
                reportRepository.summarize(from.minusMonths(1).atStartOfDay(), from.atStartOfDay(), now));

        // 이 달에 접수된 민원만 (다른 달 민원이 섞이지 않도록)
        List<ComplaintSummary> overdue = statisticsService.overdueComplaints().stream()
                .map(ComplaintSummary::from)
                .filter(c -> !c.receivedAt().isBefore(from.atStartOfDay()) && c.receivedAt().isBefore(to.atStartOfDay()))
                .toList();

        return new MonthlyReportData(ym.toString(), from, to, current, previous,
                statisticsService.delaysByDepartment(from, to).items(),
                statisticsService.delaysByServiceType(from, to).items(),
                overdue);
    }

    /** 보고서 생성 = 숫자 + AI 의견 (AI가 실패해도 숫자 보고서는 돌려준다) */
    public MonthlyReportResponse generate(String month, LoginEmployee user) {
        MonthlyReportData data = collect(month);
        List<String> facts = keyFacts(data);
        String aiAnalysis = null;
        List<String> aiWarnings = List.of();
        String aiError = null;

        if (data.summary().totalCount() == 0) {
            aiError = "이 기간에 접수된 민원이 없어 AI 의견을 작성하지 않았습니다.";
        } else {
            try {
                Message reply = openAiClient.chat(List.of(
                        Message.system(ANALYSIS_PROMPT),
                        Message.user(data.month() + " 민원 처리 현황 핵심 사실:\n- " + String.join("\n- ", facts))), null);
                aiAnalysis = reply.content();
                aiWarnings = verifyNumbers(aiAnalysis, facts);
            } catch (ExternalApiException e) {
                aiError = "AI 의견 작성 실패: " + e.getMessage();
            }
        }

        log.info("월간 보고서 생성: month={}, user={}, ai={}, warnings={}",
                data.month(), user.getLoginId(), aiAnalysis != null, aiWarnings.size());
        return new MonthlyReportResponse(data, facts, aiAnalysis, aiWarnings, aiError,
                user.getName() + " (" + user.getDepartmentName() + ")", LocalDateTime.now());
    }

    /** 숫자를 AI가 해석하기 쉬운 "핵심 사실" 문장으로 정리. 비교(최고·최다)도 여기서 계산한다 */
    static List<String> keyFacts(MonthlyReportData d) {
        var s = d.summary();
        var p = d.previousSummary();
        List<String> facts = new ArrayList<>();
        facts.add("접수 " + s.totalCount() + "건 (전월 " + p.totalCount() + "건)");
        facts.add("처리 결과: 완료 " + s.completedCount() + "건, 반려 " + s.rejectedCount() + "건, 미완료 " + s.openCount() + "건");
        facts.add("지연 " + s.delayedCount() + "건, 지연율 " + s.delayRate() + "% (전월 지연율 " + p.delayRate() + "%)");
        facts.add("완료 건 평균 처리 일수: " + (s.avgProcessingDays() == null ? "해당 없음" : s.avgProcessingDays() + "일"));

        addTop(facts, "지연율이 가장 높은 부서", d.byDepartment(), Comparator.comparingDouble(DelayStatResponse::delayRate));
        addTop(facts, "지연율이 가장 높은 업무 유형", d.byServiceType(), Comparator.comparingDouble(DelayStatResponse::delayRate));
        d.byServiceType().stream()
                .filter(i -> i.avgProcessingDays() != null)
                .max(Comparator.comparingDouble(DelayStatResponse::avgProcessingDays))
                .ifPresent(i -> facts.add("평균 처리 일수가 가장 긴 업무 유형: " + i.name() + " " + i.avgProcessingDays() + "일"));

        if (d.overdueNow().isEmpty()) {
            facts.add("이 달 접수 민원 중 기한을 넘긴 미완료 민원: 없음");
        } else {
            facts.add("이 달 접수 민원 중 기한을 넘긴 미완료 민원 " + d.overdueNow().size() + "건: "
                    + String.join(", ", d.overdueNow().stream()
                    .map(c -> c.title() + "(" + c.department() + ", " + c.status() + ")").toList()));
        }
        return facts;
    }

    /** 최댓값이 같은 항목이 여러 개면 모두 쓴다 (지연이 0건이면 생략) */
    private static void addTop(List<String> facts, String label, List<DelayStatResponse> items,
                               Comparator<DelayStatResponse> by) {
        var max = items.stream().max(by);
        if (max.isEmpty() || max.get().delayedCount() == 0) {
            return;
        }
        List<String> tops = items.stream()
                .filter(i -> by.compare(i, max.get()) == 0)
                .map(i -> (i.name() == null ? "미배정" : i.name()) + " " + i.delayRate() + "% (" + i.totalCount() + "건 중 " + i.delayedCount() + "건 지연)")
                .toList();
        facts.add(label + ": " + String.join(", ", tops));
    }

    /** AI 문장 속 숫자가 핵심 사실에 있는 숫자인지 확인 (목록 번호 1~9는 제외) */
    static List<String> verifyNumbers(String text, List<String> facts) {
        Set<String> allowed = new HashSet<>();
        Matcher f = NUMBER.matcher(String.join(" ", facts));
        while (f.find()) {
            allowed.add(normalize(f.group()));
        }
        Set<String> unknown = new LinkedHashSet<>();
        Matcher m = NUMBER.matcher(text);
        while (m.find()) {
            String n = normalize(m.group());
            boolean listNumber = n.length() == 1;               // "1. 2. 3." 같은 번호
            boolean yearOrMonth = n.length() == 4 && n.startsWith("20") || n.matches("0?[1-9]|1[0-2]");
            if (!allowed.contains(n) && !listNumber && !yearOrMonth) {
                unknown.add(m.group());
            }
        }
        return unknown.stream().map(n -> "AI에게 준 핵심 사실에 없는 숫자: " + n + " (표와 대조 필요)").toList();
    }

    private static String normalize(String number) {
        return number.contains(".") ? number.replaceAll("\\.?0+$", "") : number.replaceFirst("^0+(?=\\d)", "");
    }

    private static YearMonth parseMonth(String month) {
        if (month == null || month.isBlank()) {
            return YearMonth.now().minusMonths(1);       // 생략하면 지난달
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (DateTimeParseException e) {
            throw new BadRequestException("INVALID_MONTH", "월은 YYYY-MM 형식이어야 합니다: " + month);
        }
    }

    private static final String ANALYSIS_PROMPT = """
            당신은 공공기관 민원 처리 현황 보고서의 '분석 의견'을 작성하는 담당자입니다.
            주어진 "핵심 사실"만 근거로, 아래 세 부분을 한국어 보고서 문체(~함, ~임)로 작성합니다.

            ■ 주요 현황
            - 접수·완료·지연 현황을 2~3줄로 요약. 전월(previousSummary)과 비교해 증감을 밝힘
            ■ 지연 분석
            - 지연율이 높은 부서·업무 유형과 기한을 넘긴 미완료 민원을 근거로 2~3줄 분석
            ■ 개선 제안
            - 데이터에서 드러난 문제에 대한 구체적인 조치 2~3개

            [규칙]
            1. 주어진 핵심 사실에 있는 내용과 숫자만 쓴다. 새로운 숫자를 계산하거나 지어내지 않는다.
            2. 핵심 사실에 없는 부서·업무 유형을 "가장 높다" 등으로 언급하지 않는다.
            3. 데이터로 알 수 없는 원인(인력 부족 등)은 단정하지 말고 "확인 필요"로 쓴다.
            4. 위 세 제목(■)과 글머리표(-)만 사용하고, 다른 머리말이나 맺음말은 쓰지 않는다.
            """;
}
