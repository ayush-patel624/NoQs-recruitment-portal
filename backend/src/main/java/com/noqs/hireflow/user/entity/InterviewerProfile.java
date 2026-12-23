package com.noqs.hireflow.user.entity;

import com.noqs.hireflow.common.entity.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Referenced by assignments.interviewer_id and slots.interviewer_id. */
@Entity
@Table(name = "interviewer_profiles")
public class InterviewerProfile extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    private String designation;

    @JdbcTypeCode(SqlTypes.ARRAY)
    private List<String> expertise;

    protected InterviewerProfile() {}

    public InterviewerProfile(User user) { this.user = user; }

    public User getUser() { return user; }
    public String getDesignation() { return designation; }
    public void setDesignation(String designation) { this.designation = designation; }
    public List<String> getExpertise() { return expertise; }
    public void setExpertise(List<String> expertise) { this.expertise = expertise; }
}