package com.noqs.hireflow.job;

import com.noqs.hireflow.common.api.PageResponse;
import com.noqs.hireflow.common.security.CurrentUser;
import com.noqs.hireflow.common.security.CurrentUserResolver;
import com.noqs.hireflow.common.security.UserRole;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final JobService jobs;
    private final CurrentUserResolver users;

    public JobController(JobService jobs, CurrentUserResolver users) {
        this.jobs = jobs;
        this.users = users;
    }

    @GetMapping
    public PageResponse<JobResponse> list(
            Authentication authentication,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return jobs.list(title, department, type, status, isHr(authentication), page, size);
    }

    @GetMapping("/{id}")
    public JobResponse get(Authentication authentication, @PathVariable UUID id) {
        return jobs.get(id, isHr(authentication));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JobResponse create(Authentication authentication, @Valid @RequestBody JobRequest request) {
        return jobs.create(request, hr(authentication).id());
    }

    @PutMapping("/{id}")
    public JobResponse update(Authentication authentication, @PathVariable UUID id,
            @Valid @RequestBody JobRequest request) {
        return jobs.update(id, request, hr(authentication).id());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(Authentication authentication, @PathVariable UUID id) {
        jobs.archive(id, hr(authentication).id());
    }

    private CurrentUser hr(Authentication authentication) {
        return users.requireRole(authentication, UserRole.ADMIN);
    }

    /** Anonymous visitors reach the public job endpoints with no authentication. */
    private boolean isHr(Authentication authentication) {
        return authentication != null && users.resolve(authentication).isAdmin();
    }
}