package dev.nadir.studytracker.repository;

import dev.nadir.studytracker.domain.DawExam;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ExamRepository {

    private final JdbcClient jdbcClient;

    public ExamRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<DawExam> findAllOrderedByDate() {
        return jdbcClient.sql("""
                SELECT id, subject, title, exam_date, notes
                FROM daw_exams
                ORDER BY exam_date ASC, id ASC
                """)
                .query((rs, rowNum) -> new DawExam(
                        rs.getLong("id"),
                        rs.getString("subject"),
                        rs.getString("title"),
                        rs.getDate("exam_date").toLocalDate(),
                        rs.getString("notes")
                ))
                .list();
    }

    public void create(String subject, String title, LocalDate examDate, String notes) {
        jdbcClient.sql("""
                INSERT INTO daw_exams (subject, title, exam_date, notes)
                VALUES (:subject, :title, :examDate, :notes)
                """)
                .param("subject", subject)
                .param("title", title)
                .param("examDate", examDate)
                .param("notes", notes)
                .update();
    }

    public int update(long id, String subject, String title, LocalDate examDate, String notes) {
        return jdbcClient.sql("""
                UPDATE daw_exams
                SET subject = :subject,
                    title = :title,
                    exam_date = :examDate,
                    notes = :notes
                WHERE id = :id
                """)
                .param("id", id)
                .param("subject", subject)
                .param("title", title)
                .param("examDate", examDate)
                .param("notes", notes)
                .update();
    }

    public int delete(long id) {
        return jdbcClient.sql("DELETE FROM daw_exams WHERE id = :id")
                .param("id", id)
                .update();
    }

    public int deleteAll() {
        return jdbcClient.sql("DELETE FROM daw_exams").update();
    }
}
