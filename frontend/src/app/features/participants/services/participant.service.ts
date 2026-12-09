import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';

import { Observable, switchMap } from 'rxjs';

import { JoinEventRequest, JoinEventResponse } from '../models/participant.model';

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
}
