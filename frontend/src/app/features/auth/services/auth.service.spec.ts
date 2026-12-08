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

    expect(service.status()).toBe('authenticated');
    expect(service.currentUser()).toEqual(user);
    expect(service.isAuthenticated()).toBe(true);
  });

  it('should logout after obtaining CSRF token', async () => {
    const initialResult = firstValueFrom(service.getCurrentUser());

    httpTesting.expectOne('/api/auth/me').flush({
      id: '123',
      name: 'Testes',
      email: 'testes@secretly.com',
    });

    await initialResult;

    expect(service.isAuthenticated()).toBe(true);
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
    expect(service.status()).toBe('anonymous');
    expect(service.currentUser()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
  });

  it('should start with unknown authentication state', () => {
    expect(service.status()).toBe('unknown');
    expect(service.currentUser()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
  });

  it('should clear authentication when session expires', async () => {
    const user = {
      id: '123',
      name: 'Testes',
      email: 'testes@secretly.com',
    };

    const initialResult = firstValueFrom(service.getCurrentUser());

    httpTesting.expectOne('/api/auth/me').flush(user);

    await initialResult;

    expect(service.isAuthenticated()).toBe(true);

    const result = firstValueFrom(service.getCurrentUser());

    httpTesting.expectOne('/api/auth/me').flush(null, {
      status: 401,
      statusText: 'Unauthorized',
    });

    await expect(result).rejects.toMatchObject({
      status: 401,
    });

    expect(service.status()).toBe('anonymous');
    expect(service.currentUser()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
  });

  it('should keep authentication unknown when server fails', async () => {
    const result = firstValueFrom(service.getCurrentUser());

    httpTesting.expectOne('/api/auth/me').flush(null, {
      status: 500,
      statusText: 'Internal Server Error',
    });

    await expect(result).rejects.toMatchObject({
      status: 500,
    });

    expect(service.status()).toBe('unknown');
    expect(service.currentUser()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
  });
  it('should request password recovery after obtaining CSRF token', async () => {
    const request = {
      email: 'testes@secretly.com',
    };

    const result = firstValueFrom(service.forgotPassword(request));

    const csrfRequest = httpTesting.expectOne('/api/auth/csrf');

    expect(csrfRequest.request.method).toBe('GET');

    csrfRequest.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    const forgotRequest = httpTesting.expectOne('/api/auth/forgot-password');

    expect(forgotRequest.request.method).toBe('POST');
    expect(forgotRequest.request.body).toEqual(request);

    forgotRequest.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    await result;
  });

  it('should reset password and clear previous authentication state', async () => {
    const initialResult = firstValueFrom(service.getCurrentUser());

    httpTesting.expectOne('/api/auth/me').flush({
      id: '123',
      name: 'Testes',
      email: 'testes@secretly.com',
    });

    await initialResult;

    expect(service.isAuthenticated()).toBe(true);

    const request = {
      token: 'a'.repeat(43),
      newPassword: 'NovaSenha123',
    };

    const result = firstValueFrom(service.resetPassword(request));

    const csrfRequest = httpTesting.expectOne('/api/auth/csrf');

    expect(csrfRequest.request.method).toBe('GET');

    csrfRequest.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    const resetRequest = httpTesting.expectOne('/api/auth/reset-password');

    expect(resetRequest.request.method).toBe('POST');
    expect(resetRequest.request.body).toEqual(request);

    resetRequest.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    await result;

    expect(service.status()).toBe('unknown');
    expect(service.currentUser()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
  });
});
