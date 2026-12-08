package com.homesync.task.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import com.homesync.household.entity.Household;
import com.homesync.household.repository.HouseholdMembershipRepository;
import com.homesync.household.service.HouseholdService;
import com.homesync.identity.entity.User;
import com.homesync.identity.entity.UserStatus;
import com.homesync.identity.repository.UserRepository;
import com.homesync.task.dto.CreateTaskRecurrenceRequest;
import com.homesync.task.entity.Task;
import com.homesync.task.entity.TaskAssignment;
import com.homesync.task.entity.TaskOccurrence;
import com.homesync.task.entity.TaskPriority;
import com.homesync.task.entity.TaskRecurrenceFrequency;
import com.homesync.task.entity.TaskRecurrenceRule;
import com.homesync.task.repository.TaskAssignmentRepository;
import com.homesync.task.repository.TaskOccurrenceRepository;
import com.homesync.task.repository.TaskRecurrenceRuleRepository;
import com.homesync.task.repository.TaskRepository;

import lombok.RequiredArgsConstructor;

@SpringBootTest
@Transactional
@RequiredArgsConstructor(onConstructor_ = @Autowired)
class TaskRecurrenceServiceIntegrationTest {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Europe/Madrid");

    private final TaskRecurrenceService recurrenceService;
    private final TaskRecurrenceManagementService recurrenceManagementService;
    private final HouseholdService householdService;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final TaskOccurrenceRepository occurrenceRepository;
    private final TaskRecurrenceRuleRepository recurrenceRuleRepository;
    private final TaskAssignmentRepository assignmentRepository;
    private final HouseholdMembershipRepository membershipRepository;

    private User currentUser;
    private Household household;
    private Task task;

    @BeforeEach
    void setUp() {
        currentUser = createUser();
        authenticateAs(currentUser);

        household = householdService.createHousehold("Hogar de prueba");
        task = createTask();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void generateOccurrences_shouldPersistOccurrencesWithinGenerationWindow() {
        createDailyRecurrence(2);

        int generated = recurrenceService.generateOccurrences();

        List<TaskOccurrence> occurrences = findOccurrences();

        assertEquals(3, generated);
        assertEquals(3, occurrences.size());

        LocalDate today = LocalDate.now(DEFAULT_ZONE);

        assertEquals(today, occurrenceDate(occurrences.get(0)));
        assertEquals(today.plusDays(1), occurrenceDate(occurrences.get(1)));
        assertEquals(today.plusDays(2), occurrenceDate(occurrences.get(2)));

        TaskRecurrenceRule rule = findRule();

        assertEquals(
                today.plusDays(3),
                rule.getNextOccurrenceAt()
                        .atZoneSameInstant(DEFAULT_ZONE)
                        .toLocalDate());
    }

    @Test
    void generateOccurrences_shouldNotCreateDuplicatesWhenExecutedAgain() {
        createDailyRecurrence(1);

        int firstExecution = recurrenceService.generateOccurrences();
        int secondExecution = recurrenceService.generateOccurrences();

        assertEquals(2, firstExecution);
        assertEquals(0, secondExecution);
        assertEquals(2, findOccurrences().size());
    }

    @Test
    void generateOccurrences_shouldCopyDefaultAssignmentsToOccurrences() {
        createDailyRecurrence(1);

        UUID membershipId = membershipRepository
                .findByHouseholdIdAndUserIdAndStatus(
                        household.getId(),
                        currentUser.getId(),
                        "ACTIVE")
                .orElseThrow()
                .getId();

        assignmentRepository.save(new TaskAssignment(
                UUID.randomUUID(),
                household.getId(),
                task.getId(),
                membershipId));

        int generated = recurrenceService.generateOccurrences();

        List<TaskAssignment> occurrenceAssignments = assignmentRepository
                .findAll()
                .stream()
                .filter(assignment -> task.getId().equals(assignment.getTaskId()))
                .filter(assignment -> assignment.getOccurrenceId() != null)
                .toList();

        assertEquals(2, generated);
        assertEquals(2, occurrenceAssignments.size());

        assertTrue(occurrenceAssignments.stream()
                .allMatch(assignment -> assignment.getMembershipId().equals(membershipId)));
    }

    @Test
    void generateOccurrences_shouldDeactivateRuleWhenTaskIsArchived() {
        createDailyRecurrence(1);

        task.archive();
        taskRepository.save(task);

        int generated = recurrenceService.generateOccurrences();

        assertEquals(0, generated);
        assertFalse(findRule().isActive());
        assertTrue(findOccurrences().isEmpty());
    }

    @Test
    void generateOccurrences_shouldNotGenerateOutsideConfiguredWindow() {
        CreateTaskRecurrenceRequest request = new CreateTaskRecurrenceRequest(
                TaskRecurrenceFrequency.DAILY,
                1,
                LocalDate.now(DEFAULT_ZONE).plusDays(10),
                null,
                LocalTime.of(9, 0),
                LocalTime.of(10, 0),
                null,
                null,
                60,
                2);

        recurrenceManagementService.createRecurrence(
                household.getId(),
                task.getId(),
                request);

        OffsetDateTime originalNextOccurrence = findRule().getNextOccurrenceAt();

        int generated = recurrenceService.generateOccurrences();

        assertEquals(0, generated);
        assertTrue(findOccurrences().isEmpty());
        assertEquals(originalNextOccurrence, findRule().getNextOccurrenceAt());
        assertTrue(findRule().isActive());
    }

    private void createDailyRecurrence(int generationLeadDays) {
        CreateTaskRecurrenceRequest request = new CreateTaskRecurrenceRequest(
                TaskRecurrenceFrequency.DAILY,
                1,
                LocalDate.now(DEFAULT_ZONE),
                null,
                LocalTime.of(0, 1),
                LocalTime.of(0, 2),
                null,
                null,
                60,
                generationLeadDays);

        recurrenceManagementService.createRecurrence(
                household.getId(),
                task.getId(),
                request);
    }

    private List<TaskOccurrence> findOccurrences() {
        return occurrenceRepository
                .findByHouseholdIdAndTaskIdOrderByStartsAtAsc(
                        household.getId(),
                        task.getId());
    }

    private TaskRecurrenceRule findRule() {
        return recurrenceRuleRepository
                .findByHouseholdIdAndTaskId(
                        household.getId(),
                        task.getId())
                .orElseThrow();
    }

    private LocalDate occurrenceDate(TaskOccurrence occurrence) {
        return occurrence.getStartsAt()
                .atZoneSameInstant(DEFAULT_ZONE)
                .toLocalDate();
    }

    private Task createTask() {
        return taskRepository.save(new Task(
                UUID.randomUUID(),
                household.getId(),
                currentUser.getId(),
                "Tarea recurrente",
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
