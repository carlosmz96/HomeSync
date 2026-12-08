package com.homesync.task.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import com.homesync.task.entity.TaskRecurrenceFrequency;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CreateTaskRecurrenceRequest(

        @NotNull(message = "La frecuencia es obligatoria.")
        TaskRecurrenceFrequency frequency,

        @Min(value = 1, message = "El intervalo debe ser mayor que cero.")
        int intervalValue,

        @NotNull(message = "La fecha inicial es obligatoria.")
        LocalDate startDate,

        LocalDate endDate,

        @NotNull(message = "La hora de inicio es obligatoria.")
        LocalTime startTime,

        @NotNull(message = "La hora de vencimiento es obligatoria.")
        LocalTime dueTime,

        Short[] daysOfWeek,

        @Min(1)
        @Max(31)
        Short dayOfMonth,

        @Min(value = 1, message = "La duración debe ser mayor que cero.")
        int durationMinutes,

        @Min(0)
        @Max(365)
        int generationLeadDays

) {
}