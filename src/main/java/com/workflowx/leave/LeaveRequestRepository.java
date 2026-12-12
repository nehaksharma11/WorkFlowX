package com.workflowx.leave;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {
    long countByStatus(LeaveStatus status);

    long countByEmployeeIdAndStatus(Long employeeId, LeaveStatus status);

    long countByApproverIdAndStatus(Long approverId, LeaveStatus status);

    Page<LeaveRequest> findAllByEmployeeIdOrderByCreatedAtDesc(Long employeeId, Pageable pageable);

    Page<LeaveRequest> findAllByStatusOrderByCreatedAtAsc(LeaveStatus status, Pageable pageable);

    Page<LeaveRequest> findAllByApproverIdAndStatusOrderByCreatedAtAsc(
            Long approverId, LeaveStatus status, Pageable pageable);

    boolean existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Long employeeId, java.util.Collection<LeaveStatus> statuses,
            LocalDate endDate, LocalDate startDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select request from LeaveRequest request where request.id = :id")
    Optional<LeaveRequest> findByIdForUpdate(@Param("id") Long id);
}
