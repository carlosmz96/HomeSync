package com.homesync.task.service;

import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.homesync.household.service.HouseholdService;
import com.homesync.task.dto.CreateTaskRecurrenceRequest;
import com.homesync.task.dto.TaskRecurrenceResponse;
import com.homesync.task.entity.Task;
import com.homesync.task.entity.TaskRecurrenceRule;
import com.homesync.task.repository.TaskRecurrenceRuleRepository;
import com.homesync.task.repository.TaskRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TaskRecurrenceManagementService {

    private final TaskRecurrenceRuleRepository recurrenceRuleRepository;
    private final TaskRepository taskRepository;
    private final HouseholdService householdService;

    @Transactional
    public TaskRecurrenceResponse createRecurrence(
            UUID householdId,
            UUID taskId,
            CreateTaskRecurrenceRequest request) {

        Task task = findTask(householdId, taskId);

        if (recurrenceRuleRepository
                .findByHouseholdIdAndTaskId(householdId, taskId)
                .isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La tarea ya tiene una regla de recurrencia.");
        }

        TaskRecurrenceRule rule = buildRule(householdId, taskId, request);

        try {
            recurrenceRuleRepository.saveAndFlush(rule);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La tarea ya tiene una regla de recurrencia.");
        }

        task.markRecurring(true);
        taskRepository.save(task);

        return TaskRecurrenceResponse.from(rule);
    }

    @Transactional(readOnly = true)
    public TaskRecurrenceResponse getRecurrence(
            UUID householdId,
            UUID taskId) {

        findTask(householdId, taskId);

        TaskRecurrenceRule rule = findRule(householdId, taskId);

        return TaskRecurrenceResponse.from(rule);
    }

    @Transactional
    public TaskRecurrenceResponse updateRecurrence(
            UUID householdId,
            UUID taskId,
            CreateTaskRecurrenceRequest request) {

        Task task = findTask(householdId, taskId);
        TaskRecurrenceRule rule = findRule(householdId, taskId);

        try {
            rule.updateConfiguration(
                    request.frequency(),
                    request.intervalValue(),
                    request.startDate(),
                    request.endDate(),
                    request.startTime(),
                    request.dueTime(),
                    request.daysOfWeek(),
                    request.dayOfMonth(),
                    request.durationMinutes(),
                    request.generationLeadDays());

            rule.activate();

        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage());
        }

        task.markRecurring(true);

        recurrenceRuleRepository.save(rule);
        taskRepository.save(task);

        return TaskRecurrenceResponse.from(rule);
    }

    @Transactional
    public void deactivateRecurrence(
            UUID householdId,
            UUID taskId) {

        Task task = findTask(householdId, taskId);
        TaskRecurrenceRule rule = findRule(householdId, taskId);

        rule.deactivate();
        task.markRecurring(false);

        recurrenceRuleRepository.save(rule);
        taskRepository.save(task);
    }

    private TaskRecurrenceRule buildRule(
            UUID householdId,
            UUID taskId,
            CreateTaskRecurrenceRequest request) {

        try {
            return new TaskRecurrenceRule(
                    UUID.randomUUID(),
                    householdId,
                    taskId,
                    request.frequency(),
                    request.intervalValue(),
                    request.startDate(),
                    request.endDate(),
                    request.startTime(),
                    request.dueTime(),
                    request.daysOfWeek(),
                    request.dayOfMonth(),
                    request.durationMinutes(),
                    request.generationLeadDays());

        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage());
        }
    }

    private Task findTask(UUID householdId, UUID taskId) {
        householdService.getHouseholdById(householdId);

        return taskRepository
                .findByIdAndHouseholdIdAndArchivedAtIsNull(taskId, householdId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Tarea no encontrada."));
    }

    private TaskRecurrenceRule findRule(
            UUID householdId,
            UUID taskId) {

        return recurrenceRuleRepository
                .findByHouseholdIdAndTaskId(householdId, taskId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Regla de recurrencia no encontrada."));
    }

}