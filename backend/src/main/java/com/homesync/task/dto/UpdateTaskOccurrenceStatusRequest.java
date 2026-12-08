package com.homesync.task.dto;

import com.homesync.task.entity.TaskOccurrenceStatus;

import jakarta.validation.constraints.NotNull;

public record UpdateTaskOccurrenceStatusRequest(

        @NotNull(message = "El estado de la ocurrencia es obligatorio.")
        TaskOccurrenceStatus status

) {
}