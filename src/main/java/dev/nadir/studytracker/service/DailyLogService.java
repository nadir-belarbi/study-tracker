package dev.nadir.studytracker.service;

import dev.nadir.studytracker.domain.DailyLog;
import dev.nadir.studytracker.domain.StreakSummary;
import dev.nadir.studytracker.repository.DailyLogRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DailyLogService {

    private final DailyLogRepository dailyLogRepository;
    private final StreakCalculator streakCalculator;
    private final Clock clock;

    public DailyLogService(
            DailyLogRepository dailyLogRepository,
            StreakCalculator streakCalculator,
            Clock clock
    ) {
        this.dailyLogRepository = dailyLogRepository;
        this.streakCalculator = streakCalculator;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DailyLogDashboard loadDashboard() {
        List<DailyLog> logs = dailyLogRepository.findAllOrderByDateDesc();
        LocalDate today = LocalDate.now(clock);
        StreakSummary streak = streakCalculator.calculate(logs, today);
        return new DailyLogDashboard(logs, streak, today);
    }

    @Transactional
    public void recordLog(
            LocalDate logDate,
            BigDecimal hoursStudied,
            String shipped,
            String blockers,
            String nextStep
    ) {
        Long weekId = dailyLogRepository.resolveWeekIdForDate(logDate).orElse(null);
        dailyLogRepository.saveOrUpdateForDate(
                logDate,
                weekId,
                hoursStudied,
                shipped.trim(),
                normalizeOptional(blockers),
                nextStep.trim()
        );
    }

    @Transactional
    public void updateLog(
            long id,
            LocalDate logDate,
            BigDecimal hoursStudied,
            String shipped,
            String blockers,
            String nextStep
    ) {
        dailyLogRepository.findByDate(logDate).ifPresent(conflict -> {
            if (conflict.id() != id) {
                throw new IllegalArgumentException("A daily log entry already exists for date " + logDate);
            }
        });
        Long weekId = dailyLogRepository.resolveWeekIdForDate(logDate).orElse(null);
        int updated = dailyLogRepository.updateById(
                id,
                logDate,
                weekId,
                hoursStudied,
                shipped.trim(),
                normalizeOptional(blockers),
                nextStep.trim()
        );
        if (updated == 0) {
            throw new NoSuchElementException("Daily log entry not found: " + id);
        }
    }

    @Transactional
    public void deleteLog(long id) {
        int deleted = dailyLogRepository.deleteById(id);
        if (deleted == 0) {
            throw new NoSuchElementException("Daily log entry not found: " + id);
        }
    }

    private static String normalizeOptional(String value) {
        return value == null ? "" : value.trim();
    }

    public record DailyLogDashboard(
            List<DailyLog> logs,
            StreakSummary streak,
            LocalDate today
    ) {
    }
}
