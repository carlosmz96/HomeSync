import { TaskPriority } from './task.model';

export interface UpdateTaskRequest {
  title: string;
  description?: string | null;
  priority?: TaskPriority;
  dueAt?: string | null;
}
