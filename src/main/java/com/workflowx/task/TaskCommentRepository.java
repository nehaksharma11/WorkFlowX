package com.workflowx.task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.List;

public interface TaskCommentRepository extends JpaRepository<TaskComment, Long> {
    @EntityGraph(attributePaths = "author")
    List<TaskComment> findAllByTaskIdOrderByCreatedAtAsc(Long taskId);
}
