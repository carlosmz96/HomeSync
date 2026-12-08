package com.homesync.task.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.homesync.task.entity.TaskOccurrence;
import com.homesync.task.entity.TaskOccurrenceStatus;

public interface TaskOccurrenceRepository extends JpaRepository<TaskOccurrence, UUID>,
        JpaSpecificationExecutor<TaskOccurrence> {

    List<TaskOccurrence> findByHouseholdIdAndTaskIdOrderByStartsAtAsc(
            UUID householdId,
            UUID taskId);

    Optional<TaskOccurrence> findByIdAndHouseholdIdAndTaskId(
            UUID id,
            UUID householdId,
            UUID taskId);

    boolean existsByTaskIdAndDueAt(
            UUID taskId,
            OffsetDateTime dueAt);

    @Query("""
            SELECT occurrence
            FROM TaskOccurrence occurrence
            WHERE occurrence.householdId = :householdId
              AND occurrence.taskId = :taskId
              AND (:status IS NULL OR occurrence.status = :status)
              AND (:fromDate IS NULL OR occurrence.startsAt >= :fromDate)
              AND (:toDate IS NULL OR occurrence.startsAt <= :toDate)
            """)
    Page<TaskOccurrence> findOccurrences(
            @Param("householdId") UUID householdId,
            @Param("taskId") UUID taskId,
            @Param("status") TaskOccurrenceStatus status,
            @Param("fromDate") OffsetDateTime fromDate,
            @Param("toDate") OffsetDateTime toDate,
            Pageable pageable);

}
