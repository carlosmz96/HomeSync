export interface TaskAssignment {
  id: string;
  householdId: string;
  taskId: string;
  membershipId: string;
  assignedAt: string;
}

export interface AssignTaskRequest {
  membershipId: string;
}
