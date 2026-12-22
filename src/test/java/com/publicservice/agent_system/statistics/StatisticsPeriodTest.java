package com.publicservice.agent_system.statistics;

import com.publicservice.agent_system.global.exception.BadRequestException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("통계 기간 규칙")
class StatisticsPeriodTest {

    @Test
    @DisplayName("기간을 생략하면 지난달 1일 ~ 이번 달 1일(미포함)")
    void defaultIsLastMonth() {
        LocalDate firstOfThisMonth = LocalDate.now().withDayOfMonth(1);

        StatisticsPeriod p = StatisticsPeriod.of(null, null);

        assertEquals(firstOfThisMonth.minusMonths(1), p.from());
        assertEquals(firstOfThisMonth, p.to());
    }

    @Test
    @DisplayName("from과 to 중 하나만 주면 INVALID_PERIOD(400)")
    void onlyOne() {
        BadRequestException e = assertThrows(BadRequestException.class,
                () -> StatisticsPeriod.of(LocalDate.of(2026, 9, 1), null));
        assertEquals("INVALID_PERIOD", e.getCode());
    }

    @Test
    @DisplayName("from이 to보다 늦거나 같으면 INVALID_PERIOD(400)")
    void reversed() {
        assertThrows(BadRequestException.class,
                () -> StatisticsPeriod.of(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 9, 1)));
        assertThrows(BadRequestException.class,
                () -> StatisticsPeriod.of(LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 1)));
    }
}
