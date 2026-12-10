import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, switchMap } from 'rxjs';
import { CreateWishRequest, WishResponse, ImageAction } from '../models/wish.model';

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

  updateForHost(
    eventId: string,
    wishId: string,
    request: CreateWishRequest,
    imageAction: ImageAction,
    image: File | null,
  ): Observable<WishResponse> {
    return this.update(
      `/api/events/${encodeURIComponent(eventId)}/wishes/${encodeURIComponent(wishId)}`,
      request,
      imageAction,
      image,
    );
  }

  updateForGuest(
    inviteCode: string,
    wishId: string,
    request: CreateWishRequest,
    imageAction: ImageAction,
    image: File | null,
  ): Observable<WishResponse> {
    return this.update(
      `/api/guest/${encodeURIComponent(inviteCode)}/wishes/${encodeURIComponent(wishId)}`,
      request,
      imageAction,
      image,
    );
  }

  deleteForHost(eventId: string, wishId: string): Observable<void> {
    return this.delete(
      `/api/events/${encodeURIComponent(eventId)}/wishes/${encodeURIComponent(wishId)}`,
    );
  }

  deleteForGuest(inviteCode: string, wishId: string): Observable<void> {
    return this.delete(
      `/api/guest/${encodeURIComponent(inviteCode)}/wishes/${encodeURIComponent(wishId)}`,
    );
  }

  private delete(url: string): Observable<void> {
    return this.http.get<void>('/api/auth/csrf').pipe(switchMap(() => this.http.delete<void>(url)));
  }

  private update(
    url: string,
    request: CreateWishRequest,
    imageAction: ImageAction,
    image: File | null,
  ): Observable<WishResponse> {
    const formData = new FormData();

    formData.append(
      'wish',
      new Blob([JSON.stringify(request)], {
        type: 'application/json',
      }),
    );

    formData.append('imageAction', imageAction);

    if (imageAction === 'REPLACE' && image) {
      formData.append('image', image);
    }

    return this.http
      .get<void>('/api/auth/csrf')
      .pipe(switchMap(() => this.http.put<WishResponse>(url, formData)));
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
