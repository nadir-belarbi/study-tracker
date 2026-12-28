package dev.nadir.studytracker.repository;

import dev.nadir.studytracker.domain.DailyLog;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class DailyLogRepository {

    private static final String BASE_SELECT = """
            SELECT dl.id, dl.log_date, dl.week_id, sw.week_number,
                   dl.hours_studied, dl.shipped, dl.blockers, dl.next_step
            FROM daily_logs dl
            LEFT JOIN study_weeks sw ON sw.id = dl.week_id
            """;

    private final JdbcClient jdbcClient;

    public DailyLogRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<DailyLog> findAllOrderByDateDesc() {
        return jdbcClient.sql(BASE_SELECT + " ORDER BY dl.log_date DESC")
                .query(DailyLogRepository::mapRow)
                .list();
    }

    public List<DailyLog> findBetween(LocalDate startInclusive, LocalDate endInclusive) {
        return jdbcClient.sql(BASE_SELECT + """
                WHERE dl.log_date >= :startInclusive AND dl.log_date <= :endInclusive
                ORDER BY dl.log_date ASC
                """)
                .param("startInclusive", startInclusive)
                .param("endInclusive", endInclusive)
                .query(DailyLogRepository::mapRow)
                .list();
    }

    public Optional<DailyLog> findByDate(LocalDate logDate) {
        return jdbcClient.sql(BASE_SELECT + " WHERE dl.log_date = :logDate")
                .param("logDate", logDate)
                .query(DailyLogRepository::mapRow)
                .optional();
    }

    public Optional<Long> resolveWeekIdForDate(LocalDate date) {
        return jdbcClient.sql("""
                SELECT id
                FROM study_weeks
                WHERE start_date <= :targetDate AND end_date >= :targetDate
                ORDER BY week_number ASC
                FETCH FIRST 1 ROWS ONLY
                """)
                .param("targetDate", date)
                .query(Long.class)
                .optional();
    }

    public void saveOrUpdateForDate(
            LocalDate logDate,
            Long weekId,
            BigDecimal hoursStudied,
            String shipped,
            String blockers,
            String nextStep
    ) {
        Optional<DailyLog> existing = findByDate(logDate);
        if (existing.isPresent()) {
            updateById(existing.get().id(), logDate, weekId, hoursStudied, shipped, blockers, nextStep);
            return;
        }
        jdbcClient.sql("""
                INSERT INTO daily_logs (log_date, week_id, hours_studied, shipped, blockers, next_step)
                VALUES (:logDate, :weekId, :hoursStudied, :shipped, :blockers, :nextStep)
                """)
                .param("logDate", logDate)
                .param("weekId", weekId, Types.BIGINT)
                .param("hoursStudied", hoursStudied)
                .param("shipped", shipped)
                .param("blockers", blockers)
                .param("nextStep", nextStep)
                .update();
    }

    public int updateById(
            long id,
            LocalDate logDate,
            Long weekId,
            BigDecimal hoursStudied,
            String shipped,
            String blockers,
            String nextStep
    ) {
        return jdbcClient.sql("""
                UPDATE daily_logs
                SET log_date = :logDate,
                    week_id = :weekId,
                    hours_studied = :hoursStudied,
                    shipped = :shipped,
                    blockers = :blockers,
                    next_step = :nextStep,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """)
                .param("id", id)
                .param("logDate", logDate)
                .param("weekId", weekId, Types.BIGINT)
                .param("hoursStudied", hoursStudied)
                .param("shipped", shipped)
                .param("blockers", blockers)
                .param("nextStep", nextStep)
                .update();
    }

    public int deleteById(long id) {
        return jdbcClient.sql("DELETE FROM daily_logs WHERE id = :id")
                .param("id", id)
                .update();
    }

    public int deleteAll() {
        return jdbcClient.sql("DELETE FROM daily_logs").update();
    }

    private static DailyLog mapRow(ResultSet rs, int rowNum) throws SQLException {
        long rawWeekId = rs.getLong("week_id");
        Long weekId = rs.wasNull() ? null : rawWeekId;
        int rawWeekNumber = rs.getInt("week_number");
        Integer weekNumber = rs.wasNull() ? null : rawWeekNumber;
        return new DailyLog(
                rs.getLong("id"),
                rs.getDate("log_date").toLocalDate(),
                weekId,
                weekNumber,
                rs.getBigDecimal("hours_studied"),
                rs.getString("shipped"),
                rs.getString("blockers"),
                rs.getString("next_step")
        );
    }
}
