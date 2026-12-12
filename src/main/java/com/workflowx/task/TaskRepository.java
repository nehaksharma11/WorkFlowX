package com.workflowx.task;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.lang.Nullable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {
    @Override
    @EntityGraph(attributePaths = {"creator", "assignee"})
    Page<Task> findAll(@Nullable Specification<Task> specification, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select task from Task task where task.id = :id")
    Optional<Task> findByIdForUpdate(@Param("id") Long id);

    long countByStatus(TaskStatus status);

    @Query("""
            select count(task) from Task task
            where (task.creator.id = :userId
                or (:employeeId is not null and task.assignee.id = :employeeId))
              and (:status is null or task.status = :status)
            """)
    long countVisibleToUser(@Param("userId") Long userId,
                            @Param("employeeId") Long employeeId,
                            @Param("status") TaskStatus status);

    @Query("""
            select count(task) from Task task
            where task.dueDate < :today and task.status <> :completedStatus
            """)
    long countOverdue(@Param("today") LocalDate today,
                      @Param("completedStatus") TaskStatus completedStatus);

    @Query("""
            select count(task) from Task task
            where (task.creator.id = :userId
                or (:employeeId is not null and task.assignee.id = :employeeId))
              and task.dueDate < :today and task.status <> :completedStatus
            """)
    long countOverdueVisibleToUser(@Param("userId") Long userId,
                                   @Param("employeeId") Long employeeId,
                                   @Param("today") LocalDate today,
                                   @Param("completedStatus") TaskStatus completedStatus);
}
