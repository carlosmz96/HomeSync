import { DatePipe } from '@angular/common';
import { Component, effect, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { ButtonModule } from 'primeng/button';

import { HouseholdService } from '../../../households/data-access/services/household.service';
import { Task } from '../../data-access/models/task.model';
import { TaskService } from '../../data-access/services/task.service';

@Component({
  selector: 'app-archived-tasks',
  standalone: true,
  imports: [DatePipe, ButtonModule, RouterLink],
  templateUrl: './archived-tasks.html',
  styleUrl: './archived-tasks.scss',
})
export class ArchivedTasksComponent {
  private readonly taskService = inject(TaskService);
  private readonly householdService = inject(HouseholdService);

  readonly selectedHousehold = this.householdService.selectedHousehold;

  // ---------------------------------------------------------------------------
  // Estado de la pantalla
  // ---------------------------------------------------------------------------

  readonly tasks = signal<Task[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  private readonly reloadTrigger = signal(0);

  // ---------------------------------------------------------------------------
  // Restauración de tareas
  // ---------------------------------------------------------------------------

  readonly restoringTaskIds = signal<Set<string>>(new Set());
  readonly restoreErrors = signal<Record<string, string>>({});

  constructor() {
    this.loadArchivedTasks();
  }

  // ---------------------------------------------------------------------------
  // Carga de tareas archivadas
  // ---------------------------------------------------------------------------

  private loadArchivedTasks(): void {
    effect((onCleanup) => {
      const householdId = this.selectedHousehold()?.id;
      this.reloadTrigger();

      if (!householdId) {
        this.tasks.set([]);
        this.loading.set(false);
        this.error.set(null);
        return;
      }

      this.loading.set(true);
      this.error.set(null);

      const subscription = this.taskService
        .getArchivedTasks(householdId)
        .pipe(finalize(() => this.loading.set(false)))
        .subscribe({
          next: (tasks) => this.tasks.set(tasks),
          error: () => this.error.set('No se han podido cargar las tareas archivadas.'),
        });

      onCleanup(() => subscription.unsubscribe());
    });
  }

  retryLoadTasks(): void {
    this.reloadTrigger.update((value) => value + 1);
  }

  // ---------------------------------------------------------------------------
  // Restauración de tareas
  // ---------------------------------------------------------------------------

  isRestoringTask(taskId: string): boolean {
    return this.restoringTaskIds().has(taskId);
  }

  restoreTask(task: Task): void {
    if (this.isRestoringTask(task.id)) {
      return;
    }

    const householdId = this.selectedHousehold()?.id;

    if (!householdId) {
      return;
    }

    this.restoringTaskIds.update((ids) => new Set(ids).add(task.id));

    this.restoreErrors.update((errors) => {
      const updated = { ...errors };
      delete updated[task.id];
      return updated;
    });

    this.taskService
      .restoreTask(householdId, task.id)
      .pipe(
        finalize(() => {
          this.restoringTaskIds.update((ids) => {
            const updated = new Set(ids);
            updated.delete(task.id);
            return updated;
          });
        }),
      )
      .subscribe({
        next: () => {
          this.tasks.update((tasks) => tasks.filter((current) => current.id !== task.id));
        },
        error: () => {
          this.restoreErrors.update((errors) => ({
            ...errors,
            [task.id]: 'No se ha podido restaurar la tarea. Inténtalo de nuevo.',
          }));
        },
      });
  }
}
