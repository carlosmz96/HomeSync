import { DatePipe } from '@angular/common';
import { Component, effect, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { catchError, finalize, forkJoin, map, Observable, of, switchMap } from 'rxjs';

import { ButtonModule } from 'primeng/button';
import { DatePickerModule } from 'primeng/datepicker';
import { InputTextModule } from 'primeng/inputtext';
import { SelectModule } from 'primeng/select';
import { TextareaModule } from 'primeng/textarea';
import { TooltipModule } from 'primeng/tooltip';

import { HouseholdService } from '../../../households/data-access/services/household.service';
import { CreateTaskRequest } from '../../data-access/models/create-task-request.model';
import { UpdateTaskRequest } from '../../data-access/models/update-task-request.model';
import { Task, TaskPriority, TaskStatus } from '../../data-access/models/task.model';
import { TaskService } from '../../data-access/services/task.service';
import { HouseholdMember } from '../../../households/data-access/models/household-member.model';
import { TaskAssignment } from '../../data-access/models/task-assignment.model';

@Component({
  selector: 'app-tasks',
  standalone: true,
  imports: [
    DatePipe,
    FormsModule,
    ReactiveFormsModule,
    ButtonModule,
    InputTextModule,
    TextareaModule,
    SelectModule,
    DatePickerModule,
    TooltipModule,
    RouterLink,
  ],
  templateUrl: './tasks.html',
  styleUrl: './tasks.scss',
})
export class TasksComponent {
  private readonly taskService = inject(TaskService);
  private readonly householdService = inject(HouseholdService);
  private readonly formBuilder = inject(FormBuilder);

  // ---------------------------------------------------------------------------
  // Configuración
  // ---------------------------------------------------------------------------

  readonly priorityOptions = [
    { label: 'Baja', value: 'LOW' },
    { label: 'Media', value: 'MEDIUM' },
    { label: 'Alta', value: 'HIGH' },
  ] satisfies { label: string; value: TaskPriority }[];

  readonly statusOptions = [
    { label: 'Pendiente', value: 'PENDING' },
    { label: 'En progreso', value: 'IN_PROGRESS' },
    { label: 'Completada', value: 'COMPLETED' },
  ] satisfies { label: string; value: TaskStatus }[];

  readonly selectedHousehold = this.householdService.selectedHousehold;

  // ---------------------------------------------------------------------------
  // Estado de la pantalla
  // ---------------------------------------------------------------------------

  readonly tasks = signal<Task[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  private readonly reloadTrigger = signal(0);

  // ---------------------------------------------------------------------------
  // Formulario: creación y edición
  // ---------------------------------------------------------------------------

  readonly showCreateForm = signal(false);
  readonly editingTaskId = signal<string | null>(null);

  readonly saving = signal(false);
  readonly updatingTask = signal(false);

  readonly createError = signal<string | null>(null);
  readonly updateError = signal<string | null>(null);

  readonly taskForm = this.formBuilder.nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(200), Validators.pattern(/\S/)]],
    description: ['', [Validators.maxLength(5000)]],
    priority: this.formBuilder.nonNullable.control<TaskPriority>('MEDIUM'),
    dueDate: this.formBuilder.control<Date | null>(null),
  });

  // ---------------------------------------------------------------------------
  // Cambio de estado
  // ---------------------------------------------------------------------------

  readonly updatingTaskIds = signal<Set<string>>(new Set());
  readonly taskStatusErrors = signal<Record<string, string>>({});

  // ---------------------------------------------------------------------------
  // Archivado
  // ---------------------------------------------------------------------------

  readonly confirmingArchiveTaskId = signal<string | null>(null);
  readonly archivingTaskIds = signal<Set<string>>(new Set());
  readonly taskArchiveErrors = signal<Record<string, string>>({});

  // ---------------------------------------------------------------------------
  // Asignaciones
  // ---------------------------------------------------------------------------

  readonly householdMembers = signal<HouseholdMember[]>([]);
  readonly taskAssignments = signal<Record<string, TaskAssignment[]>>({});
  readonly assignmentsError = signal<string | null>(null);
  readonly managingAssignmentsTaskId = signal<string | null>(null);
  readonly assignmentOperationIds = signal<Set<string>>(new Set());
  readonly taskAssignmentErrors = signal<Record<string, string>>({});

  // ---------------------------------------------------------------------------
  // Ajuste de scroll para PrimeNG Select en dispositivos móviles
  // ---------------------------------------------------------------------------

  private scrollPositionBeforeSelectOpen: number | null = null;

  constructor() {
    this.loadTasks();
  }

  // ---------------------------------------------------------------------------
  // Carga de tareas
  // ---------------------------------------------------------------------------

  private loadTasks(): void {
    effect((onCleanup) => {
      const householdId = this.selectedHousehold()?.id;
      this.reloadTrigger();

      if (!householdId) {
        this.tasks.set([]);
        this.householdMembers.set([]);
        this.taskAssignments.set({});
        this.assignmentsError.set(null);
        this.loading.set(false);
        this.error.set(null);
        return;
      }

      this.loading.set(true);
      this.error.set(null);
      this.assignmentsError.set(null);

      const subscription = forkJoin({
        tasks: this.taskService.getTasks(householdId),

        members: this.householdService.getHouseholdMembers(householdId).pipe(
          map((members) => ({ members, failed: false })),
          catchError(() =>
            of({
              members: [] as HouseholdMember[],
              failed: true,
            }),
          ),
        ),
      })
        .pipe(
          switchMap(({ tasks, members }) => {
            const assignmentRequests = tasks.map((task) =>
              this.taskService.getTaskAssignments(householdId, task.id).pipe(
                map((assignments) => ({
                  taskId: task.id,
                  assignments,
                  failed: false,
                })),
                catchError(() =>
                  of({
                    taskId: task.id,
                    assignments: [] as TaskAssignment[],
                    failed: true,
                  }),
                ),
              ),
            );

            return (assignmentRequests.length > 0 ? forkJoin(assignmentRequests) : of([])).pipe(
              map((results) => ({
                tasks,
                members: members.members,
                membersFailed: members.failed,
                assignments: results.reduce<Record<string, TaskAssignment[]>>(
                  (accumulator, result) => {
                    accumulator[result.taskId] = result.assignments;
                    return accumulator;
                  },
                  {},
                ),
                assignmentsFailed: results.some((result) => result.failed),
              })),
            );
          }),
          finalize(() => this.loading.set(false)),
        )
        .subscribe({
          next: (result) => {
            this.tasks.set(result.tasks);
            this.householdMembers.set(result.members);
            this.taskAssignments.set(result.assignments);

            if (result.membersFailed || result.assignmentsFailed) {
              this.assignmentsError.set(
                'No se ha podido cargar toda la información de los responsables.',
              );
            }
          },
          error: () => {
            this.error.set('No se han podido cargar las tareas.');
          },
        });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  retryLoadTasks(): void {
    this.reloadTrigger.update((value) => value + 1);
  }

  // ---------------------------------------------------------------------------
  // Creación de tareas
  // ---------------------------------------------------------------------------

  openCreateForm(): void {
    if (this.saving() || this.updatingTask()) {
      return;
    }

    this.editingTaskId.set(null);
    this.createError.set(null);
    this.updateError.set(null);
    this.resetTaskForm();

    this.showCreateForm.set(true);
  }

  cancelCreate(): void {
    if (this.saving()) {
      return;
    }

    this.showCreateForm.set(false);
    this.createError.set(null);
    this.resetTaskForm();
  }

  createTask(): void {
    if (this.taskForm.invalid || this.saving()) {
      this.taskForm.markAllAsTouched();
      return;
    }

    const householdId = this.selectedHousehold()?.id;

    if (!householdId) {
      this.createError.set('No hay ningún hogar seleccionado.');
      return;
    }

    const formValue = this.taskForm.getRawValue();

    const request: CreateTaskRequest = {
      title: formValue.title.trim(),
      description: formValue.description.trim() || null,
      priority: formValue.priority,
      dueAt: this.toIsoDateTime(formValue.dueDate),
    };

    this.saving.set(true);
    this.createError.set(null);

    this.taskService
      .createTask(householdId, request)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (task) => {
          this.tasks.update((tasks) => [task, ...tasks]);
          this.cancelCreate();
        },
        error: () => {
          this.createError.set('No se ha podido crear la tarea. Inténtalo de nuevo.');
        },
      });
  }

  // ---------------------------------------------------------------------------
  // Edición de tareas
  // ---------------------------------------------------------------------------

  openEditForm(task: Task): void {
    if (this.saving() || this.updatingTask()) {
      return;
    }

    this.createError.set(null);
    this.updateError.set(null);

    this.editingTaskId.set(task.id);
    this.showCreateForm.set(true);

    this.taskForm.reset({
      title: task.title,
      description: task.description ?? '',
      priority: task.priority,
      dueDate: task.dueAt ? new Date(task.dueAt) : null,
    });
  }

  updateTask(): void {
    if (this.taskForm.invalid || this.updatingTask()) {
      this.taskForm.markAllAsTouched();
      return;
    }

    const householdId = this.selectedHousehold()?.id;
    const taskId = this.editingTaskId();

    if (!householdId || !taskId) {
      this.updateError.set('No se ha podido identificar la tarea que quieres editar.');
      return;
    }

    const formValue = this.taskForm.getRawValue();

    const request: UpdateTaskRequest = {
      title: formValue.title.trim(),
      description: formValue.description.trim() || null,
      priority: formValue.priority,
      dueAt: this.toIsoDateTime(formValue.dueDate),
    };

    this.updatingTask.set(true);
    this.updateError.set(null);

    this.taskService
      .updateTask(householdId, taskId, request)
      .pipe(finalize(() => this.updatingTask.set(false)))
      .subscribe({
        next: (updatedTask) => {
          this.tasks.update((tasks) =>
            tasks.map((task) => (task.id === updatedTask.id ? updatedTask : task)),
          );

          this.closeEditForm();
        },
        error: () => {
          this.updateError.set('No se ha podido actualizar la tarea. Inténtalo de nuevo.');
        },
      });
  }

  cancelEdit(): void {
    if (this.updatingTask()) {
      return;
    }

    this.closeEditForm();
  }

  private closeEditForm(): void {
    this.editingTaskId.set(null);
    this.updateError.set(null);
    this.showCreateForm.set(false);
    this.resetTaskForm();
  }

  // ---------------------------------------------------------------------------
  // Cambio de estado de tareas
  // ---------------------------------------------------------------------------

  isUpdatingTask(taskId: string): boolean {
    return this.updatingTaskIds().has(taskId);
  }

  updateTaskStatus(task: Task, status: TaskStatus): void {
    if (task.status === status || this.isUpdatingTask(task.id)) {
      return;
    }

    const householdId = this.selectedHousehold()?.id;

    if (!householdId) {
      return;
    }

    this.updatingTaskIds.update((ids) => new Set(ids).add(task.id));

    this.taskStatusErrors.update((errors) => {
      const updated = { ...errors };
      delete updated[task.id];
      return updated;
    });

    this.taskService
      .updateTaskStatus(householdId, task.id, { status })
      .pipe(
        finalize(() => {
          this.updatingTaskIds.update((ids) => {
            const updated = new Set(ids);
            updated.delete(task.id);
            return updated;
          });
        }),
      )
      .subscribe({
        next: (updatedTask) => {
          this.tasks.update((tasks) =>
            tasks.map((current) => (current.id === updatedTask.id ? updatedTask : current)),
          );
        },
        error: () => {
          this.taskStatusErrors.update((errors) => ({
            ...errors,
            [task.id]: 'No se ha podido actualizar el estado. Inténtalo de nuevo.',
          }));
        },
      });
  }

  // ---------------------------------------------------------------------------
  // Archivado de tareas
  // ---------------------------------------------------------------------------

  requestArchive(taskId: string): void {
    if (this.isArchivingTask(taskId)) {
      return;
    }

    this.taskArchiveErrors.update((errors) => {
      const updated = { ...errors };
      delete updated[taskId];
      return updated;
    });

    this.confirmingArchiveTaskId.set(taskId);
  }

  cancelArchive(): void {
    this.confirmingArchiveTaskId.set(null);
  }

  isArchivingTask(taskId: string): boolean {
    return this.archivingTaskIds().has(taskId);
  }

  archiveTask(task: Task): void {
    if (this.isArchivingTask(task.id)) {
      return;
    }

    const householdId = this.selectedHousehold()?.id;

    if (!householdId) {
      return;
    }

    this.archivingTaskIds.update((ids) => new Set(ids).add(task.id));

    this.taskArchiveErrors.update((errors) => {
      const updated = { ...errors };
      delete updated[task.id];
      return updated;
    });

    this.taskService
      .archiveTask(householdId, task.id)
      .pipe(
        finalize(() => {
          this.archivingTaskIds.update((ids) => {
            const updated = new Set(ids);
            updated.delete(task.id);
            return updated;
          });
        }),
      )
      .subscribe({
        next: () => {
          this.tasks.update((tasks) => tasks.filter((current) => current.id !== task.id));
          this.confirmingArchiveTaskId.set(null);
        },
        error: () => {
          this.taskArchiveErrors.update((errors) => ({
            ...errors,
            [task.id]: 'No se ha podido archivar la tarea. Inténtalo de nuevo.',
          }));
        },
      });
  }

  // ---------------------------------------------------------------------------
  // Asignaciones
  // ---------------------------------------------------------------------------

  getAssignedMembers(taskId: string): HouseholdMember[] {
    const assignments = this.taskAssignments()[taskId] ?? [];
    const members = this.householdMembers();

    return assignments
      .map((assignment) =>
        members.find((member) => member.membershipId === assignment.membershipId),
      )
      .filter((member): member is HouseholdMember => member !== undefined);
  }

  getMemberInitials(displayName: string): string {
    return displayName
      .trim()
      .split(/\s+/)
      .slice(0, 2)
      .map((part) => part.charAt(0).toUpperCase())
      .join('');
  }

  toggleAssignmentManager(taskId: string): void {
    this.managingAssignmentsTaskId.update((current) => (current === taskId ? null : taskId));

    this.taskAssignmentErrors.update((errors) => {
      const updated = { ...errors };
      delete updated[taskId];
      return updated;
    });
  }

  isMemberAssigned(taskId: string, membershipId: string): boolean {
    return (this.taskAssignments()[taskId] ?? []).some(
      (assignment) => assignment.membershipId === membershipId,
    );
  }

  isAssignmentOperationInProgress(taskId: string, membershipId: string): boolean {
    return this.assignmentOperationIds().has(`${taskId}:${membershipId}`);
  }

  toggleMemberAssignment(taskId: string, membershipId: string): void {
    const householdId = this.selectedHousehold()?.id;
    const operationId = `${taskId}:${membershipId}`;

    if (!householdId || this.isAssignmentOperationInProgress(taskId, membershipId)) {
      return;
    }

    const assignment = (this.taskAssignments()[taskId] ?? []).find(
      (item) => item.membershipId === membershipId,
    );

    this.assignmentOperationIds.update((ids) => new Set(ids).add(operationId));

    this.taskAssignmentErrors.update((errors) => {
      const updated = { ...errors };
      delete updated[taskId];
      return updated;
    });

    const request$: Observable<TaskAssignment | null> = assignment
      ? this.taskService.unassignTask(householdId, taskId, assignment.id).pipe(map(() => null))
      : this.taskService
          .assignTask(householdId, taskId, { membershipId })
          .pipe(map((createdAssignment) => createdAssignment));

    request$
      .pipe(
        finalize(() => {
          this.assignmentOperationIds.update((ids) => {
            const updated = new Set(ids);
            updated.delete(operationId);
            return updated;
          });
        }),
      )
      .subscribe({
        next: (result) => {
          this.taskAssignments.update((current) => {
            const assignments = current[taskId] ?? [];

            return {
              ...current,
              [taskId]: result
                ? [...assignments, result]
                : assignments.filter((item) => item.id !== assignment?.id),
            };
          });
        },
        error: () => {
          this.taskAssignmentErrors.update((errors) => ({
            ...errors,
            [taskId]: 'No se ha podido actualizar la asignación. Inténtalo de nuevo.',
          }));
        },
      });
  }

  // ---------------------------------------------------------------------------
  // Helpers
  // ---------------------------------------------------------------------------

  /**
   * PrimeNG Select puede desplazar la página al enfocar la opción seleccionada.
   * Guardamos y restauramos la posición para evitar saltos en dispositivos móviles.
   */
  rememberScrollPosition(): void {
    this.scrollPositionBeforeSelectOpen = window.scrollY;
  }

  restoreScrollPosition(): void {
    const top = this.scrollPositionBeforeSelectOpen;
    this.scrollPositionBeforeSelectOpen = null;

    if (top === null) {
      return;
    }

    window.scrollTo({ top, behavior: 'instant' });
    requestAnimationFrame(() => window.scrollTo({ top, behavior: 'instant' }));
  }

  /**
   * Convierte la fecha y hora local seleccionadas en el formulario a ISO 8601.
   */
  private toIsoDateTime(date: Date | null): string | null {
    if (!date) {
      return null;
    }

    return new Date(
      date.getFullYear(),
      date.getMonth(),
      date.getDate(),
      date.getHours(),
      date.getMinutes(),
      0,
    ).toISOString();
  }

  /**
   * Restablece los valores del formulario a sus valores iniciales.
   */
  private resetTaskForm(): void {
    this.taskForm.reset({
      title: '',
      description: '',
      priority: 'MEDIUM',
      dueDate: null,
    });
  }
}
