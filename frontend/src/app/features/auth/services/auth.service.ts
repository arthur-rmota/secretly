import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, switchMap } from 'rxjs';

import {
  RegisterRequest,
  RegisterResponse,
  LoginRequest,
  CurrentUserResponse,
} from '../models/auth.model';

@Injectable({
  providedIn: 'root',
})
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/auth';

  register(request: RegisterRequest): Observable<RegisterResponse> {
    return this.getCsrfToken().pipe(
      switchMap(() => this.http.post<RegisterResponse>(`${this.baseUrl}/register`, request)),
    );
  }

  login(request: LoginRequest): Observable<void> {
    return this.getCsrfToken().pipe(
      switchMap(() => this.http.post<void>(`${this.baseUrl}/login`, request)),
    );
  }

  getCurrentUser(): Observable<CurrentUserResponse> {
    return this.http.get<CurrentUserResponse>(`${this.baseUrl}/me`);
  }

  private getCsrfToken(): Observable<void> {
    return this.http.get<void>(`${this.baseUrl}/csrf`);
  }

  logout(): Observable<void> {
    return this.getCsrfToken().pipe(
      switchMap(() => this.http.post<void>(`${this.baseUrl}/logout`, null)),
    );
  }
}
