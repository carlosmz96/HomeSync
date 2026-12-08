package com.homesync.task.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class TaskRecurrenceRuleTest {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Europe/Madrid");

    @Test
    void constructor_shouldCalculateFirstSelectedWeekday() {
        TaskRecurrenceRule rule = createWeeklyRule(
                LocalDate.of(2026, 12, 8),
                1,
                new Short[] { 1, 3, 5 });

        assertEquals(
                LocalDate.of(2026, 12, 9),
                rule.getNextOccurrenceAt()
                        .atZoneSameInstant(DEFAULT_ZONE)
                        .toLocalDate());
    }

    @Test
    void constructor_shouldRespectWeeklyInterval() {
        TaskRecurrenceRule rule = createWeeklyRule(
                LocalDate.of(2026, 12, 8),
                2,
                new Short[] { 1 });

        assertEquals(
                LocalDate.of(2026, 12, 21),
                rule.getNextOccurrenceAt()
                        .atZoneSameInstant(DEFAULT_ZONE)
                        .toLocalDate());
    }

    @Test
    void constructor_shouldUseStartDateWhenItIsSelected() {
        TaskRecurrenceRule rule = createWeeklyRule(
                LocalDate.of(2026, 12, 8),
                1,
                new Short[] { 2, 4 });

        assertEquals(
                LocalDate.of(2026, 12, 8),
                rule.getNextOccurrenceAt()
                        .atZoneSameInstant(DEFAULT_ZONE)
                        .toLocalDate());
    }

    private TaskRecurrenceRule createWeeklyRule(
            LocalDate startDate,
            int interval,
            Short[] daysOfWeek) {

        return new TaskRecurrenceRule(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                TaskRecurrenceFrequency.WEEKLY,
                interval,
                startDate,
                null,
                LocalTime.of(9, 0),
                daysOfWeek,
                null,
                60,
                7);
    }

}
