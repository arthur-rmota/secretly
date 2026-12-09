export type EventStatus = 'OPEN' | 'REGISTRATION_CLOSED' | 'DRAWN' | 'CLOSED';

export type BudgetMode = 'NONE' | 'MINIMUM' | 'MAXIMUM' | 'RANGE';

export interface CreateEventRequest {
  name: string;
  description: string | null;
  exchangeDate: string | null;
  budgetMode: BudgetMode;
  budgetMin: number | null;
  budgetMax: number | null;
}

export interface CreateEventResponse extends CreateEventRequest {
  id: string;
  status: EventStatus;
  hostParticipantId: string;
  createdAt: string;
}

export interface EventSummary extends CreateEventRequest {
  id: string;
  coverUrl: string | null;
  status: EventStatus;
  createdAt: string;
}
export type CoverAction = 'KEEP' | 'REPLACE' | 'REMOVE';

export interface EventInviteResponse {
  inviteCode: string;
  acceptingParticipants: boolean;
}

export interface PublicInviteResponse {
  name: string;
  description: string | null;
  exchangeDate: string | null;
  budgetMode: BudgetMode;
  budgetMin: number | null;
  budgetMax: number | null;
  acceptingParticipants: boolean;
}

export interface PublicInviteResponse {
  name: string;
  description: string | null;
  exchangeDate: string | null;
  coverUrl: string | null;
  budgetMode: BudgetMode;
  budgetMin: number | null;
  budgetMax: number | null;
  acceptingParticipants: boolean;
}
