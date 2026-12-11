package com.workflowx.leave;

import com.workflowx.auth.UserAccount;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "approval_history")
public class ApprovalHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "leave_request_id", nullable = false)
    private LeaveRequest leaveRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_id", nullable = false)
    private UserAccount actor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LeaveStatus decision;

    @Column(length = 2000)
    private String comment;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ApprovalHistory() {}

    public ApprovalHistory(LeaveRequest leaveRequest, UserAccount actor,
                           LeaveStatus decision, String comment) {
        this.leaveRequest = leaveRequest;
        this.actor = actor;
        this.decision = decision;
        this.comment = comment;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public UserAccount getActor() { return actor; }
    public LeaveStatus getDecision() { return decision; }
    public String getComment() { return comment; }
    public Instant getCreatedAt() { return createdAt; }
}
