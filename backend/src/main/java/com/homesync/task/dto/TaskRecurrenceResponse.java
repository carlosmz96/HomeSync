package com.homesync.task.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.homesync.task.entity.TaskRecurrenceFrequency;
import com.homesync.task.entity.TaskRecurrenceRule;

public record TaskRecurrenceResponse(
        UUID id,
        UUID householdId,
        UUID taskId,
        TaskRecurrenceFrequency frequency,
        int intervalValue,
        LocalDate startDate,
        LocalDate endDate,
        LocalTime startTime,
        LocalTime dueTime,
        Short[] daysOfWeek,
        Short dayOfMonth,
        int durationMinutes,
        int generationLeadDays,
        OffsetDateTime nextOccurrenceAt,
        boolean active,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static TaskRecurrenceResponse from(TaskRecurrenceRule rule) {
        return new TaskRecurrenceResponse(
                rule.getId(),
                rule.getHouseholdId(),
                rule.getTaskId(),
                rule.getFrequency(),
                rule.getIntervalValue(),
                rule.getStartDate(),
                rule.getEndDate(),
                rule.getStartTime(),
                rule.getDueTime(),
                rule.getDaysOfWeek(),
                rule.getDayOfMonth(),
                rule.getDurationMinutes(),
                rule.getGenerationLeadDays(),
                rule.getNextOccurrenceAt(),
                rule.isActive(),
                rule.getCreatedAt(),
                rule.getUpdatedAt());
    }
}