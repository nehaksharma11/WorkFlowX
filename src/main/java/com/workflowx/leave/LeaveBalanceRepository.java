package com.workflowx.leave;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {
    List<LeaveBalance> findAllByEmployeeIdAndYearOrderByLeaveType(Long employeeId, int year);

    Optional<LeaveBalance> findByEmployeeIdAndLeaveTypeAndYear(
            Long employeeId, LeaveType leaveType, int year);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select balance from LeaveBalance balance
            where balance.employee.id = :employeeId
              and balance.leaveType = :leaveType
              and balance.year = :year
            """)
    Optional<LeaveBalance> findForUpdate(@Param("employeeId") Long employeeId,
                                         @Param("leaveType") LeaveType leaveType,
                                         @Param("year") int year);
}
