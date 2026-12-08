import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';

import { ForgotPassword } from './forgot-password';
import { AuthService } from '../../services/auth.service';
import { routes } from '../../../../app.routes';

describe('ForgotPassword', () => {
  let component: ForgotPassword;
  let harness: RouterTestingHarness;

  const authServiceMock = {
    forgotPassword: vi.fn(),
    getCurrentUser: vi.fn(),
  };

  const request = {
    email: 'testes@secretly.com',
  };

  beforeEach(async () => {
    authServiceMock.forgotPassword.mockReset();

    authServiceMock.getCurrentUser.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401 })),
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

    harness = await RouterTestingHarness.create();

    component = await harness.navigateByUrl(
      '/recuperar-senha',
      ForgotPassword,
    );
  });

  it('should reject empty email', () => {
    component.submit();

    expect(component.form.invalid).toBe(true);
    expect(authServiceMock.forgotPassword).not.toHaveBeenCalled();
  });

  it('should reject invalid email', () => {
    component.form.setValue({
      email: 'invalid-email',
    });

    component.submit();

    expect(component.form.invalid).toBe(true);
    expect(authServiceMock.forgotPassword).not.toHaveBeenCalled();
  });

  it('should request password recovery successfully', () => {
    authServiceMock.forgotPassword.mockReturnValue(of(undefined));

    component.form.setValue(request);
    component.submit();

    expect(authServiceMock.forgotPassword)
      .toHaveBeenCalledWith(request);

    expect(component.success()).toBe(true);
    expect(component.loading()).toBe(false);
    expect(component.form.controls.email.value).toBe('');

    harness.detectChanges();

    expect(harness.routeNativeElement?.textContent)
      .toContain('Se o e-mail informado estiver cadastrado');
  });

  it('should display error when request fails', () => {
    authServiceMock.forgotPassword.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );

    component.form.setValue(request);
    component.submit();

    expect(component.success()).toBe(false);
    expect(component.loading()).toBe(false);
    expect(component.errorMessage()).not.toBe('');
  });

  it('should prevent duplicated submissions', () => {
    const response = new Subject<void>();

    authServiceMock.forgotPassword.mockReturnValue(response);

    component.form.setValue(request);

    component.submit();
    component.submit();

    expect(component.loading()).toBe(true);

    expect(authServiceMock.forgotPassword)
      .toHaveBeenCalledTimes(1);

    response.next(undefined);
    response.complete();

    expect(component.loading()).toBe(false);
    expect(component.success()).toBe(true);
  });
});