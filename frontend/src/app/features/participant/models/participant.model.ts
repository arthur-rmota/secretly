import { EventStatus } from '../../events/models/event.model';

export interface JoinEventRequest {
  name: string;
}

export interface JoinEventResponse {
  participantId: string;
  name: string;
  eventName: string;
  accessToken: string;
}
export interface GuestSessionResponse {
  participantId: string;
  name: string;
  inviteCode: string;
  eventName: string;
  eventStatus: EventStatus;
}
export interface ParticipantSummary {
  id: string;
  name: string;
  host: boolean;
}
export interface UpdateParticipantNameRequest {
  name: string;
}
