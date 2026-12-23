package com.noqs.hireflow.job;

import com.noqs.hireflow.common.api.PageResponse;
import com.noqs.hireflow.common.exception.ApiException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobService {

    private static final String WHERE = """
            WHERE (CAST(:title AS text) IS NULL OR position(lower(:title) IN lower(title)) > 0)
              AND (CAST(:department AS text) IS NULL OR lower(department) = lower(:department))
              AND (CAST(:type AS text) IS NULL OR type = :type)
              AND (CAST(:status AS text) IS NULL OR status = :status)
              AND (:hr OR (status = 'OPEN' AND deadline >= :today))
            """;

    private final JdbcClient jdbc;

    public JobService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public PageResponse<JobResponse> list(String title, String department, String type, String status,
            boolean hr, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        long total = jdbc.sql("SELECT COUNT(*) FROM jobs " + WHERE)
                .param("title", blankToNull(title))
                .param("department", blankToNull(department))
                .param("type", blankToNull(type))
                .param("status", blankToNull(status))
                .param("hr", hr)
                .param("today", today)
                .query(Long.class)
                .single();

        List<JobResponse> items = jdbc.sql("SELECT * FROM jobs " + WHERE
                        + " ORDER BY created_at DESC, id LIMIT :limit OFFSET :offset")
                .param("title", blankToNull(title))
                .param("department", blankToNull(department))
                .param("type", blankToNull(type))
                .param("status", blankToNull(status))
                .param("hr", hr)
                .param("today", today)
                .param("limit", safeSize)
                .param("offset", (long) safePage * safeSize)
                .query(this::map)
                .list();

        return new PageResponse<>(items, safePage, safeSize, total);
    }

    /** Non-HR callers never see draft or archived jobs. */
    public JobResponse get(UUID id, boolean hr) {
        return jdbc.sql("SELECT * FROM jobs WHERE id = :id AND (:hr OR status IN ('OPEN','CLOSED'))")
                .param("id", id)
                .param("hr", hr)
                .query(this::map)
                .optional()
                .orElseThrow(JobService::notFound);
    }

    @Transactional
    public JobResponse create(JobRequest request, UUID actorId) {
        UUID id = UUID.randomUUID();
        bind(jdbc.sql("""
                INSERT INTO jobs (id, title, description, department, required_skills, experience,
                                  education, type, openings, deadline, status, created_by)
                VALUES (:id, :title, :description, :department, :skills, :experience,
                        :education, :type, :openings, :deadline, :status, :actorId)
                """), request)
                .param("id", id)
                .param("actorId", actorId)
                .update();
        audit(actorId, "JOB_CREATED", id);
        return get(id, true);
    }

    @Transactional
    public JobResponse update(UUID id, JobRequest request, UUID actorId) {
        int updated = bind(jdbc.sql("""
                UPDATE jobs SET title = :title, description = :description, department = :department,
                       required_skills = :skills, experience = :experience, education = :education,
                       type = :type, openings = :openings, deadline = :deadline, status = :status,
                       updated_at = now()
                WHERE id = :id AND status <> 'ARCHIVED'
                """), request)
                .param("id", id)
                .update();
        if (updated == 0) {
            get(id, true); // 404 if it does not exist
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_TRANSITION", "Archived jobs cannot be edited");
        }
        audit(actorId, "JOB_UPDATED", id);
        return get(id, true);
    }

    @Transactional
    public void archive(UUID id, UUID actorId) {
        int updated = jdbc.sql("UPDATE jobs SET status = 'ARCHIVED', updated_at = now() WHERE id = :id")
                .param("id", id)
                .update();
        if (updated == 0) {
            throw notFound();
        }
        audit(actorId, "JOB_ARCHIVED", id);
    }

    private JdbcClient.StatementSpec bind(JdbcClient.StatementSpec spec, JobRequest r) {
        return spec.param("title", r.title().trim())
                .param("description", r.description().trim())
                .param("department", r.department().trim())
                .param("skills", r.requiredSkills().stream().map(String::trim).distinct().toArray(String[]::new))
                .param("experience", blankToNull(r.experience()))
                .param("education", blankToNull(r.education()))
                .param("type", r.type())
                .param("openings", r.openings())
                .param("deadline", r.deadline())
                .param("status", r.status());
    }

    private void audit(UUID actorId, String action, UUID targetId) {
        jdbc.sql("INSERT INTO audit_log (actor_id, action, target_type, target_id) VALUES (:actor, :action, 'JOB', :target)")
                .param("actor", actorId)
                .param("action", action)
                .param("target", targetId)
                .update();
    }

    private JobResponse map(ResultSet rs, int rowNum) throws SQLException {
        String[] skills = (String[]) rs.getArray("required_skills").getArray();
        return new JobResponse(
                rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("description"),
                rs.getString("department"), Arrays.asList(skills), rs.getString("experience"),
                rs.getString("education"), rs.getString("type"), rs.getInt("openings"),
                rs.getObject("deadline", LocalDate.class), rs.getString("status"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Job not found");
    }
}