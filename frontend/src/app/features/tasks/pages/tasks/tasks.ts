import { DatePipe } from '@angular/common';
import { Component, effect, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';

import { HouseholdService } from '../../../households/data-access/services/household.service';
import { CreateTaskRequest } from '../../data-access/models/create-task-request.model';
import { Task, TaskPriority } from '../../data-access/models/task.model';
import { TaskService } from '../../data-access/services/task.service';

import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { TextareaModule } from 'primeng/textarea';
import { SelectModule } from 'primeng/select';
import { DatePickerModule } from 'primeng/datepicker';

@Component({
  selector: 'app-tasks',
  standalone: true,
  imports: [
    DatePipe,
    ReactiveFormsModule,
    ButtonModule,
    InputTextModule,
    TextareaModule,
    SelectModule,
    DatePickerModule,
  ],
  templateUrl: './tasks.html',
  styleUrl: './tasks.scss',
})
export class TasksComponent {
  private readonly taskService = inject(TaskService);
  private readonly householdService = inject(HouseholdService);
  private readonly formBuilder = inject(FormBuilder);

  readonly priorityOptions = [
    { label: 'Baja', value: 'LOW' },
    { label: 'Media', value: 'MEDIUM' },
    { label: 'Alta', value: 'HIGH' },
  ] satisfies { label: string; value: TaskPriority }[];

  readonly selectedHousehold = this.householdService.selectedHousehold;

  readonly tasks = signal<Task[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  readonly showCreateForm = signal(false);
  readonly saving = signal(false);
  readonly createError = signal<string | null>(null);

  private readonly reloadTrigger = signal(0);

  readonly taskForm = this.formBuilder.nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(200), Validators.pattern(/\S/)]],
    description: ['', [Validators.maxLength(5000)]],
    priority: this.formBuilder.nonNullable.control<TaskPriority>('MEDIUM'),
    dueDate: this.formBuilder.control<Date | null>(null),
  });

  constructor() {
    effect((onCleanup) => {
      const householdId = this.selectedHousehold()?.id;
      this.reloadTrigger();

      if (!householdId) {
        this.tasks.set([]);
        this.loading.set(false);
        return;
      }

      this.loading.set(true);
      this.error.set(null);

      const subscription = this.taskService
        .getTasks(householdId)
        .pipe(finalize(() => this.loading.set(false)))
        .subscribe({
          next: (tasks) => this.tasks.set(tasks),
          error: () => this.error.set('No se han podido cargar las tareas.'),
        });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  openCreateForm(): void {
    this.createError.set(null);
    this.showCreateForm.set(true);
  }

  cancelCreate(): void {
    if (this.saving()) {
      return;
    }

    this.showCreateForm.set(false);
    this.createError.set(null);
    this.taskForm.reset({
      title: '',
      description: '',
      priority: 'MEDIUM',
      dueDate: null,
    });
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
      dueAt: formValue.dueDate
        ? new Date(
            formValue.dueDate.getFullYear(),
            formValue.dueDate.getMonth(),
            formValue.dueDate.getDate(),
            23,
            59,
            59,
          ).toISOString()
        : null,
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

  retryLoadTasks(): void {
    this.reloadTrigger.update((value) => value + 1);
  }
}
