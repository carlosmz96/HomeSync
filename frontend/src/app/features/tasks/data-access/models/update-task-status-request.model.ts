import { TaskStatus } from './task.model';

export interface UpdateTaskStatusRequest {
  status: TaskStatus;
}
