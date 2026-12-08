package com.homesync.task.controller;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.homesync.task.dto.TaskOccurrenceResponse;
import com.homesync.task.dto.UpdateTaskOccurrenceStatusRequest;
import com.homesync.task.entity.TaskOccurrenceStatus;
import com.homesync.task.service.TaskOccurrenceManagementService;
import com.homesync.task.service.TaskOccurrenceQueryService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/households/{householdId}/tasks/{taskId}/occurrences")
public class TaskOccurrenceController {

    private final TaskOccurrenceQueryService taskOccurrenceQueryService;
    private final TaskOccurrenceManagementService taskOccurrenceManagementService;

    @GetMapping
    public Page<TaskOccurrenceResponse> getOccurrences(
            @PathVariable UUID householdId,
            @PathVariable UUID taskId,
            @RequestParam(required = false) TaskOccurrenceStatus status,
            @RequestParam(required = false) OffsetDateTime fromDate,
            @RequestParam(required = false) OffsetDateTime toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        return taskOccurrenceQueryService.getOccurrences(
                householdId,
                taskId,
                status,
                fromDate,
                toDate,
                page,
                size);
    }

    @GetMapping("/{occurrenceId}")
    public TaskOccurrenceResponse getOccurrence(
            @PathVariable UUID householdId,
            @PathVariable UUID taskId,
            @PathVariable UUID occurrenceId) {

        return taskOccurrenceManagementService.getOccurrence(
                householdId,
                taskId,
                occurrenceId);
    }

    @PatchMapping("/{occurrenceId}/status")
    public TaskOccurrenceResponse updateOccurrenceStatus(
            @PathVariable UUID householdId,
            @PathVariable UUID taskId,
            @PathVariable UUID occurrenceId,
            @Valid @RequestBody UpdateTaskOccurrenceStatusRequest request) {

        return taskOccurrenceManagementService.updateStatus(
                householdId,
                taskId,
                occurrenceId,
                request);
    }

}
