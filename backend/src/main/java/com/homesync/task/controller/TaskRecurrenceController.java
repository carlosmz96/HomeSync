package com.homesync.task.controller;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.homesync.task.dto.CreateTaskRecurrenceRequest;
import com.homesync.task.dto.TaskRecurrenceResponse;
import com.homesync.task.service.TaskRecurrenceManagementService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/households/{householdId}/tasks/{taskId}/recurrence")
@RequiredArgsConstructor
public class TaskRecurrenceController {

    private final TaskRecurrenceManagementService recurrenceManagementService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskRecurrenceResponse createRecurrence(
            @PathVariable UUID householdId,
            @PathVariable UUID taskId,
            @Valid @RequestBody CreateTaskRecurrenceRequest request) {

        return recurrenceManagementService.createRecurrence(
                householdId, taskId, request);
    }

    @GetMapping
    public TaskRecurrenceResponse getRecurrence(
            @PathVariable UUID householdId,
            @PathVariable UUID taskId) {

        return recurrenceManagementService.getRecurrence(
                householdId, taskId);
    }

    @PutMapping
    public TaskRecurrenceResponse updateRecurrence(
            @PathVariable UUID householdId,
            @PathVariable UUID taskId,
            @Valid @RequestBody CreateTaskRecurrenceRequest request) {

        return recurrenceManagementService.updateRecurrence(
                householdId, taskId, request);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateRecurrence(
            @PathVariable UUID householdId,
            @PathVariable UUID taskId) {

        recurrenceManagementService.deactivateRecurrence(
                householdId, taskId);
    }

}
