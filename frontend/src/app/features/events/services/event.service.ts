import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, switchMap } from 'rxjs';

import {
  CreateEventRequest,
  CreateEventResponse,
} from '../models/event.model';

@Injectable({
  providedIn: 'root',
})
export class EventService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/events';

  create(
    request: CreateEventRequest,
    cover: File | null = null,
  ): Observable<CreateEventResponse> {
    let body: CreateEventRequest | FormData = request;

    if (cover) {
      const formData = new FormData();

      formData.append(
        'event',
        new Blob(
          [JSON.stringify(request)],
          { type: 'application/json' },
        ),
      );

      formData.append('cover', cover);

      body = formData;
    }

    return this.http.get<void>('/api/auth/csrf').pipe(
      switchMap(() =>
        this.http.post<CreateEventResponse>(
          this.baseUrl,
          body,
        ),
      ),
    );
  }

  getCoverUrl(eventId: string): string {
    return `${this.baseUrl}/${eventId}/cover`;
  }
}