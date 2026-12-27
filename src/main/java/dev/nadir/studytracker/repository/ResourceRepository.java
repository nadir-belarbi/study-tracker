package dev.nadir.studytracker.repository;

import dev.nadir.studytracker.domain.ResourceItem;
import dev.nadir.studytracker.domain.ResourceStatus;
import java.math.BigDecimal;
import java.sql.Types;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ResourceRepository {

    private final JdbcClient jdbcClient;

    public ResourceRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<ResourceItem> findFiltered(Long phaseId, ResourceStatus status) {
        return jdbcClient.sql("""
                SELECT id, phase_id, title, url, category, status, hours_spent, notes, optional_resource
                FROM resources
                WHERE (:phaseId IS NULL OR phase_id = :phaseId)
                  AND (:status IS NULL OR status = :status)
                ORDER BY phase_id ASC, id ASC
                """)
                .param("phaseId", phaseId, Types.BIGINT)
                .param("status", status == null ? null : status.name(), Types.VARCHAR)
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

    public void create(
            long phaseId,
            String title,
            String url,
            String category,
            ResourceStatus status,
            BigDecimal hoursSpent,
            String notes,
            boolean optionalResource
    ) {
        jdbcClient.sql("""
                INSERT INTO resources (phase_id, title, url, category, status, hours_spent, notes, optional_resource)
                VALUES (:phaseId, :title, :url, :category, :status, :hoursSpent, :notes, :optionalResource)
                """)
                .param("phaseId", phaseId)
                .param("title", title)
                .param("url", url)
                .param("category", category)
                .param("status", status.name())
                .param("hoursSpent", hoursSpent)
                .param("notes", notes)
                .param("optionalResource", optionalResource)
                .update();
    }

    public int update(
            long id,
            String title,
            String url,
            String category,
            ResourceStatus status,
            BigDecimal hoursSpent,
            String notes
    ) {
        return jdbcClient.sql("""
                UPDATE resources
                SET title = :title,
                    url = :url,
                    category = :category,
                    status = :status,
                    hours_spent = :hoursSpent,
                    notes = :notes
                WHERE id = :id
                """)
                .param("id", id)
                .param("title", title)
                .param("url", url)
                .param("category", category)
                .param("status", status.name())
                .param("hoursSpent", hoursSpent)
                .param("notes", notes)
                .update();
    }

    public int delete(long id) {
        return jdbcClient.sql("DELETE FROM resources WHERE id = :id")
                .param("id", id)
                .update();
    }
}
