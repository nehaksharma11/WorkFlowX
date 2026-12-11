package com.workflowx.task;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskService tasks;

    public TaskController(TaskService tasks) {
        this.tasks = tasks;
    }

    @PostMapping
    public ResponseEntity<TaskResponse> create(Authentication authentication,
                                               @Valid @RequestBody TaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tasks.create(authentication.getName(), request));
    }

    @GetMapping
    public Page<TaskResponse> findAll(
            Authentication authentication,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueBefore,
            @RequestParam(required = false) String q,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return tasks.findAll(authentication.getName(), status, priority, assigneeId,
                dueBefore, q, pageable);
    }

    @GetMapping("/{id}")
    public TaskResponse findById(Authentication authentication, @PathVariable Long id) {
        return tasks.findById(authentication.getName(), id);
    }

    @PatchMapping("/{id}/status")
    public TaskResponse updateStatus(Authentication authentication,
                                     @PathVariable Long id,
                                     @Valid @RequestBody TaskStatusRequest request) {
        return tasks.updateStatus(authentication.getName(), id, request.status());
    }

    @PostMapping("/{id}/comments")
    public ResponseEntity<TaskCommentResponse> addComment(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @RequestBody TaskCommentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(tasks.addComment(authentication.getName(), id, request));
    }

    @GetMapping("/{id}/comments")
    public List<TaskCommentResponse> findComments(Authentication authentication,
                                                  @PathVariable Long id) {
        return tasks.findComments(authentication.getName(), id);
    }

    @GetMapping("/{id}/history")
    public List<TaskHistoryResponse> findHistory(Authentication authentication,
                                                 @PathVariable Long id) {
        return tasks.findHistory(authentication.getName(), id);
    }
}
