package com.noqs.hireflow.application;

import com.noqs.hireflow.common.api.PageResponse;
import com.noqs.hireflow.common.exception.ApiException;
import com.noqs.hireflow.common.security.CurrentUser;
import com.noqs.hireflow.resume.AnalysisService;
import com.noqs.hireflow.resume.ResumeStorage;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ApplicationService {

    private static final String FROM = """
            FROM applications a
            JOIN jobs j ON j.id = a.job_id
            JOIN candidate_profiles cp ON cp.id = a.candidate_id
            JOIN users u ON u.id = cp.user_id
            LEFT JOIN resumes r ON r.application_id = a.id
            LEFT JOIN LATERAL (
                SELECT ra.match_score FROM resume_analyses ra
                WHERE ra.resume_id = r.id AND ra.state = 'DONE'
                ORDER BY ra.created_at DESC LIMIT 1) s ON true
            LEFT JOIN LATERAL (
                SELECT ip.user_id, iu.name, s2.round_no
                FROM assignments s2
                JOIN interviewer_profiles ip ON ip.id = s2.interviewer_id
                JOIN users iu ON iu.id = ip.user_id
                WHERE s2.application_id = a.id
                ORDER BY s2.round_no DESC, s2.created_at DESC LIMIT 1) i ON true
            """;

    private static final String SELECT = """
            SELECT a.*, j.title AS job_title, u.id AS user_id, u.name AS user_name, u.email,
                   r.file_name, s.match_score, i.user_id AS interviewer_user_id,
                   i.name AS interviewer_name, i.round_no
            """;

    private static final String ASSIGNED = """
            EXISTS (SELECT 1 FROM assignments x JOIN interviewer_profiles p ON p.id = x.interviewer_id
                    WHERE x.application_id = a.id AND p.user_id = :callerId)
            """;

    private static final String FILTER = """
            WHERE (CAST(:q AS text) IS NULL OR position(lower(:q) IN lower(u.name)) > 0
                   OR position(lower(:q) IN lower(u.email)) > 0)
              AND (CAST(:jobId AS uuid) IS NULL OR a.job_id = :jobId)
              AND (CAST(:status AS text) IS NULL OR a.status = :status)
              AND (CAST(:from AS timestamptz) IS NULL OR a.created_at >= :from)
              AND (CAST(:to AS timestamptz) IS NULL OR a.created_at < :to)
              AND (:hr OR\s""" + ASSIGNED + ")\n";

    public record ResumeFile(String storageKey, String fileName, String mimeType) {
    }

    private final JdbcClient jdbc;
    private final ResumeStorage storage;
    private final AnalysisService analyses;

    public ApplicationService(JdbcClient jdbc, ResumeStorage storage, AnalysisService analyses) {
        this.jdbc = jdbc;
        this.storage = storage;
        this.analyses = analyses;
    }

    @Transactional
    public ApplicationResponse submit(SubmitApplicationRequest request, MultipartFile file, CurrentUser caller) {
        boolean open = jdbc.sql("SELECT COUNT(*) FROM jobs WHERE id = :id AND status = 'OPEN' AND deadline >= :today")
                .param("id", request.jobId())
                .param("today", LocalDate.now(ZoneOffset.UTC))
                .query(Long.class)
                .single() > 0;
        if (!open) {
            throw new ApiException(HttpStatus.CONFLICT, "JOB_CLOSED", "This job is no longer accepting applications");
        }

        UUID candidateId = candidateProfileId(caller.id());
        UUID applicationId = UUID.randomUUID();
        try {
            jdbc.sql("""
                    INSERT INTO applications (id, job_id, candidate_id, phone, linkedin_url,
                                              portfolio_url, additional_info, status)
                    VALUES (:id, :jobId, :candidateId, :phone, :linkedin, :portfolio, :info, 'APPLIED')
                    """)
                    .param("id", applicationId)
                    .param("jobId", request.jobId())
                    .param("candidateId", candidateId)
                    .param("phone", request.phone().trim())
                    .param("linkedin", request.linkedinUrl())
                    .param("portfolio", request.portfolioUrl())
                    .param("info", request.additionalInfo())
                    .update();
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_APPLICATION", "You have already applied for this job");
        }

        ResumeStorage.StoredResume stored = storage.store(file);
        deleteFileOnRollback(stored.storageKey());
        UUID resumeId = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO resumes (id, application_id, storage_key, file_name, mime_type, size_bytes)
                VALUES (:id, :applicationId, :key, :name, :mime, :size)
                """)
                .param("id", resumeId)
                .param("applicationId", applicationId)
                .param("key", stored.storageKey())
                .param("name", stored.fileName())
                .param("mime", stored.mimeType())
                .param("size", stored.sizeBytes())
                .update();
        history(applicationId, null, "APPLIED", caller.id());
        analyses.queue(resumeId); // runs after this transaction commits
        return load(applicationId, false);
    }

    public PageResponse<ApplicationResponse> listMine(CurrentUser caller, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        long total = jdbc.sql("""
                SELECT COUNT(*) FROM applications a
                JOIN candidate_profiles cp ON cp.id = a.candidate_id
                WHERE cp.user_id = :userId
                """)
                .param("userId", caller.id())
                .query(Long.class)
                .single();
        List<ApplicationResponse> items = jdbc.sql(SELECT + FROM
                        + " WHERE cp.user_id = :userId ORDER BY a.created_at DESC, a.id LIMIT :limit OFFSET :offset")
                .param("userId", caller.id())
                .param("limit", safeSize)
                .param("offset", (long) safePage * safeSize)
                .query((rs, n) -> map(rs, false))
                .list();
        return new PageResponse<>(items, safePage, safeSize, total);
    }

    /** HR sees everything; interviewers only applications assigned to them. */
    public PageResponse<ApplicationResponse> search(CurrentUser caller, String q, UUID jobId, String status,
            String from, String to, String sort, int page, int size) {
        boolean hr = caller.isAdmin();
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        // Whitelist only: the sort value is never concatenated into SQL.
        String order = switch (sort == null ? "" : sort) {
            case "createdAt,asc" -> "a.created_at ASC";
            case "matchScore,desc" -> hr ? "s.match_score DESC NULLS LAST" : "a.created_at DESC";
            case "matchScore,asc" -> hr ? "s.match_score ASC NULLS LAST" : "a.created_at DESC";
            default -> "a.created_at DESC";
        };

        long total = filtered("SELECT COUNT(*) " + FROM + FILTER, caller, q, jobId, status, from, to)
                .query(Long.class)
                .single();
        List<ApplicationResponse> items = filtered(
                SELECT + FROM + FILTER + " ORDER BY " + order + ", a.id LIMIT :limit OFFSET :offset",
                caller, q, jobId, status, from, to)
                .param("limit", safeSize)
                .param("offset", (long) safePage * safeSize)
                .query((rs, n) -> map(rs, hr))
                .list();
        return new PageResponse<>(items, safePage, safeSize, total);
    }

    public ApplicationResponse get(UUID id, CurrentUser caller) {
        requireAccess(id, caller);
        return load(id, caller.isAdmin());
    }

    public ResumeFile resume(UUID id, CurrentUser caller) {
        requireAccess(id, caller);
        return jdbc.sql("SELECT storage_key, file_name, mime_type FROM resumes WHERE application_id = :id")
                .param("id", id)
                .query((rs, n) -> new ResumeFile(rs.getString(1), rs.getString(2), rs.getString(3)))
                .optional()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Resume not found"));
    }

    @Transactional
    public ApplicationResponse withdraw(UUID id, CurrentUser caller) {
        requireAccess(id, caller);
        ApplicationResponse current = load(id, false);
        if (!ApplicationStatusRules.canWithdraw(current.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_TRANSITION",
                    "Cannot withdraw now. Cancel any scheduled interview first.");
        }
        change(id, current.status(), "WITHDRAWN", current.version(), caller.id());
        return load(id, false);
    }

    @Transactional
    public ApplicationResponse updateStatus(UUID id, UpdateStatusRequest request, CurrentUser hr) {
        ApplicationResponse current = load(id, true);
        if (!ApplicationStatusRules.hrCanMove(current.status(), request.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_TRANSITION",
                    "Cannot change status from " + current.status() + " to " + request.status());
        }
        change(id, current.status(), request.status(), request.version(), hr.id());
        jdbc.sql("""
                INSERT INTO audit_log (actor_id, action, target_type, target_id)
                VALUES (:actor, :action, 'APPLICATION', :target)
                """)
                .param("actor", hr.id())
                .param("action", "STATUS_" + request.status())
                .param("target", id)
                .update();
        return load(id, true);
    }

    private void change(UUID id, String from, String to, int version, UUID actorId) {
        int updated = jdbc.sql("""
                UPDATE applications SET status = :to, version = version + 1, updated_at = now()
                WHERE id = :id AND status = :from AND version = :version
                """)
                .param("to", to)
                .param("id", id)
                .param("from", from)
                .param("version", version)
                .update();
        if (updated == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_TRANSITION",
                    "The application was changed by someone else. Reload and try again.");
        }
        history(id, from, to, actorId);
    }

    private void history(UUID applicationId, String from, String to, UUID actorId) {
        jdbc.sql("""
                INSERT INTO status_history (application_id, from_status, to_status, changed_by)
                VALUES (:id, :from, :to, :actor)
                """)
                .param("id", applicationId)
                .param("from", from)
                .param("to", to)
                .param("actor", actorId)
                .update();
    }

    /** 404 if missing, 403 if the caller is not HR, the owner or an assigned interviewer. */
    private void requireAccess(UUID id, CurrentUser caller) {
        boolean allowed = jdbc.sql("SELECT (:hr OR cp.user_id = :callerId OR " + ASSIGNED + """
                ) FROM applications a JOIN candidate_profiles cp ON cp.id = a.candidate_id WHERE a.id = :id
                """)
                .param("hr", caller.isAdmin())
                .param("callerId", caller.id())
                .param("id", id)
                .query(Boolean.class)
                .optional()
                .orElseThrow(ApplicationService::notFound);
        if (!allowed) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied");
        }
    }

    /** Candidate profiles are created at registration; this covers accounts that do not have one yet. */
    private UUID candidateProfileId(UUID userId) {
        jdbc.sql("INSERT INTO candidate_profiles (user_id) VALUES (:userId) ON CONFLICT (user_id) DO NOTHING")
                .param("userId", userId)
                .update();
        return jdbc.sql("SELECT id FROM candidate_profiles WHERE user_id = :userId")
                .param("userId", userId)
                .query(UUID.class)
                .single();
    }

    private JdbcClient.StatementSpec filtered(String sql, CurrentUser caller, String q, UUID jobId,
            String status, String from, String to) {
        return jdbc.sql(sql)
                .param("q", q == null || q.isBlank() ? null : q.trim())
                .param("jobId", jobId)
                .param("status", status == null || status.isBlank() ? null : status)
                .param("from", parseDate(from, false))
                .param("to", parseDate(to, true))
                .param("hr", caller.isAdmin())
                .param("callerId", caller.id());
    }

    /** Accepts an ISO instant or a plain date; a plain "to" date includes that whole day. */
    private static Timestamp parseDate(String value, boolean end) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            if (value.length() == 10) {
                LocalDate date = LocalDate.parse(value);
                return Timestamp.from((end ? date.plusDays(1) : date).atStartOfDay(ZoneOffset.UTC).toInstant());
            }
            return Timestamp.from(Instant.parse(value));
        } catch (DateTimeParseException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Invalid date: " + value);
        }
    }

    private ApplicationResponse load(UUID id, boolean hr) {
        return jdbc.sql(SELECT + FROM + " WHERE a.id = :id")
                .param("id", id)
                .query((rs, n) -> map(rs, hr))
                .optional()
                .orElseThrow(ApplicationService::notFound);
    }

    private ApplicationResponse map(ResultSet rs, boolean hr) throws SQLException {
        UUID interviewerId = rs.getObject("interviewer_user_id", UUID.class);
        return new ApplicationResponse(
                rs.getObject("id", UUID.class),
                new ApplicationResponse.JobRef(rs.getObject("job_id", UUID.class), rs.getString("job_title")),
                new ApplicationResponse.CandidateRef(rs.getObject("user_id", UUID.class),
                        rs.getString("user_name"), rs.getString("email")),
                rs.getString("phone"), rs.getString("linkedin_url"), rs.getString("portfolio_url"),
                rs.getString("additional_info"), rs.getString("file_name"), rs.getString("status"),
                rs.getInt("version"), rs.getTimestamp("created_at").toInstant(),
                hr ? rs.getObject("match_score", Integer.class) : null,
                hr && interviewerId != null
                        ? new ApplicationResponse.InterviewerRef(interviewerId,
                                rs.getString("interviewer_name"), rs.getInt("round_no"))
                        : null);
    }

    private void deleteFileOnRollback(String storageKey) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    storage.delete(storageKey);
                }
            }
        });
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Application not found");
    }
}