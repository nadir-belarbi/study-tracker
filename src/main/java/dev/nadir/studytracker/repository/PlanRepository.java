package dev.nadir.studytracker.repository;

import dev.nadir.studytracker.domain.GateItem;
import dev.nadir.studytracker.domain.Phase;
import dev.nadir.studytracker.domain.ResourceItem;
import dev.nadir.studytracker.domain.ResourceStatus;
import dev.nadir.studytracker.domain.StudentSettings;
import dev.nadir.studytracker.domain.StudyWeek;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PlanRepository {

    private final JdbcClient jdbcClient;

    public PlanRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public StudentSettings getSettings() {
        return jdbcClient.sql("""
                SELECT id, student_name, program_label, graduation_label, career_goal,
                       term_weekly_hours, summer_weekly_hours, exam_prep_weekly_hours,
                       summer_start_date, summer_end_date, plan_start_date,
                       expected_slippage_weeks, priority_order, github_username
                FROM student_settings
                WHERE id = 1
                """)
                .query(PlanRepository::mapSettings)
                .single();
    }

    public void updateSettings(
            String studentName,
            String careerGoal,
            BigDecimal termWeeklyHours,
            BigDecimal summerWeeklyHours,
            BigDecimal examPrepWeeklyHours,
            int expectedSlippageWeeks,
            String githubUsername
    ) {
        jdbcClient.sql("""
                UPDATE student_settings
                SET student_name = :studentName,
                    career_goal = :careerGoal,
                    term_weekly_hours = :termWeeklyHours,
                    summer_weekly_hours = :summerWeeklyHours,
                    exam_prep_weekly_hours = :examPrepWeeklyHours,
                    expected_slippage_weeks = :expectedSlippageWeeks,
                    github_username = :githubUsername,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = 1
                """)
                .param("studentName", studentName)
                .param("careerGoal", careerGoal)
                .param("termWeeklyHours", termWeeklyHours)
                .param("summerWeeklyHours", summerWeeklyHours)
                .param("examPrepWeeklyHours", examPrepWeeklyHours)
                .param("expectedSlippageWeeks", expectedSlippageWeeks)
                .param("githubUsername", githubUsername)
                .update();
    }

    public List<Phase> findAllPhases() {
        return jdbcClient.sql("""
                SELECT id, phase_number, title, date_range_label, focus_summary,
                       gate_description, is_side_track, repo_url, live_url, writeup_url, gate_completed
                FROM phases
                ORDER BY phase_number ASC
                """)
                .query(PlanRepository::mapPhase)
                .list();
    }

    public Optional<Phase> findPhaseById(long id) {
        return jdbcClient.sql("""
                SELECT id, phase_number, title, date_range_label, focus_summary,
                       gate_description, is_side_track, repo_url, live_url, writeup_url, gate_completed
                FROM phases
                WHERE id = :id
                """)
                .param("id", id)
                .query(PlanRepository::mapPhase)
                .optional();
    }

    public int updatePhasePlanFields(
            long id,
            String title,
            String dateRangeLabel,
            String focusSummary,
            String gateDescription
    ) {
        return jdbcClient.sql("""
                UPDATE phases
                SET title = :title,
                    date_range_label = :dateRangeLabel,
                    focus_summary = :focusSummary,
                    gate_description = :gateDescription
                WHERE id = :id
                """)
                .param("id", id)
                .param("title", title)
                .param("dateRangeLabel", dateRangeLabel)
                .param("focusSummary", focusSummary)
                .param("gateDescription", gateDescription)
                .update();
    }

    public List<StudyWeek> findAllWeeks() {
        return jdbcClient.sql("""
                SELECT id, phase_id, week_number, start_date, end_date,
                       focus_topics, deliverable_target, completed
                FROM study_weeks
                ORDER BY week_number ASC
                """)
                .query(PlanRepository::mapWeek)
                .list();
    }

    public Optional<StudyWeek> findWeekById(long id) {
        return jdbcClient.sql("""
                SELECT id, phase_id, week_number, start_date, end_date,
                       focus_topics, deliverable_target, completed
                FROM study_weeks
                WHERE id = :id
                """)
                .param("id", id)
                .query(PlanRepository::mapWeek)
                .optional();
    }

    public int updateWeek(long id, String focusTopics, String deliverableTarget, boolean completed) {
        return jdbcClient.sql("""
                UPDATE study_weeks
                SET focus_topics = :focusTopics,
                    deliverable_target = :deliverableTarget,
                    completed = :completed
                WHERE id = :id
                """)
                .param("id", id)
                .param("focusTopics", focusTopics)
                .param("deliverableTarget", deliverableTarget)
                .param("completed", completed)
                .update();
    }

    public int toggleWeekCompleted(long id) {
        return jdbcClient.sql("""
                UPDATE study_weeks
                SET completed = NOT completed
                WHERE id = :id
                """)
                .param("id", id)
                .update();
    }

    public List<GateItem> findAllGateItems() {
        return jdbcClient.sql("""
                SELECT id, phase_id, sort_order, label, completed
                FROM gate_items
                ORDER BY phase_id ASC, sort_order ASC, id ASC
                """)
                .query((rs, rowNum) -> new GateItem(
                        rs.getLong("id"),
                        rs.getLong("phase_id"),
                        rs.getInt("sort_order"),
                        rs.getString("label"),
                        rs.getBoolean("completed")
                ))
                .list();
    }

    public List<ResourceItem> findAllResources() {
        return jdbcClient.sql("""
                SELECT id, phase_id, title, url, category, status, hours_spent, notes, optional_resource
                FROM resources
                ORDER BY phase_id ASC, id ASC
                """)
                .query((rs, rowNum) -> new ResourceItem(
                        rs.getLong("id"),
                        rs.getLong("phase_id"),
                        rs.getString("title"),
                        rs.getString("url"),
                        rs.getString("category"),
                        ResourceStatus.valueOf(rs.getString("status")),
                        rs.getBigDecimal("hours_spent"),
                        rs.getString("notes"),
                        rs.getBoolean("optional_resource")
                ))
                .list();
    }

    private static StudentSettings mapSettings(ResultSet rs, int rowNum) throws SQLException {
        return new StudentSettings(
                rs.getLong("id"),
                rs.getString("student_name"),
                rs.getString("program_label"),
                rs.getString("graduation_label"),
                rs.getString("career_goal"),
                rs.getBigDecimal("term_weekly_hours"),
                rs.getBigDecimal("summer_weekly_hours"),
                rs.getBigDecimal("exam_prep_weekly_hours"),
                rs.getDate("summer_start_date").toLocalDate(),
                rs.getDate("summer_end_date").toLocalDate(),
                rs.getDate("plan_start_date").toLocalDate(),
                rs.getInt("expected_slippage_weeks"),
                rs.getString("priority_order"),
                rs.getString("github_username")
        );
    }

    private static Phase mapPhase(ResultSet rs, int rowNum) throws SQLException {
        return new Phase(
                rs.getLong("id"),
                rs.getInt("phase_number"),
                rs.getString("title"),
                rs.getString("date_range_label"),
                rs.getString("focus_summary"),
                rs.getString("gate_description"),
                rs.getBoolean("is_side_track"),
                rs.getString("repo_url"),
                rs.getString("live_url"),
                rs.getString("writeup_url"),
                rs.getBoolean("gate_completed")
        );
    }

    private static StudyWeek mapWeek(ResultSet rs, int rowNum) throws SQLException {
        return new StudyWeek(
                rs.getLong("id"),
                rs.getLong("phase_id"),
                rs.getInt("week_number"),
                rs.getDate("start_date").toLocalDate(),
                rs.getDate("end_date").toLocalDate(),
                rs.getString("focus_topics"),
                rs.getString("deliverable_target"),
                rs.getBoolean("completed")
        );
    }
}
