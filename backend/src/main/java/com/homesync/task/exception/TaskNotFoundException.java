package com.homesync.task.exception;

import java.util.UUID;

/**
 * TaskNotFoundException
 */
public class TaskNotFoundException extends RuntimeException {

    public TaskNotFoundException(UUID taskId) {
        super("Task not found: " + taskId);
    }

}
