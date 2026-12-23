package com.noqs.hireflow.user.controller;

import com.noqs.hireflow.common.response.PageResponse;
import com.noqs.hireflow.user.dto.UserDtos.InterviewerDto;
import com.noqs.hireflow.user.dto.UserDtos.InviteInterviewerRequest;
import com.noqs.hireflow.user.dto.UserDtos.UpdateInterviewerRequest;
import com.noqs.hireflow.user.entity.UserStatus;
import com.noqs.hireflow.user.service.InterviewerService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController("interviewerAdminController")
@RequestMapping("/api/interviewers")
@PreAuthorize("hasRole('ADMIN')")
public class InterviewerController {

    private final InterviewerService service;

    public InterviewerController(InterviewerService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<InterviewerDto> list(@RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size,
                                             @RequestParam(required = false) UserStatus status) {
        return service.list(page, size, status);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InterviewerDto invite(@Valid @RequestBody InviteInterviewerRequest request) {
        return service.invite(request);
    }

    @PatchMapping("/{id}")
    public InterviewerDto update(@PathVariable UUID id, @Valid @RequestBody UpdateInterviewerRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/invite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resendInvite(@PathVariable UUID id) {
        service.resendInvite(id);
    }
}