import { TaskPriority } from './task.model';

export interface CreateTaskRequest {
  title: string;
  description?: string | null;
  priority?: TaskPriority;
  dueAt?: string | null;
}
