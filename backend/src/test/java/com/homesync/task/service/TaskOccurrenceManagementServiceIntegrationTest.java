package com.homesync.task.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.homesync.household.entity.Household;
import com.homesync.household.service.HouseholdService;
import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.repository.UserRepository;
import com.homesync.task.dto.TaskOccurrenceResponse;
import com.homesync.task.dto.UpdateTaskOccurrenceStatusRequest;
import com.homesync.task.entity.Task;
import com.homesync.task.entity.TaskOccurrence;
import com.homesync.task.entity.TaskOccurrenceStatus;
import com.homesync.task.entity.TaskPriority;
import com.homesync.task.repository.TaskOccurrenceRepository;
import com.homesync.task.repository.TaskRepository;

import lombok.RequiredArgsConstructor;

@SpringBootTest
@Transactional
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class TaskOccurrenceManagementServiceIntegrationTest {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Europe/Madrid");

    private final TaskOccurrenceManagementService occurrenceManagementService;
    private final HouseholdService householdService;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final TaskOccurrenceRepository occurrenceRepository;

    private User currentUser;
    private Household household;
    private Task task;
    private TaskOccurrence occurrence;

    @BeforeEach
    void setUp() {
        currentUser = createUser();
        authenticateAs(currentUser);

        household = householdService.createHousehold("Hogar de prueba");
        task = createTask(household.getId(), currentUser.getId());
        occurrence = createOccurrence(household.getId(), task.getId());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getOccurrence_shouldReturnExistingOccurrence() {
        TaskOccurrenceResponse response = occurrenceManagementService.getOccurrence(
                household.getId(),
                task.getId(),
                occurrence.getId());

        assertEquals(occurrence.getId(), response.id());
        assertEquals(household.getId(), response.householdId());
        assertEquals(task.getId(), response.taskId());
        assertEquals(TaskOccurrenceStatus.PENDING, response.status());
        assertNull(response.completedAt());
    }

    @Test
    void getOccurrence_shouldReturnNotFoundWhenOccurrenceDoesNotExist() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> occurrenceManagementService.getOccurrence(
                        household.getId(),
                        task.getId(),
                        UUID.randomUUID()));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void getOccurrence_shouldReturnNotFoundWhenOccurrenceBelongsToAnotherTask() {
        Task anotherTask = createTask(
                household.getId(),
                currentUser.getId());

        TaskOccurrence anotherOccurrence = createOccurrence(
                household.getId(),
                anotherTask.getId());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> occurrenceManagementService.getOccurrence(
                        household.getId(),
                        task.getId(),
                        anotherOccurrence.getId()));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void getOccurrence_shouldReturnNotFoundWhenUserDoesNotBelongToHousehold() {
        User anotherUser = createUser();
        authenticateAs(anotherUser);

        Household anotherHousehold = householdService.createHousehold(
                "Otro hogar");

        Task anotherTask = createTask(
                anotherHousehold.getId(),
                anotherUser.getId());

        TaskOccurrence anotherOccurrence = createOccurrence(
                anotherHousehold.getId(),
                anotherTask.getId());

        authenticateAs(currentUser);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> occurrenceManagementService.getOccurrence(
                        anotherHousehold.getId(),
                        anotherTask.getId(),
                        anotherOccurrence.getId()));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void updateStatus_shouldChangeStatusToInProgress() {
        TaskOccurrenceResponse response = occurrenceManagementService.updateStatus(
                household.getId(),
                task.getId(),
                occurrence.getId(),
                new UpdateTaskOccurrenceStatusRequest(
                        TaskOccurrenceStatus.IN_PROGRESS));

        TaskOccurrence savedOccurrence = findOccurrence();

        assertEquals(TaskOccurrenceStatus.IN_PROGRESS, response.status());
        assertEquals(TaskOccurrenceStatus.IN_PROGRESS, savedOccurrence.getStatus());
        assertNull(savedOccurrence.getCompletedAt());
    }

    @Test
    void updateStatus_shouldSetCompletedAtWhenCompleted() {
        TaskOccurrenceResponse response = occurrenceManagementService.updateStatus(
                household.getId(),
                task.getId(),
                occurrence.getId(),
                new UpdateTaskOccurrenceStatusRequest(
                        TaskOccurrenceStatus.COMPLETED));

        TaskOccurrence savedOccurrence = findOccurrence();

        assertEquals(TaskOccurrenceStatus.COMPLETED, response.status());
        assertNotNull(response.completedAt());
        assertNotNull(savedOccurrence.getCompletedAt());
    }

    @Test
    void updateStatus_shouldClearCompletedAtWhenReturningToPending() {
        occurrenceManagementService.updateStatus(
                household.getId(),
                task.getId(),
                occurrence.getId(),
                new UpdateTaskOccurrenceStatusRequest(
                        TaskOccurrenceStatus.COMPLETED));

        occurrenceManagementService.updateStatus(
                household.getId(),
                task.getId(),
                occurrence.getId(),
                new UpdateTaskOccurrenceStatusRequest(
                        TaskOccurrenceStatus.PENDING));

        TaskOccurrence savedOccurrence = findOccurrence();

        assertEquals(TaskOccurrenceStatus.PENDING, savedOccurrence.getStatus());
        assertNull(savedOccurrence.getCompletedAt());
    }

    @Test
    void updateStatus_shouldReturnNotFoundWhenTaskIsArchived() {
        task.archive();
        taskRepository.save(task);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> occurrenceManagementService.updateStatus(
                        household.getId(),
                        task.getId(),
                        occurrence.getId(),
                        new UpdateTaskOccurrenceStatusRequest(
                                TaskOccurrenceStatus.COMPLETED)));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    private TaskOccurrence findOccurrence() {
        return occurrenceRepository.findByIdAndHouseholdIdAndTaskId(
                occurrence.getId(),
                household.getId(),
                task.getId()).orElseThrow();
    }

    private TaskOccurrence createOccurrence(UUID householdId, UUID taskId) {
        OffsetDateTime startsAt = OffsetDateTime.now(DEFAULT_ZONE).plusDays(1);

        return occurrenceRepository.save(new TaskOccurrence(
                UUID.randomUUID(),
                householdId,
                taskId,
                startsAt,
                startsAt.plusHours(1)));
    }

    private Task createTask(UUID householdId, UUID userId) {
        return taskRepository.save(new Task(
                UUID.randomUUID(),
                householdId,
                userId,
                "Tarea de prueba",
                "Descripción de prueba",
                TaskPriority.MEDIUM,
                null));
    }

    private User createUser() {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String email = UUID.randomUUID() + "@homesync.test";

        return userRepository.save(new User(
                UUID.randomUUID(),
                email,
                email.toLowerCase(),
                "test-password-hash",
                "Usuario de prueba",
                UserStatus.ACTIVE,
                now,
                now));
    }

    private void authenticateAs(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        user,
                        null,
                        List.of()));
    }

}
