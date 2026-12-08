package com.homesync.task.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.homesync.task.entity.TaskOccurrence;
import com.homesync.task.entity.TaskOccurrenceStatus;

public record TaskOccurrenceResponse(
        UUID id,
        UUID householdId,
        UUID taskId,
        OffsetDateTime startsAt,
        OffsetDateTime dueAt,
        TaskOccurrenceStatus status,
        OffsetDateTime completedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static TaskOccurrenceResponse from(TaskOccurrence occurrence) {
        return new TaskOccurrenceResponse(
                occurrence.getId(),
                occurrence.getHouseholdId(),
                occurrence.getTaskId(),
                occurrence.getStartsAt(),
                occurrence.getDueAt(),
                occurrence.getStatus(),
                occurrence.getCompletedAt(),
                occurrence.getCreatedAt(),
                occurrence.getUpdatedAt());
    }
}