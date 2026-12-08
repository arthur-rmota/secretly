import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter, Router, NavigationEnd } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { filter, firstValueFrom, of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { signal } from '@angular/core';
import { Login } from './login';
import { AuthService } from '../../services/auth.service';
import { routes } from '../../../../app.routes';

describe('Login and route protection', () => {
  let component: Login;
  let harness: RouterTestingHarness;
  let router: Router;

  const authServiceMock = {
    login: vi.fn(),
    getCurrentUser: vi.fn(),
    currentUser: signal(null),
  };

  const credentials = {
    email: 'testes@secretly.com',
    password: 'admin123',
  };

  beforeEach(async () => {
    authServiceMock.login.mockReset();
    authServiceMock.getCurrentUser.mockReset();

    authServiceMock.getCurrentUser.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 401,
          }),
      ),
    );

    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        {
          provide: AuthService,
          useValue: authServiceMock,
        },
      ],
    });

    router = TestBed.inject(Router);
    harness = await RouterTestingHarness.create();
    component = await harness.navigateByUrl('/login', Login);
  });

  it('should reject empty form', () => {
    component.submit();

    expect(component.form.invalid).toBe(true);
    expect(authServiceMock.login).not.toHaveBeenCalled();
  });

  it('should login and navigate to events', async () => {
    authServiceMock.login.mockReturnValue(of(undefined));

    authServiceMock.getCurrentUser.mockReturnValue(
      of({
        id: '123',
        name: 'Testes',
        email: credentials.email,
      }),
    );

    component.form.setValue(credentials);

    const navigation = firstValueFrom(
      router.events.pipe(filter((event) => event instanceof NavigationEnd)),
    );

    component.submit();

    await navigation;

    expect(authServiceMock.login).toHaveBeenCalledWith(credentials);

    expect(router.url).toBe('/eventos');
    expect(component.loading()).toBe(false);
  });

  it('should display invalid credentials error', () => {
    authServiceMock.login.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 401,
          }),
      ),
    );

    component.form.setValue(credentials);
    component.submit();

    expect(component.errorMessage()).toBe('E-mail ou senha incorretos.');

    expect(component.loading()).toBe(false);
    expect(router.url).toBe('/login');
  });

  it('should block unauthenticated access to events', async () => {
    await harness.navigateByUrl('/eventos');

    expect(authServiceMock.getCurrentUser).toHaveBeenCalled();

    expect(router.url).toBe('/login');
  });

  it('should toggle password visibility', () => {
    expect(component.showPassword()).toBe(false);

    component.togglePassword();
    expect(component.showPassword()).toBe(true);

    component.togglePassword();
    expect(component.showPassword()).toBe(false);
  });

  it('should redirect authenticated user away from register', async () => {
    authServiceMock.getCurrentUser.mockReturnValue(
      of({
        id: '123',
        name: 'Testes',
        email: credentials.email,
      }),
    );

    await harness.navigateByUrl('/cadastro');

    expect(router.url).toBe('/eventos');
  });

  it('should redirect authenticated user away from login', async () => {
    authServiceMock.getCurrentUser.mockReturnValue(
      of({
        id: '123',
        name: 'Testes',
        email: credentials.email,
      }),
    );

    await harness.navigateByUrl('/eventos');
    await harness.navigateByUrl('/login');

    expect(router.url).toBe('/eventos');
  });

  it('should redirect anonymous user from root to login', async () => {
    await harness.navigateByUrl('/');

    expect(router.url).toBe('/login');
  });
});
