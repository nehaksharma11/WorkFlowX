package com.workflowx.leave;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApprovalHistoryRepository extends JpaRepository<ApprovalHistory, Long> {
    @EntityGraph(attributePaths = "actor")
    List<ApprovalHistory> findAllByLeaveRequestIdOrderByCreatedAtAsc(Long leaveRequestId);
}
