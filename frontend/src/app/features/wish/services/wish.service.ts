import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, switchMap } from 'rxjs';

import { CreateWishRequest, WishResponse } from '../models/wish.model';

@Injectable({
  providedIn: 'root',
})
export class WishService {
  private readonly http = inject(HttpClient);

  createForHost(
    eventId: string,
    request: CreateWishRequest,
    image: File | null,
  ): Observable<WishResponse> {
    return this.create(`/api/events/${encodeURIComponent(eventId)}/wishes`, request, image);
  }

  createForGuest(
    inviteCode: string,
    request: CreateWishRequest,
    image: File | null,
  ): Observable<WishResponse> {
    return this.create(`/api/guest/${encodeURIComponent(inviteCode)}/wishes`, request, image);
  }

  listForHost(eventId: string): Observable<WishResponse[]> {
    return this.http.get<WishResponse[]>(`/api/events/${encodeURIComponent(eventId)}/wishes`);
  }

  listForGuest(inviteCode: string): Observable<WishResponse[]> {
    return this.http.get<WishResponse[]>(`/api/guest/${encodeURIComponent(inviteCode)}/wishes`);
  }

  getHostImageUrl(eventId: string, wishId: string): string {
    return `/api/events/${encodeURIComponent(eventId)}/wishes/${encodeURIComponent(wishId)}/image`;
  }

  getGuestImageUrl(inviteCode: string, wishId: string): string {
    return `/api/guest/${encodeURIComponent(inviteCode)}/wishes/${encodeURIComponent(wishId)}/image`;
  }

  private create(
    url: string,
    request: CreateWishRequest,
    image: File | null,
  ): Observable<WishResponse> {
    const formData = new FormData();

    formData.append('wish', new Blob([JSON.stringify(request)], { type: 'application/json' }));

    if (image) {
      formData.append('image', image);
    }

    return this.http
      .get<void>('/api/auth/csrf')
      .pipe(switchMap(() => this.http.post<WishResponse>(url, formData)));
  }
}
