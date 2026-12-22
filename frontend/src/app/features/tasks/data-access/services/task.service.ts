import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_CONFIG } from '../../../../core/config/api.config';

import { Task } from '../models/task.model';
import { CreateTaskRequest } from '../models/create-task-request.model';
import { UpdateTaskRequest } from '../models/update-task-request.model';
import { UpdateTaskStatusRequest } from '../models/update-task-status-request.model';
import { TaskAssignment, AssignTaskRequest } from '../models/task-assignment.model';

@Injectable({
  providedIn: 'root',
})
export class TaskService {
  private readonly http = inject(HttpClient);

  private readonly apiUrl = `${API_CONFIG.baseUrl}/households`;

  getTasks(householdId: string): Observable<Task[]> {
    return this.http.get<Task[]>(`${this.apiUrl}/${householdId}/tasks`);
  }

  getTask(householdId: string, taskId: string): Observable<Task> {
    return this.http.get<Task>(`${this.apiUrl}/${householdId}/tasks/${taskId}`);
  }

  createTask(householdId: string, request: CreateTaskRequest): Observable<Task> {
    return this.http.post<Task>(`${this.apiUrl}/${householdId}/tasks`, request);
  }

  updateTask(householdId: string, taskId: string, request: UpdateTaskRequest): Observable<Task> {
    return this.http.patch<Task>(`${this.apiUrl}/${householdId}/tasks/${taskId}`, request);
  }

  updateTaskStatus(
    householdId: string,
    taskId: string,
    request: UpdateTaskStatusRequest,
  ): Observable<Task> {
    return this.http.patch<Task>(`${this.apiUrl}/${householdId}/tasks/${taskId}/status`, request);
  }

  archiveTask(householdId: string, taskId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${householdId}/tasks/${taskId}`);
  }

  assignTask(
    householdId: string,
    taskId: string,
    request: AssignTaskRequest,
  ): Observable<TaskAssignment> {
    return this.http.post<TaskAssignment>(
      `${this.apiUrl}/${householdId}/tasks/${taskId}/assignments`,
      request,
    );
  }

  getTaskAssignments(householdId: string, taskId: string): Observable<TaskAssignment[]> {
    return this.http.get<TaskAssignment[]>(
      `${this.apiUrl}/${householdId}/tasks/${taskId}/assignments`,
    );
  }

  unassignTask(householdId: string, taskId: string, assignmentId: string): Observable<void> {
    return this.http.delete<void>(
      `${this.apiUrl}/${householdId}/tasks/${taskId}/assignments/${assignmentId}`,
    );
  }

  getArchivedTasks(householdId: string): Observable<Task[]> {
    return this.http.get<Task[]>(`${this.apiUrl}/${householdId}/tasks/archived`);
  }

  restoreTask(householdId: string, taskId: string): Observable<Task> {
    return this.http.patch<Task>(`${this.apiUrl}/${householdId}/tasks/${taskId}/restore`, {});
  }
}
