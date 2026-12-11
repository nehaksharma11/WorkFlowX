package com.workflowx.leave;

import com.workflowx.employee.Employee;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "leave_balances", uniqueConstraints = @UniqueConstraint(
        name = "uq_leave_balance_employee_type_year",
        columnNames = {"employee_id", "leave_type", "leave_year"}))
public class LeaveBalance {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Enumerated(EnumType.STRING)
    @Column(name = "leave_type", nullable = false, length = 30)
    private LeaveType leaveType;

    @Column(name = "leave_year", nullable = false)
    private int year;

    @Column(name = "allocated_days", nullable = false)
    private int allocatedDays;

    @Column(name = "used_days", nullable = false)
    private int usedDays;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected LeaveBalance() {}

    public LeaveBalance(Employee employee, LeaveType leaveType, int year, int allocatedDays) {
        this.employee = employee;
        this.leaveType = leaveType;
        this.year = year;
        this.allocatedDays = allocatedDays;
        this.usedDays = 0;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void allocate(int days) {
        if (days < usedDays) {
            throw new IllegalArgumentException("Allocated leave cannot be less than used leave");
        }
        allocatedDays = days;
    }

    public void deduct(int days) {
        if (days < 0 || availableDays() < days) {
            throw new IllegalArgumentException("Insufficient leave balance");
        }
        usedDays += days;
    }

    public int availableDays() {
        return allocatedDays - usedDays;
    }

    public Long getId() { return id; }
    public Employee getEmployee() { return employee; }
    public LeaveType getLeaveType() { return leaveType; }
    public int getYear() { return year; }
    public int getAllocatedDays() { return allocatedDays; }
    public int getUsedDays() { return usedDays; }
}
