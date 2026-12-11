package com.workflowx.task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.List;

public interface TaskHistoryRepository extends JpaRepository<TaskHistory, Long> {
    @EntityGraph(attributePaths = "actor")
    List<TaskHistory> findAllByTaskIdOrderByChangedAtAsc(Long taskId);
}
