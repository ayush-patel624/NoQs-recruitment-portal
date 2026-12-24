package com.noqs.hireflow.resume;

import com.noqs.hireflow.ai.ResumeRedactor;
import com.noqs.hireflow.ai.ResumeScreener;
import java.sql.Array;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Screens resumes in the background. It never changes application status: HR decides. */
@Component
class AnalysisWorker {

    private static final Logger log = LoggerFactory.getLogger(AnalysisWorker.class);
    private static final int MAX_ATTEMPTS = 3;

    private record Input(UUID resumeId, String storageKey, String text, String candidateName,
            ResumeScreener.JobProfile job) {
    }

    private final JdbcClient jdbc;
    private final ResumeStorage storage;
    private final ResumeTextExtractor extractor;
    private final ResumeScreener screener;

    AnalysisWorker(JdbcClient jdbc, ResumeStorage storage, ResumeTextExtractor extractor, ResumeScreener screener) {
        this.jdbc = jdbc;
        this.storage = storage;
        this.extractor = extractor;
        this.screener = screener;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void run(AnalysisRequested event) {
        UUID id = event.analysisId();
        int claimed = jdbc.sql("UPDATE resume_analyses SET state = 'RUNNING', updated_at = now() WHERE id = :id AND state = 'PENDING'")
                .param("id", id)
                .update();
        if (claimed == 0) {
            return;
        }
        try {
            Input input = load(id);
            String text = input.text();
            if (text == null) {
                text = extractor.extract(storage.resolve(input.storageKey()));
                jdbc.sql("UPDATE resumes SET extracted_text = :text, updated_at = now() WHERE id = :id")
                        .param("text", text)
                        .param("id", input.resumeId())
                        .update();
            }
            if (text.isBlank()) {
                fail(id, "No readable text in the resume (it may be a scanned image)");
                return;
            }
            screen(id, input.job(), ResumeRedactor.redact(text, input.candidateName()));
        } catch (Exception e) {
            log.warn("Resume analysis {} failed", id, e);
            fail(id, "Could not process the resume");
        }
    }

    private void screen(UUID id, ResumeScreener.JobProfile job, String resumeText) throws InterruptedException {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            jdbc.sql("UPDATE resume_analyses SET attempts = :n WHERE id = :id")
                    .param("n", attempt)
                    .param("id", id)
                    .update();
            try {
                ResumeScreener.Result result = screener.screen(job, resumeText);
                jdbc.sql("""
                        UPDATE resume_analyses
                        SET state = 'DONE', result = CAST(:result AS jsonb), match_score = :score,
                            model = :model, prompt_version = :version, error = NULL, updated_at = now()
                        WHERE id = :id
                        """)
                        .param("result", result.json())
                        .param("score", result.matchScore())
                        .param("model", result.model())
                        .param("version", result.promptVersion())
                        .param("id", id)
                        .update();
                return;
            } catch (ResumeScreener.NotConfiguredException e) {
                fail(id, e.getMessage());
                return;
            } catch (Exception e) {
                log.warn("Screening attempt {} for analysis {} failed: {}", attempt, id, e.getMessage());
                if (attempt < MAX_ATTEMPTS) {
                    Thread.sleep(5_000L * attempt);
                }
            }
        }
        fail(id, "AI screening is unavailable. HR can rerun it.");
    }

    private Input load(UUID analysisId) {
        return jdbc.sql("""
                SELECT r.id, r.storage_key, r.extracted_text, u.name,
                       j.title, j.description, j.required_skills, j.experience, j.education
                FROM resume_analyses ra
                JOIN resumes r ON r.id = ra.resume_id
                JOIN applications a ON a.id = r.application_id
                JOIN jobs j ON j.id = a.job_id
                JOIN candidate_profiles cp ON cp.id = a.candidate_id
                JOIN users u ON u.id = cp.user_id
                WHERE ra.id = :id
                """)
                .param("id", analysisId)
                .query((rs, n) -> {
                    Array skills = rs.getArray("required_skills");
                    List<String> required = Arrays.asList((String[]) skills.getArray());
                    return new Input(
                            rs.getObject("id", UUID.class), rs.getString("storage_key"),
                            rs.getString("extracted_text"), rs.getString("name"),
                            new ResumeScreener.JobProfile(rs.getString("title"), rs.getString("description"),
                                    required, rs.getString("experience"), rs.getString("education")));
                })
                .single();
    }

    private void fail(UUID id, String reason) {
        jdbc.sql("UPDATE resume_analyses SET state = 'FAILED', error = :error, updated_at = now() WHERE id = :id")
                .param("error", reason)
                .param("id", id)
                .update();
    }
}