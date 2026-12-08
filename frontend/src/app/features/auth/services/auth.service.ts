import { Injectable, inject, signal, computed } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { ForgotPasswordRequest } from '../models/auth.model';
import { Observable, switchMap, tap } from 'rxjs';
import { ResetPasswordRequest } from '../models/auth.model';

import {
  RegisterRequest,
  RegisterResponse,
  LoginRequest,
  CurrentUserResponse,
  AuthState,
} from '../models/auth.model';

@Injectable({
  providedIn: 'root',
})
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/auth';

  private readonly state = signal<AuthState>({
    status: 'unknown',
    user: null,
  });

  readonly status = computed(() => this.state().status);

  readonly currentUser = computed(() => this.state().user);

  readonly isAuthenticated = computed(() => this.status() === 'authenticated');

  register(request: RegisterRequest): Observable<RegisterResponse> {
    return this.getCsrfToken().pipe(
      switchMap(() => this.http.post<RegisterResponse>(`${this.baseUrl}/register`, request)),
    );
  }

  login(request: LoginRequest): Observable<void> {
    return this.getCsrfToken().pipe(
      switchMap(() => this.http.post<void>(`${this.baseUrl}/login`, request)),
      tap(() => this.resetState()),
    );
  }

  getCurrentUser(): Observable<CurrentUserResponse> {
    return this.http.get<CurrentUserResponse>(`${this.baseUrl}/me`).pipe(
      tap({
        next: (user) => {
          this.state.set({
            status: 'authenticated',
            user,
          });
        },
        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            this.clearSession();
          } else {
            this.resetState();
          }
        },
      }),
    );
  }

  logout(): Observable<void> {
    return this.getCsrfToken().pipe(
      switchMap(() => this.http.post<void>(`${this.baseUrl}/logout`, null)),
      tap({
        next: () => this.clearSession(),
        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            this.clearSession();
          }
        },
      }),
    );
  }

  private clearSession(): void {
    this.state.set({
      status: 'anonymous',
      user: null,
    });
  }

  private resetState(): void {
    this.state.set({
      status: 'unknown',
      user: null,
    });
  }

  private getCsrfToken(): Observable<void> {
    return this.http.get<void>(`${this.baseUrl}/csrf`);
  }

  forgotPassword(request: ForgotPasswordRequest): Observable<void> {
    return this.getCsrfToken().pipe(
      switchMap(() => this.http.post<void>(`${this.baseUrl}/forgot-password`, request)),
    );
  }

  resetPassword(request: ResetPasswordRequest): Observable<void> {
    return this.getCsrfToken().pipe(
      switchMap(() => this.http.post<void>(`${this.baseUrl}/reset-password`, request)),
      tap(() => this.resetState()),
    );
  }
}
