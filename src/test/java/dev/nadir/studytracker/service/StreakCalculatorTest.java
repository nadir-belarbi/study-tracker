package dev.nadir.studytracker.service;

import dev.nadir.studytracker.domain.DailyLog;
import dev.nadir.studytracker.domain.StreakSummary;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StreakCalculatorTest {

    private final StreakCalculator calculator = new StreakCalculator();

    @Test
    void computesCurrentAndLongestStreakWhenTodayIsLogged() {
        LocalDate today = LocalDate.of(2026, 2, 10);
        List<DailyLog> logs = List.of(
                log(1L, LocalDate.of(2026, 2, 1), "2.0"),
                log(2L, LocalDate.of(2026, 2, 2), "1.5"),
                log(3L, LocalDate.of(2026, 2, 3), "1.0"),
                log(4L, LocalDate.of(2026, 2, 4), "2.0"),
                log(5L, LocalDate.of(2026, 2, 8), "1.5"),
                log(6L, LocalDate.of(2026, 2, 9), "2.0"),
                log(7L, LocalDate.of(2026, 2, 10), "1.25")
        );

        StreakSummary summary = calculator.calculate(logs, today);

        assertThat(summary.currentStreakDays()).isEqualTo(3);
        assertThat(summary.longestStreakDays()).isEqualTo(4);
        assertThat(summary.totalActiveDays()).isEqualTo(7);
        assertThat(summary.totalHoursLogged()).isEqualByComparingTo(new BigDecimal("11.25"));
        assertThat(summary.lastActiveDate()).isEqualTo(today);
    }

    @Test
    void preservesCurrentStreakWhenYesterdayWasActiveAndIgnoresZeroHourBlockerDays() {
        LocalDate today = LocalDate.of(2026, 2, 10);
        List<DailyLog> logs = List.of(
                log(1L, LocalDate.of(2026, 2, 8), "1.0"),
                log(2L, LocalDate.of(2026, 2, 9), "2.0"),
                log(3L, LocalDate.of(2026, 2, 10), "0.0")
        );

        StreakSummary summary = calculator.calculate(logs, today);

        assertThat(summary.currentStreakDays()).isEqualTo(2);
        assertThat(summary.longestStreakDays()).isEqualTo(2);
        assertThat(summary.totalActiveDays()).isEqualTo(2);
    }

    @Test
    void resetsCurrentStreakToZeroAfterMissedDayAndHandlesEmptyLogs() {
        LocalDate today = LocalDate.of(2026, 2, 10);
        StreakSummary broken = calculator.calculate(
                List.of(log(1L, LocalDate.of(2026, 2, 7), "3.0")),
                today
        );
        assertThat(broken.currentStreakDays()).isZero();
        assertThat(broken.longestStreakDays()).isEqualTo(1);

        StreakSummary empty = calculator.calculate(List.of(), today);
        assertThat(empty.currentStreakDays()).isZero();
        assertThat(empty.longestStreakDays()).isZero();
        assertThat(empty.lastActiveDate()).isNull();
    }

    private static DailyLog log(long id, LocalDate date, String hours) {
        return new DailyLog(id, date, 1L, 1, new BigDecimal(hours), "Shipped", "", "Next");
    }
}
