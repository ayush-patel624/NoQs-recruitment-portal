package com.noqs.hireflow.resume;

import com.noqs.hireflow.common.exception.ApiException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Service
public class AnalysisService {

    private final JdbcClient jdbc;
    private final ApplicationEventPublisher events;
    private final ObjectMapper json;

    public AnalysisService(JdbcClient jdbc, ApplicationEventPublisher events, ObjectMapper json) {
        this.jdbc = jdbc;
        this.events = events;
        this.json = json;
    }

    /** Each run is a new row, so earlier results remain for audit (BR-02). */
    @Transactional
    public void queue(UUID resumeId) {
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO resume_analyses (id, resume_id, state) VALUES (:id, :resumeId, 'PENDING')")
                .param("id", id)
                .param("resumeId", resumeId)
                .update();
        events.publishEvent(new AnalysisRequested(id));
    }

    @Transactional
    public void rerun(UUID applicationId) {
        // Lock the resume row so two clicks cannot queue two runs.
        UUID resumeId = jdbc.sql("SELECT id FROM resumes WHERE application_id = :id FOR UPDATE")
                .param("id", applicationId)
                .query(UUID.class)
                .optional()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Resume not found"));
        long active = jdbc.sql("SELECT COUNT(*) FROM resume_analyses WHERE resume_id = :id AND state IN ('PENDING','RUNNING')")
                .param("id", resumeId)
                .query(Long.class)
                .single();
        if (active == 0) {
            queue(resumeId);
        }
    }

    public Map<String, Object> latest(UUID applicationId) {
        record Row(String state, String result, String error) {
        }
        Row row = jdbc.sql("""
                SELECT ra.state, ra.result::text, ra.error FROM resume_analyses ra
                JOIN resumes r ON r.id = ra.resume_id
                WHERE r.application_id = :id
                ORDER BY ra.created_at DESC LIMIT 1
                """)
                .param("id", applicationId)
                .query((rs, n) -> new Row(rs.getString(1), rs.getString(2), rs.getString(3)))
                .optional()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Analysis not available yet"));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("state", row.state());
        if (row.result() != null) {
            json.readTree(row.result()).properties()
                    .forEach(entry -> body.put(entry.getKey(), entry.getValue()));
        }
        if ("FAILED".equals(row.state())) {
            body.put("error", row.error());
        }
        return body;
    }

    /** Picks up work that was interrupted by a restart. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void resumeUnfinished() {
        jdbc.sql("UPDATE resume_analyses SET state = 'PENDING' WHERE state = 'RUNNING'").update();
        jdbc.sql("SELECT id FROM resume_analyses WHERE state = 'PENDING'")
                .query(UUID.class)
                .list()
                .forEach(id -> events.publishEvent(new AnalysisRequested(id)));
    }
}