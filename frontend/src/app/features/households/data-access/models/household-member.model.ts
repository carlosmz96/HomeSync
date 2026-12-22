export interface HouseholdMember {
  membershipId: string;
  userId: string;
  displayName: string;
  email: string;
  role: 'ADMIN' | 'MEMBER';
}
