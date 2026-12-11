package com.workflowx.leave;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Year;
import java.util.List;

@RestController
@RequestMapping("/api/leave-balances")
public class LeaveBalanceController {
    private final LeaveBalanceService leaveBalances;

    public LeaveBalanceController(LeaveBalanceService leaveBalances) {
        this.leaveBalances = leaveBalances;
    }

    @GetMapping("/my")
    public List<LeaveBalanceResponse> findMine(
            Authentication authentication,
            @RequestParam(required = false) Integer year) {
        return leaveBalances.findMine(authentication.getName(),
                year == null ? Year.now().getValue() : year);
    }

    @GetMapping("/{employeeId}")
    public List<LeaveBalanceResponse> findForEmployee(
            Authentication authentication,
            @PathVariable Long employeeId,
            @RequestParam(required = false) Integer year) {
        return leaveBalances.findForEmployee(authentication.getName(), employeeId,
                year == null ? Year.now().getValue() : year);
    }

    @PutMapping("/{employeeId}/{leaveType}/{year}")
    public ResponseEntity<LeaveBalanceResponse> setAllocation(
            Authentication authentication,
            @PathVariable Long employeeId,
            @PathVariable LeaveType leaveType,
            @PathVariable int year,
            @Valid @RequestBody LeaveBalanceRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(leaveBalances.setAllocation(
                authentication.getName(), employeeId, leaveType, year, request.allocatedDays()));
    }
}
