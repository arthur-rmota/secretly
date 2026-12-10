import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, switchMap } from 'rxjs';
import { CreateEventRequest, CreateEventResponse, EventSummary } from '../models/event.model';
import { CoverAction } from '../models/event.model';
import { EventInviteResponse } from '../models/event.model';
import { PublicInviteResponse } from '../models/event.model';

@Injectable({
  providedIn: 'root',
})
export class EventService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/events';
  listMyEvents(): Observable<EventSummary[]> {
    return this.http.get<EventSummary[]>(this.baseUrl);
  }
  create(request: CreateEventRequest, cover: File | null = null): Observable<CreateEventResponse> {
    let body: CreateEventRequest | FormData = request;

    if (cover) {
      const formData = new FormData();

      formData.append('event', new Blob([JSON.stringify(request)], { type: 'application/json' }));

      formData.append('cover', cover);

      body = formData;
    }

    return this.http
      .get<void>('/api/auth/csrf')
      .pipe(switchMap(() => this.http.post<CreateEventResponse>(this.baseUrl, body)));
  }

  getCoverUrl(eventId: string): string {
    return `${this.baseUrl}/${eventId}/cover`;
  }
  getDetails(eventId: string): Observable<EventSummary> {
    return this.http.get<EventSummary>(`${this.baseUrl}/${encodeURIComponent(eventId)}`);
  }
  update(
    eventId: string,
    request: CreateEventRequest,
    coverAction: CoverAction = 'KEEP',
    cover: File | null = null,
  ): Observable<EventSummary> {
    let body: CreateEventRequest | FormData = request;

    if (coverAction !== 'KEEP' || cover) {
      const formData = new FormData();

      formData.append(
        'event',
        new Blob([JSON.stringify(request)], {
          type: 'application/json',
        }),
      );

      formData.append('coverAction', coverAction);

      if (cover) {
        formData.append('cover', cover);
      }

      body = formData;
    }

    return this.http
      .get<void>('/api/auth/csrf')
      .pipe(
        switchMap(() =>
          this.http.put<EventSummary>(`${this.baseUrl}/${encodeURIComponent(eventId)}`, body),
        ),
      );
  }

  closeRegistrations(eventId: string): Observable<EventSummary> {
    return this.http
      .get<void>('/api/auth/csrf')
      .pipe(
        switchMap(() =>
          this.http.post<EventSummary>(
            `${this.baseUrl}/${encodeURIComponent(eventId)}/close-registrations`,
            null,
          ),
        ),
      );
  }

  draw(eventId: string): Observable<void> {
    return this.http
      .get<void>('/api/auth/csrf')
      .pipe(
        switchMap(() =>
          this.http.post<void>(`${this.baseUrl}/${encodeURIComponent(eventId)}/draw`, null),
        ),
      );
  }
  
  close(eventId: string): Observable<EventSummary> {
    return this.http
      .get<void>('/api/auth/csrf')
      .pipe(
        switchMap(() =>
          this.http.post<EventSummary>(
            `${this.baseUrl}/${encodeURIComponent(eventId)}/close`,
            null,
          ),
        ),
      );
  }
  getInvite(eventId: string): Observable<EventInviteResponse> {
    return this.http.get<EventInviteResponse>(
      `${this.baseUrl}/${encodeURIComponent(eventId)}/invite`,
    );
  }
  getPublicInvite(inviteCode: string): Observable<PublicInviteResponse> {
    return this.http.get<PublicInviteResponse>(`/api/invites/${encodeURIComponent(inviteCode)}`);
  }
}
