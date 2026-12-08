import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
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

  it('should login after obtaining CSRF token', async () => {
    const credentials = {
      email: 'testes@secretly.com',
      password: 'admin123',
    };

    const result = firstValueFrom(service.login(credentials));

    const csrfRequest = httpTesting.expectOne('/api/auth/csrf');

    expect(csrfRequest.request.method).toBe('GET');

    csrfRequest.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    const loginRequest = httpTesting.expectOne('/api/auth/login');

    expect(loginRequest.request.method).toBe('POST');
    expect(loginRequest.request.body).toEqual(credentials);

    loginRequest.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    await result;
  });

  it('should return current user', async () => {
    const user = {
      id: '123',
      name: 'Testes',
      email: 'testes@secretly.com',
    };

    const result = firstValueFrom(service.getCurrentUser());

    const request = httpTesting.expectOne('/api/auth/me');

    expect(request.request.method).toBe('GET');

    request.flush(user);

    expect(await result).toEqual(user);
  });

  it('should logout after obtaining CSRF token', async () => {
    const result = firstValueFrom(service.logout());

    const csrfRequest = httpTesting.expectOne('/api/auth/csrf');

    expect(csrfRequest.request.method).toBe('GET');

    csrfRequest.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    const logoutRequest = httpTesting.expectOne('/api/auth/logout');

    expect(logoutRequest.request.method).toBe('POST');
    expect(logoutRequest.request.body).toBeNull();

    logoutRequest.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    await result;
  });
});
