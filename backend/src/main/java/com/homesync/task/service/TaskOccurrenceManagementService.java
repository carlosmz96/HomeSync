package com.homesync.task.service;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.homesync.household.service.HouseholdService;
import com.homesync.task.dto.TaskOccurrenceResponse;
import com.homesync.task.dto.UpdateTaskOccurrenceStatusRequest;
import com.homesync.task.entity.TaskOccurrence;
import com.homesync.task.repository.TaskOccurrenceRepository;
import com.homesync.task.repository.TaskRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskOccurrenceManagementService {

    private final TaskOccurrenceRepository taskOccurrenceRepository;
    private final TaskRepository taskRepository;
    private final HouseholdService householdService;

    public TaskOccurrenceResponse getOccurrence(
            UUID householdId,
            UUID taskId,
            UUID occurrenceId) {

        validateAccess(householdId, taskId);

        TaskOccurrence occurrence = findOccurrence(
                householdId,
                taskId,
                occurrenceId);

        return TaskOccurrenceResponse.from(occurrence);
    }

    @Transactional
    public TaskOccurrenceResponse updateStatus(
            UUID householdId,
            UUID taskId,
            UUID occurrenceId,
            UpdateTaskOccurrenceStatusRequest request) {

        validateAccess(householdId, taskId);

        TaskOccurrence occurrence = findOccurrence(
                householdId,
                taskId,
                occurrenceId);

        occurrence.changeStatus(request.status());

        return TaskOccurrenceResponse.from(
                taskOccurrenceRepository.save(occurrence));
    }

    private void validateAccess(UUID householdId, UUID taskId) {
        householdService.getHouseholdById(householdId);

        taskRepository.findByIdAndHouseholdIdAndArchivedAtIsNull(
                taskId,
                householdId).orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Tarea no encontrada."));
    }

    private TaskOccurrence findOccurrence(
            UUID householdId,
            UUID taskId,
            UUID occurrenceId) {

        return taskOccurrenceRepository
                .findByIdAndHouseholdIdAndTaskId(
                        occurrenceId,
                        householdId,
                        taskId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ocurrencia no encontrada."));
    }

}
