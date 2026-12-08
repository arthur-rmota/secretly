import { TestBed } from '@angular/core/testing';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { firstValueFrom } from 'rxjs';

import { AuthService } from './auth.service';
import { RegisterRequest, RegisterResponse } from '../models/auth.model';

describe('AuthService', () => {
  let service: AuthService;
  let httpTesting: HttpTestingController;

  const request: RegisterRequest = {
    name: 'Arthur',
    email: 'arthur@example.com',
    password: 'Segredo8',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClientTesting()],
    });

    service = TestBed.inject(AuthService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('should create the service', () => {
    expect(service).toBeTruthy();
  });

  it('should register user after obtaining CSRF token', async () => {
    const response: RegisterResponse = {
      id: '123',
      name: request.name,
      email: request.email,
    };

    const result = firstValueFrom(service.register(request));

    const csrfRequest = httpTesting.expectOne('/api/auth/csrf');

    expect(csrfRequest.request.method).toBe('GET');

    csrfRequest.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    const registerRequest = httpTesting.expectOne('/api/auth/register');

    expect(registerRequest.request.method).toBe('POST');
    expect(registerRequest.request.body).toEqual(request);

    registerRequest.flush(response, {
      status: 201,
      statusText: 'Created',
    });

    expect(await result).toEqual(response);
  });
});