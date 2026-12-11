package com.workflowx.leave;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/leave-requests")
public class LeaveRequestController {
    private final LeaveRequestService leaveRequests;

    public LeaveRequestController(LeaveRequestService leaveRequests) {
        this.leaveRequests = leaveRequests;
    }

    @PostMapping
    public ResponseEntity<LeaveRequestResponse> submit(
            Authentication authentication,
            @Valid @RequestBody LeaveRequestRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(leaveRequests.submit(authentication.getName(), request));
    }

    @GetMapping("/my")
    public Page<LeaveRequestResponse> findMine(
            Authentication authentication,
            @PageableDefault(size = 20) Pageable pageable) {
        return leaveRequests.findMine(authentication.getName(), pageable);
    }

    @GetMapping("/pending")
    public Page<LeaveRequestResponse> findPending(
            Authentication authentication,
            @PageableDefault(size = 20) Pageable pageable) {
        return leaveRequests.findPending(authentication.getName(), pageable);
    }

    @GetMapping("/{id}")
    public LeaveRequestResponse findById(Authentication authentication, @PathVariable Long id) {
        return leaveRequests.findById(authentication.getName(), id);
    }

    @PostMapping("/{id}/approve")
    public LeaveRequestResponse approve(Authentication authentication,
                                        @PathVariable Long id,
                                        @Valid @RequestBody(required = false)
                                        LeaveDecisionRequest request) {
        return leaveRequests.approve(authentication.getName(), id,
                request == null ? null : request.comment());
    }

    @PostMapping("/{id}/reject")
    public LeaveRequestResponse reject(Authentication authentication,
                                      @PathVariable Long id,
                                      @Valid @RequestBody(required = false)
                                      LeaveDecisionRequest request) {
        return leaveRequests.reject(authentication.getName(), id,
                request == null ? null : request.comment());
    }

    @GetMapping("/{id}/history")
    public List<ApprovalHistoryResponse> findHistory(Authentication authentication,
                                                     @PathVariable Long id) {
        return leaveRequests.findHistory(authentication.getName(), id);
    }
}
