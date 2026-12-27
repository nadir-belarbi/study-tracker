package dev.nadir.studytracker.service;

import dev.nadir.studytracker.domain.DailyLog;
import dev.nadir.studytracker.domain.StreakSummary;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.NavigableSet;
import java.util.TreeSet;
import org.springframework.stereotype.Component;

@Component
public class StreakCalculator {

    public StreakSummary calculate(List<DailyLog> logs, LocalDate referenceToday) {
        NavigableSet<LocalDate> activeDates = new TreeSet<>();
        BigDecimal totalHours = BigDecimal.ZERO;

        for (DailyLog log : logs) {
            totalHours = totalHours.add(log.hoursStudied());
            if (log.hoursStudied().compareTo(BigDecimal.ZERO) > 0) {
                activeDates.add(log.logDate());
            }
        }

        if (activeDates.isEmpty()) {
            return new StreakSummary(0, 0, 0, totalHours, null);
        }

        int longest = computeLongestStreak(activeDates);
        int current = computeCurrentStreak(activeDates, referenceToday);
        return new StreakSummary(current, longest, activeDates.size(), totalHours, activeDates.last());
    }

    private static int computeLongestStreak(NavigableSet<LocalDate> sortedDates) {
        int longest = 0;
        int currentRun = 0;
        LocalDate previous = null;

        for (LocalDate date : sortedDates) {
            if (previous != null && previous.plusDays(1).equals(date)) {
                currentRun++;
            } else {
                currentRun = 1;
            }
            if (currentRun > longest) {
                longest = currentRun;
            }
            previous = date;
        }
        return longest;
    }

    private static int computeCurrentStreak(NavigableSet<LocalDate> activeDates, LocalDate today) {
        LocalDate cursor;
        if (activeDates.contains(today)) {
            cursor = today;
        } else if (activeDates.contains(today.minusDays(1))) {
            cursor = today.minusDays(1);
        } else {
            return 0;
        }

        int streak = 0;
        while (activeDates.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }
}
