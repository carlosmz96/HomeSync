export interface HouseholdMember {
  userId: string;
  displayName: string;
  email: string;
  role: 'ADMIN' | 'MEMBER';
}
