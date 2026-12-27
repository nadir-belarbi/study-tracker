package dev.nadir.studytracker.service;

import dev.nadir.studytracker.domain.DawExam;
import dev.nadir.studytracker.domain.StudentSettings;
import dev.nadir.studytracker.domain.StudyWeek;
import dev.nadir.studytracker.domain.WeekBudgetResolution;
import dev.nadir.studytracker.domain.WeekMode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class ExamProtocolEngine {

    public WeekBudgetResolution resolveWeek(
            StudyWeek week,
            StudentSettings settings,
            List<DawExam> exams
    ) {
        List<DawExam> prepExams = new ArrayList<>();
        List<DawExam> bufferExams = new ArrayList<>();

        for (DawExam exam : exams) {
            if (overlaps(week.startDate(), week.endDate(), exam.prepWindowStart(), exam.examDate())) {
                prepExams.add(exam);
            } else if (overlaps(week.startDate(), week.endDate(), exam.bufferWindowStart(), exam.bufferWindowEnd())) {
                bufferExams.add(exam);
            }
        }

        if (!prepExams.isEmpty()) {
            String names = formatExams(prepExams);
            return new WeekBudgetResolution(
                    week,
                    WeekMode.EXAM_PREP,
                    settings.examPrepWeeklyHours(),
                    prepExams,
                    "10-day DAW exam rule active for " + names + ": drop to "
                            + settings.examPrepWeeklyHours() + "h/wk review only."
            );
        }

        BigDecimal baseBudget = settings.baseBudgetForWeek(week.startDate(), week.endDate());
        if (!bufferExams.isEmpty()) {
            String names = formatExams(bufferExams);
            return new WeekBudgetResolution(
                    week,
                    WeekMode.BUFFER,
                    baseBudget,
                    bufferExams,
                    "Post-exam buffer week after " + names + ": decompress and absorb catch-up without penalty."
            );
        }

        boolean summer = baseBudget.compareTo(settings.summerWeeklyHours()) == 0
                && !week.endDate().isBefore(settings.summerStartDate())
                && !week.startDate().isAfter(settings.summerEndDate());
        WeekMode mode = summer ? WeekMode.SUMMER : WeekMode.TERM;
        String detail = summer
                ? "Summer capacity window (" + baseBudget + "h/wk target)."
                : "Standard DAW term capacity (" + baseBudget + "h/wk target).";
        return new WeekBudgetResolution(week, mode, baseBudget, List.of(), detail);
    }

    public List<WeekBudgetResolution> resolveAllWeeks(
            List<StudyWeek> weeks,
            StudentSettings settings,
            List<DawExam> exams
    ) {
        List<WeekBudgetResolution> results = new ArrayList<>(weeks.size());
        for (StudyWeek week : weeks) {
            results.add(resolveWeek(week, settings, exams));
        }
        return results;
    }

    private static boolean overlaps(
            LocalDate startA,
            LocalDate endA,
            LocalDate startB,
            LocalDate endB
    ) {
        return !endA.isBefore(startB) && !startA.isAfter(endB);
    }

    private static String formatExams(List<DawExam> exams) {
        return exams.stream()
                .map(e -> e.subject() + " (" + e.examDate() + ")")
                .collect(Collectors.joining(", "));
    }
}
