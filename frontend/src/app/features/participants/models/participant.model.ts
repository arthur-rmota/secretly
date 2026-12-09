export interface JoinEventRequest {
  name: string;
}

export interface JoinEventResponse {
  participantId: string;
  name: string;
  eventName: string;
  accessToken: string;
}
