package dev.nadir.studytracker.repository;

import java.sql.Types;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class GateRepository {

    private final JdbcClient jdbcClient;

    public GateRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public int toggleItem(long itemId) {
        return jdbcClient.sql("""
                UPDATE gate_items
                SET completed = NOT completed
                WHERE id = :itemId
                """)
                .param("itemId", itemId)
                .update();
    }

    public void addItem(long phaseId, String label) {
        Integer nextSort = jdbcClient.sql("""
                SELECT COALESCE(MAX(sort_order), 0) + 1
                FROM gate_items
                WHERE phase_id = :phaseId
                """)
                .param("phaseId", phaseId)
                .query(Integer.class)
                .single();

        jdbcClient.sql("""
                INSERT INTO gate_items (phase_id, sort_order, label, completed)
                VALUES (:phaseId, :sortOrder, :label, FALSE)
                """)
                .param("phaseId", phaseId)
                .param("sortOrder", nextSort)
                .param("label", label)
                .update();
    }

    public int deleteItem(long itemId) {
        return jdbcClient.sql("DELETE FROM gate_items WHERE id = :itemId")
                .param("itemId", itemId)
                .update();
    }

    public void replaceItemsForPhase(long phaseId, java.util.List<RestoredGateItem> items) {
        jdbcClient.sql("DELETE FROM gate_items WHERE phase_id = :phaseId")
                .param("phaseId", phaseId)
                .update();
        int order = 1;
        for (RestoredGateItem item : items) {
            jdbcClient.sql("""
                    INSERT INTO gate_items (phase_id, sort_order, label, completed)
                    VALUES (:phaseId, :sortOrder, :label, :completed)
                    """)
                    .param("phaseId", phaseId)
                    .param("sortOrder", order++)
                    .param("label", item.label())
                    .param("completed", item.completed())
                    .update();
        }
    }

    public record RestoredGateItem(String label, boolean completed) {
    }

    public int updatePhaseEvidence(
            long phaseId,
            String repoUrl,
            String liveUrl,
            String writeupUrl,
            boolean gateCompleted
    ) {
        return jdbcClient.sql("""
                UPDATE phases
                SET repo_url = :repoUrl,
                    live_url = :liveUrl,
                    writeup_url = :writeupUrl,
                    gate_completed = :gateCompleted
                WHERE id = :phaseId
                """)
                .param("phaseId", phaseId)
                .param("repoUrl", repoUrl, Types.VARCHAR)
                .param("liveUrl", liveUrl, Types.VARCHAR)
                .param("writeupUrl", writeupUrl, Types.VARCHAR)
                .param("gateCompleted", gateCompleted)
                .update();
    }
}
