package com.homesync.task.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;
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
import com.homesync.task.dto.CreateTaskRecurrenceRequest;
import com.homesync.task.dto.TaskRecurrenceResponse;
import com.homesync.task.entity.Task;
import com.homesync.task.entity.TaskPriority;
import com.homesync.task.entity.TaskRecurrenceFrequency;
import com.homesync.task.entity.TaskRecurrenceRule;
import com.homesync.task.repository.TaskRecurrenceRuleRepository;
import com.homesync.task.repository.TaskRepository;

import lombok.RequiredArgsConstructor;

@SpringBootTest
@Transactional
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class TaskRecurrenceManagementServiceIntegrationTest {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Europe/Madrid");

    private final TaskRecurrenceManagementService recurrenceManagementService;
    private final HouseholdService householdService;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final TaskRecurrenceRuleRepository recurrenceRuleRepository;

    private User currentUser;
    private Household household;
    private Task task;

    @BeforeEach
    void setUp() {
        currentUser = createUser();
        authenticateAs(currentUser);

        household = householdService.createHousehold("Hogar de prueba");
        task = createTask(household.getId(), currentUser.getId());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createRecurrence_shouldPersistDailyRuleAndMarkTaskAsRecurring() {
        TaskRecurrenceResponse response = recurrenceManagementService.createRecurrence(
                household.getId(),
                task.getId(),
                dailyRequest());

        TaskRecurrenceRule savedRule = recurrenceRuleRepository
                .findByHouseholdIdAndTaskId(household.getId(), task.getId())
                .orElseThrow();

        Task savedTask = taskRepository.findById(task.getId()).orElseThrow();

        assertNotNull(response.id());
        assertEquals(TaskRecurrenceFrequency.DAILY, savedRule.getFrequency());
        assertTrue(savedRule.isActive());
        assertTrue(savedTask.isRecurring());
        assertEquals(1, savedRule.getIntervalValue());
        assertNotNull(savedRule.getNextOccurrenceAt());
    }

    @Test
    void createRecurrence_shouldPersistWeeklyRuleWithConfiguredDays() {
        recurrenceManagementService.createRecurrence(
                household.getId(),
                task.getId(),
                weeklyRequest());

        TaskRecurrenceRule savedRule = recurrenceRuleRepository
                .findByHouseholdIdAndTaskId(household.getId(), task.getId())
                .orElseThrow();

        assertEquals(TaskRecurrenceFrequency.WEEKLY, savedRule.getFrequency());
        assertArrayEquals(
                new Short[] { 1, 3, 5 },
                savedRule.getDaysOfWeek());
        assertEquals(null, savedRule.getDayOfMonth());
    }

    @Test
    void createRecurrence_shouldPersistMonthlyRuleWithConfiguredDay() {
        recurrenceManagementService.createRecurrence(
                household.getId(),
                task.getId(),
                monthlyRequest());

        TaskRecurrenceRule savedRule = recurrenceRuleRepository
                .findByHouseholdIdAndTaskId(household.getId(), task.getId())
                .orElseThrow();

        assertEquals(TaskRecurrenceFrequency.MONTHLY, savedRule.getFrequency());
        assertEquals((short) 15, savedRule.getDayOfMonth());
        assertEquals(null, savedRule.getDaysOfWeek());
    }

    @Test
    void createRecurrence_shouldReturnConflictWhenRuleAlreadyExists() {
        recurrenceManagementService.createRecurrence(
                household.getId(),
                task.getId(),
                dailyRequest());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> recurrenceManagementService.createRecurrence(
                        household.getId(),
                        task.getId(),
                        dailyRequest()));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void getRecurrence_shouldReturnExistingRule() {
        recurrenceManagementService.createRecurrence(
                household.getId(),
                task.getId(),
                dailyRequest());

        TaskRecurrenceResponse response = recurrenceManagementService.getRecurrence(
                household.getId(),
                task.getId());

        assertEquals(task.getId(), response.taskId());
        assertEquals(household.getId(), response.householdId());
        assertEquals(TaskRecurrenceFrequency.DAILY, response.frequency());
        assertTrue(response.active());
    }

    @Test
    void updateRecurrence_shouldUpdateConfigurationAndReactivateRule() {
        recurrenceManagementService.createRecurrence(
                household.getId(),
                task.getId(),
                dailyRequest());

        recurrenceManagementService.deactivateRecurrence(
                household.getId(),
                task.getId());

        TaskRecurrenceResponse response = recurrenceManagementService.updateRecurrence(
                household.getId(),
                task.getId(),
                weeklyRequest());

        TaskRecurrenceRule savedRule = recurrenceRuleRepository
                .findByHouseholdIdAndTaskId(household.getId(), task.getId())
                .orElseThrow();

        Task savedTask = taskRepository.findById(task.getId()).orElseThrow();

        assertTrue(response.active());
        assertTrue(savedRule.isActive());
        assertEquals(TaskRecurrenceFrequency.WEEKLY, savedRule.getFrequency());
        assertArrayEquals(
                new Short[] { 1, 3, 5 },
                savedRule.getDaysOfWeek());
        assertTrue(savedTask.isRecurring());
    }

    @Test
    void deactivateRecurrence_shouldDeactivateRuleAndMarkTaskAsNotRecurring() {
        recurrenceManagementService.createRecurrence(
                household.getId(),
                task.getId(),
                dailyRequest());

        recurrenceManagementService.deactivateRecurrence(
                household.getId(),
                task.getId());

        TaskRecurrenceRule savedRule = recurrenceRuleRepository
                .findByHouseholdIdAndTaskId(household.getId(), task.getId())
                .orElseThrow();

        Task savedTask = taskRepository.findById(task.getId()).orElseThrow();

        assertFalse(savedRule.isActive());
        assertFalse(savedTask.isRecurring());
    }

    @Test
    void createRecurrence_shouldReturnBadRequestWhenWeeklyDaysAreMissing() {
        CreateTaskRecurrenceRequest invalidRequest = new CreateTaskRecurrenceRequest(
                TaskRecurrenceFrequency.WEEKLY,
                1,
                LocalDate.now(DEFAULT_ZONE).plusDays(1),
                null,
                LocalTime.of(9, 0),
                LocalTime.of(10, 0),
                null,
                null,
                60,
                7);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> recurrenceManagementService.createRecurrence(
                        household.getId(),
                        task.getId(),
                        invalidRequest));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void createRecurrence_shouldReturnNotFoundWhenUserDoesNotBelongToHousehold() {
        User anotherUser = createUser();
        authenticateAs(anotherUser);

        Household anotherHousehold = householdService.createHousehold(
                "Otro hogar");

        Task anotherTask = createTask(
                anotherHousehold.getId(),
                anotherUser.getId());

        authenticateAs(currentUser);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> recurrenceManagementService.createRecurrence(
                        anotherHousehold.getId(),
                        anotherTask.getId(),
                        dailyRequest()));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    private CreateTaskRecurrenceRequest dailyRequest() {
        return new CreateTaskRecurrenceRequest(
                TaskRecurrenceFrequency.DAILY,
                1,
                LocalDate.now(DEFAULT_ZONE).plusDays(1),
                null,
                LocalTime.of(9, 0),
                LocalTime.of(10, 0),
                null,
                null,
                60,
                7);
    }

    private CreateTaskRecurrenceRequest weeklyRequest() {
        return new CreateTaskRecurrenceRequest(
                TaskRecurrenceFrequency.WEEKLY,
                1,
                LocalDate.now(DEFAULT_ZONE).plusDays(1),
                null,
                LocalTime.of(9, 0),
                LocalTime.of(10, 0),
                new Short[] { 1, 3, 5 },
                null,
                60,
                7);
    }

    private CreateTaskRecurrenceRequest monthlyRequest() {
        return new CreateTaskRecurrenceRequest(
                TaskRecurrenceFrequency.MONTHLY,
                1,
                LocalDate.now(DEFAULT_ZONE).plusDays(1),
                null,
                LocalTime.of(9, 0),
                LocalTime.of(10, 0),
                null,
                (short) 15,
                60,
                7);
    }

    private Task createTask(UUID householdId, UUID userId) {
        Task newTask = new Task(
                UUID.randomUUID(),
                householdId,
                userId,
                "Tarea de prueba",
                "Descripción de prueba",
                TaskPriority.MEDIUM,
                null);

        return taskRepository.save(newTask);
    }

    private User createUser() {
        OffsetDateTime now = OffsetDateTime.now(DEFAULT_ZONE);
        String email = UUID.randomUUID() + "@homesync.test";

        User user = new User(
                UUID.randomUUID(),
                email,
                email.toLowerCase(),
                "test-password-hash",
                "Usuario de prueba",
                UserStatus.ACTIVE,
                now,
                now);

        return userRepository.save(user);
    }

    private void authenticateAs(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(
                        user,
                        null,
                        List.of()));
    }

}
