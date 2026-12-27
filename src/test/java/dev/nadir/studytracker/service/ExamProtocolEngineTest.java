package dev.nadir.studytracker.service;

import dev.nadir.studytracker.domain.DawExam;
import dev.nadir.studytracker.domain.StudentSettings;
import dev.nadir.studytracker.domain.StudyWeek;
import dev.nadir.studytracker.domain.WeekBudgetResolution;
import dev.nadir.studytracker.domain.WeekMode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ExamProtocolEngineTest {

    private final ExamProtocolEngine engine = new ExamProtocolEngine();

    private final StudentSettings settings = new StudentSettings(
            1L,
            "Nadir",
            "1st-Year DAW",
            "June 2028",
            "Junior Backend",
            new BigDecimal("8.00"),
            new BigDecimal("13.50"),
            new BigDecimal("2.00"),
            LocalDate.of(2026, 6, 7),
            LocalDate.of(2026, 9, 12),
            LocalDate.of(2026, 1, 4),
            4,
            "DAW > Spanish > Plan > Hackathons",
            "nadir-belarbi"
    );

    @Test
    void dropsWeeklyBudgetToTwoHoursTenDaysBeforeExamAndMarksFollowingWeekAsBuffer() {
        DawExam sqlExam = new DawExam(1L, "Bases de Datos", "SQL Midterm", LocalDate.of(2026, 2, 18), "");
        StudyWeek week5Normal = week(5, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 7));
        StudyWeek week6PrepStart = week(6, LocalDate.of(2026, 2, 8), LocalDate.of(2026, 2, 14));
        StudyWeek week7ExamDay = week(7, LocalDate.of(2026, 2, 15), LocalDate.of(2026, 2, 21));
        StudyWeek week8PostBuffer = week(8, LocalDate.of(2026, 2, 22), LocalDate.of(2026, 2, 28));

        WeekBudgetResolution r5 = engine.resolveWeek(week5Normal, settings, List.of(sqlExam));
        WeekBudgetResolution r6 = engine.resolveWeek(week6PrepStart, settings, List.of(sqlExam));
        WeekBudgetResolution r7 = engine.resolveWeek(week7ExamDay, settings, List.of(sqlExam));
        WeekBudgetResolution r8 = engine.resolveWeek(week8PostBuffer, settings, List.of(sqlExam));

        assertThat(r5.mode()).isEqualTo(WeekMode.TERM);
        assertThat(r5.effectiveBudgetHours()).isEqualByComparingTo(new BigDecimal("8.00"));

        assertThat(r6.mode()).isEqualTo(WeekMode.EXAM_PREP);
        assertThat(r6.effectiveBudgetHours()).isEqualByComparingTo(new BigDecimal("2.00"));

        assertThat(r7.mode()).isEqualTo(WeekMode.EXAM_PREP);
        assertThat(r7.effectiveBudgetHours()).isEqualByComparingTo(new BigDecimal("2.00"));

        assertThat(r8.mode()).isEqualTo(WeekMode.BUFFER);
        assertThat(r8.effectiveBudgetHours()).isEqualByComparingTo(new BigDecimal("8.00"));
    }

    @Test
    void givesExamPrepPrecedenceOverPreviousExamBufferWhenExamsCluster() {
        DawExam examA = new DawExam(1L, "Programacion", "Java Exam", LocalDate.of(2026, 3, 2), "");
        DawExam examB = new DawExam(2L, "Sistemas", "Linux Exam", LocalDate.of(2026, 3, 12), "");
        StudyWeek clusteredWeek = week(10, LocalDate.of(2026, 3, 8), LocalDate.of(2026, 3, 14));

        WeekBudgetResolution res = engine.resolveWeek(clusteredWeek, settings, List.of(examA, examB));

        assertThat(res.mode()).isEqualTo(WeekMode.EXAM_PREP);
        assertThat(res.effectiveBudgetHours()).isEqualByComparingTo(new BigDecimal("2.00"));
        assertThat(res.matchingExams()).containsExactly(examB);
    }

    @Test
    void assignsSummerBudgetInsideConfiguredSummerWindowWhenNoExamOverlaps() {
        StudyWeek summerWeek = week(25, LocalDate.of(2026, 6, 21), LocalDate.of(2026, 6, 27));

        WeekBudgetResolution res = engine.resolveWeek(summerWeek, settings, List.of());

        assertThat(res.mode()).isEqualTo(WeekMode.SUMMER);
        assertThat(res.effectiveBudgetHours()).isEqualByComparingTo(new BigDecimal("13.50"));
    }

    private static StudyWeek week(int number, LocalDate start, LocalDate end) {
        return new StudyWeek(number, 1L, number, start, end, "Topics", "Deliverable", false);
    }
}
