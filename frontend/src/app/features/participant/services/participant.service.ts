import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { GuestSessionResponse } from '../models/participant.model';
import { Observable, switchMap } from 'rxjs';
import { ParticipantSummary } from '../models/participant.model';
import { JoinEventRequest, JoinEventResponse } from '../models/participant.model';
import { UpdateParticipantNameRequest } from '../models/participant.model';

@Injectable({
  providedIn: 'root',
})
export class ParticipantService {
  private readonly http = inject(HttpClient);

  join(inviteCode: string, request: JoinEventRequest): Observable<JoinEventResponse> {
    return this.http
      .get<void>('/api/auth/csrf')
      .pipe(
        switchMap(() =>
          this.http.post<JoinEventResponse>(
            `/api/invites/${encodeURIComponent(inviteCode)}/join`,
            request,
          ),
        ),
      );
  }
  getGuestSession(inviteCode: string): Observable<GuestSessionResponse> {
    return this.http.get<GuestSessionResponse>(`/api/guest/${encodeURIComponent(inviteCode)}/me`);
  }
  recoverAccess(accessToken: string): Observable<GuestSessionResponse> {
    return this.http
      .get<void>('/api/auth/csrf')
      .pipe(
        switchMap(() =>
          this.http.post<GuestSessionResponse>('/api/guest/recover', { accessToken }),
        ),
      );
  }
  listByEvent(eventId: string): Observable<ParticipantSummary[]> {
    return this.http.get<ParticipantSummary[]>(
      `/api/events/${encodeURIComponent(eventId)}/participants`,
    );
  }
  updateName(
    eventId: string,
    participantId: string,
    request: UpdateParticipantNameRequest,
  ): Observable<ParticipantSummary> {
    return this.http
      .get<void>('/api/auth/csrf')
      .pipe(
        switchMap(() =>
          this.http.patch<ParticipantSummary>(
            `/api/events/${encodeURIComponent(eventId)}/participants/${encodeURIComponent(participantId)}/name`,
            request,
          ),
        ),
      );
  }
  remove(eventId: string, participantId: string): Observable<void> {
    return this.http
      .get<void>('/api/auth/csrf')
      .pipe(
        switchMap(() =>
          this.http.delete<void>(
            `/api/events/${encodeURIComponent(eventId)}/participants/${encodeURIComponent(participantId)}`,
          ),
        ),
      );
  }
}
