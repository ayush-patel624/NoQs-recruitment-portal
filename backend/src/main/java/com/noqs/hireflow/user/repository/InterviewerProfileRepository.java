package com.noqs.hireflow.user.repository;

import com.noqs.hireflow.user.entity.InterviewerProfile;
import com.noqs.hireflow.user.entity.UserStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InterviewerProfileRepository extends JpaRepository<InterviewerProfile, UUID> {
    Optional<InterviewerProfile> findByUserId(UUID userId);

    @EntityGraph(attributePaths = "user")
    Optional<InterviewerProfile> findWithUserById(UUID id);

    @Override
    @EntityGraph(attributePaths = "user")
    Page<InterviewerProfile> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "user")
    Page<InterviewerProfile> findByUserStatus(UserStatus status, Pageable pageable);
}