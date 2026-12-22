import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { API_CONFIG } from '../../../../core/config/api.config';
import { Task } from '../models/task.model';
import { TaskService } from './task.service';

describe('TaskService', () => {
  let service: TaskService;
  let httpTestingController: HttpTestingController;

  const apiUrl = `${API_CONFIG.baseUrl}/households`;

  const mockTask: Task = {
    id: 'task-1',
    householdId: 'household-1',
    createdBy: 'user-1',
    title: 'Limpiar cocina',
    description: 'Limpiar encimera y suelo',
    priority: 'HIGH',
    status: 'PENDING',
    dueAt: '2026-12-25T18:00:00+01:00',
    completedAt: null,
    recurring: false,
    createdAt: '2026-12-20T10:00:00+01:00',
    updatedAt: '2026-12-20T10:00:00+01:00',
    archivedAt: null,
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), TaskService],
    });

    service = TestBed.inject(TaskService);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  it('should get household tasks', () => {
    let result: Task[] | undefined;

    service.getTasks('household-1').subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${apiUrl}/household-1/tasks`);

    expect(request.request.method).toBe('GET');

    request.flush([mockTask]);

    expect(result).toEqual([mockTask]);
  });

  it('should get a task by id', () => {
    let result: Task | undefined;

    service.getTask('household-1', 'task-1').subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${apiUrl}/household-1/tasks/task-1`);

    expect(request.request.method).toBe('GET');

    request.flush(mockTask);

    expect(result).toEqual(mockTask);
  });

  it('should create a task', () => {
    const requestBody = {
      title: 'Limpiar cocina',
      description: 'Limpiar encimera y suelo',
      priority: 'HIGH' as const,
      dueAt: '2026-12-25T18:00:00+01:00',
    };

    let result: Task | undefined;

    service.createTask('household-1', requestBody).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${apiUrl}/household-1/tasks`);

    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(requestBody);

    request.flush(mockTask);

    expect(result).toEqual(mockTask);
  });

  it('should update a task', () => {
    const requestBody = {
      title: 'Limpiar toda la cocina',
      description: 'Limpiar encimera, suelo y muebles',
      priority: 'MEDIUM' as const,
      dueAt: null,
    };

    let result: Task | undefined;

    service.updateTask('household-1', 'task-1', requestBody).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${apiUrl}/household-1/tasks/task-1`);

    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual(requestBody);

    request.flush({
      ...mockTask,
      ...requestBody,
      priority: 'MEDIUM',
    });

    expect(result?.title).toBe(requestBody.title);
  });

  it('should update task status', () => {
    const requestBody = { status: 'COMPLETED' as const };

    let result: Task | undefined;

    service.updateTaskStatus('household-1', 'task-1', requestBody).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${apiUrl}/household-1/tasks/task-1/status`);

    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual(requestBody);

    request.flush({
      ...mockTask,
      status: 'COMPLETED',
    });

    expect(result?.status).toBe('COMPLETED');
  });

  it('should archive a task', () => {
    service.archiveTask('household-1', 'task-1').subscribe();

    const request = httpTestingController.expectOne(`${apiUrl}/household-1/tasks/task-1`);

    expect(request.request.method).toBe('DELETE');

    request.flush(null);
  });

  it('should get archived tasks', () => {
    const archivedTask: Task = {
      ...mockTask,
      archivedAt: '2026-12-21T10:00:00+01:00',
    };

    let result: Task[] | undefined;

    service.getArchivedTasks('household-1').subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${apiUrl}/household-1/tasks/archived`);

    expect(request.request.method).toBe('GET');

    request.flush([archivedTask]);

    expect(result).toEqual([archivedTask]);
  });

  it('should restore an archived task', () => {
    const restoredTask: Task = {
      ...mockTask,
      archivedAt: null,
    };

    let result: Task | undefined;

    service.restoreTask('household-1', 'task-1').subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(`${apiUrl}/household-1/tasks/task-1/restore`);

    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({});

    request.flush(restoredTask);

    expect(result).toEqual(restoredTask);
  });

  it('should assign a task to a household member', () => {
    const requestBody = { membershipId: 'membership-1' };

    const response = {
      id: 'assignment-1',
      householdId: 'household-1',
      taskId: 'task-1',
      membershipId: 'membership-1',
      assignedAt: '2026-12-20T10:00:00+01:00',
    };

    let result: unknown;

    service.assignTask('household-1', 'task-1', requestBody).subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(
      `${apiUrl}/household-1/tasks/task-1/assignments`,
    );

    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(requestBody);

    request.flush(response);

    expect(result).toEqual(response);
  });

  it('should get task assignments', () => {
    const response = [
      {
        id: 'assignment-1',
        householdId: 'household-1',
        taskId: 'task-1',
        membershipId: 'membership-1',
        assignedAt: '2026-12-20T10:00:00+01:00',
      },
    ];

    let result: unknown;

    service.getTaskAssignments('household-1', 'task-1').subscribe((value) => {
      result = value;
    });

    const request = httpTestingController.expectOne(
      `${apiUrl}/household-1/tasks/task-1/assignments`,
    );

    expect(request.request.method).toBe('GET');

    request.flush(response);

    expect(result).toEqual(response);
  });

  it('should unassign a task', () => {
    service.unassignTask('household-1', 'task-1', 'assignment-1').subscribe();

    const request = httpTestingController.expectOne(
      `${apiUrl}/household-1/tasks/task-1/assignments/assignment-1`,
    );

    expect(request.request.method).toBe('DELETE');

    request.flush(null);
  });
});
