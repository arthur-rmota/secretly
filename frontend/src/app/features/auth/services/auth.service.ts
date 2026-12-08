import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, switchMap } from 'rxjs';

import {
  RegisterRequest,
  RegisterResponse,
} from '../models/auth.model';

@Injectable({
  providedIn: 'root',
})
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/auth';

  register(request: RegisterRequest): Observable<RegisterResponse> {
    return this.http.get<void>(`${this.baseUrl}/csrf`).pipe(
      switchMap(() =>
        this.http.post<RegisterResponse>(
          `${this.baseUrl}/register`,
          request,
        ),
      ),
    );
  }
}