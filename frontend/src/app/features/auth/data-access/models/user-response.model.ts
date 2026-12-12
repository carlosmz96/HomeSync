export type UserStatus = 'PENDING_VERIFICATION' | 'ACTIVE' | 'DISABLED';

export interface UserResponse {
  id: string;
  email: string;
  displayName: string;
  status: UserStatus;
  createdAt: string;
}
