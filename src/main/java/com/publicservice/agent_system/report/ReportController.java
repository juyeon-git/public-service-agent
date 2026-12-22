package com.publicservice.agent_system.report;

import com.publicservice.agent_system.auth.LoginEmployee;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    /** 월간 보고서 생성: POST /api/reports/monthly?month=2026-11 (생략하면 지난달) */
    @PostMapping("/monthly")
    public MonthlyReportResponse generateMonthly(@RequestParam(required = false) String month,
                                                 @AuthenticationPrincipal LoginEmployee loginEmployee) {
        return reportService.generate(month, loginEmployee);
    }
}
