package com.noqs.hireflow.application;

import com.noqs.hireflow.common.api.PageResponse;
import com.noqs.hireflow.common.security.CurrentUser;
import com.noqs.hireflow.common.security.CurrentUserResolver;
import com.noqs.hireflow.common.security.UserRole;
import com.noqs.hireflow.resume.AnalysisService;
import com.noqs.hireflow.resume.ResumeStorage;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationService applications;
    private final AnalysisService analyses;
    private final ResumeStorage storage;
    private final CurrentUserResolver users;

    public ApplicationController(ApplicationService applications, AnalysisService analyses,
            ResumeStorage storage, CurrentUserResolver users) {
        this.applications = applications;
        this.analyses = analyses;
        this.storage = storage;
        this.users = users;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationResponse submit(
            Authentication authentication,
            @Valid @RequestPart("data") SubmitApplicationRequest data,
            @RequestPart("resume") MultipartFile resume) {
        return applications.submit(data, resume, users.requireRole(authentication, UserRole.CANDIDATE));
    }

    @GetMapping("/my")
    public PageResponse<ApplicationResponse> mine(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return applications.listMine(users.requireRole(authentication, UserRole.CANDIDATE), page, size);
    }

    @GetMapping
    public PageResponse<ApplicationResponse> search(
            Authentication authentication,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID jobId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        CurrentUser caller = users.requireRole(authentication, UserRole.ADMIN, UserRole.INTERVIEWER);
        return applications.search(caller, q, jobId, status, from, to, sort, page, size);
    }

    @GetMapping("/{id}")
    public ApplicationResponse get(Authentication authentication, @PathVariable UUID id) {
        return applications.get(id, users.resolve(authentication));
    }

    @GetMapping("/{id}/resume")
    public ResponseEntity<Resource> resume(Authentication authentication, @PathVariable UUID id) {
        ApplicationService.ResumeFile file = applications.resume(id, users.resolve(authentication));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mimeType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(storage.load(file.storageKey()));
    }

    @PostMapping("/{id}/withdraw")
    public ApplicationResponse withdraw(Authentication authentication, @PathVariable UUID id) {
        return applications.withdraw(id, users.requireRole(authentication, UserRole.CANDIDATE));
    }

    @PatchMapping("/{id}/status")
    public ApplicationResponse status(Authentication authentication, @PathVariable UUID id,
            @Valid @RequestBody UpdateStatusRequest request) {
        return applications.updateStatus(id, request, users.requireRole(authentication, UserRole.ADMIN));
    }

    @GetMapping("/{id}/analysis")
    public Map<String, Object> analysis(Authentication authentication, @PathVariable UUID id) {
        users.requireRole(authentication, UserRole.ADMIN);
        return analyses.latest(id);
    }

    @PostMapping("/{id}/analysis")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> rerun(Authentication authentication, @PathVariable UUID id) {
        users.requireRole(authentication, UserRole.ADMIN);
        analyses.rerun(id);
        return Map.of("state", "PENDING");
    }
}