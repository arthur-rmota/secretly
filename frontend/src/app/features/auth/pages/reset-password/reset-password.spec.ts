import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { ResetPassword } from './reset-password';
import { AuthService } from '../../services/auth.service';
import { routes } from '../../../../app.routes';

describe('ResetPassword', () => {
  let harness: RouterTestingHarness;

  const token = 'a'.repeat(43);

  const authServiceMock = {
    resetPassword: vi.fn(),
    getCurrentUser: vi.fn(),
  };

  const validForm = {
    newPassword: 'NovaSenha123',
    confirmPassword: 'NovaSenha123',
  };

  beforeEach(async () => {
    authServiceMock.resetPassword.mockReset();
    authServiceMock.getCurrentUser.mockReset();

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
  });

  async function openValidLink(): Promise<ResetPassword> {
    return harness.navigateByUrl(
      `/redefinir-senha?token=${token}`,
      ResetPassword,
    );
  }

  it('should reject missing token', async () => {
    const component = await harness.navigateByUrl(
      '/redefinir-senha',
      ResetPassword,
    );

    expect(component.invalidLink()).toBe(true);

    component.submit();

    expect(authServiceMock.resetPassword).not.toHaveBeenCalled();
  });

  it('should reject malformed token', async () => {
    const component = await harness.navigateByUrl(
      '/redefinir-senha?token=invalid',
      ResetPassword,
    );

    expect(component.invalidLink()).toBe(true);

    component.submit();

    expect(authServiceMock.resetPassword).not.toHaveBeenCalled();
  });

  it('should reject short password', async () => {
    const component = await openValidLink();

    component.form.setValue({
      newPassword: '123',
      confirmPassword: '123',
    });

    component.submit();

    expect(component.form.invalid).toBe(true);
    expect(authServiceMock.resetPassword).not.toHaveBeenCalled();
  });

  it('should reject mismatched passwords', async () => {
    const component = await openValidLink();

    component.form.setValue({
      newPassword: 'NovaSenha123',
      confirmPassword: 'OutraSenha123',
    });

    component.submit();

    expect(component.form.hasError('passwordMismatch')).toBe(true);
    expect(authServiceMock.resetPassword).not.toHaveBeenCalled();
  });

  it('should reject passwords exceeding 72 bytes', async () => {
    const component = await openValidLink();

    const password = 'é'.repeat(37);

    component.form.setValue({
      newPassword: password,
      confirmPassword: password,
    });

    component.submit();

    expect(
      component.form.controls.newPassword.hasError('maxBytes'),
    ).toBe(true);

    expect(authServiceMock.resetPassword).not.toHaveBeenCalled();
  });

  it('should reset password successfully', async () => {
    const component = await openValidLink();

    authServiceMock.resetPassword.mockReturnValue(of(undefined));

    component.form.setValue(validForm);
    component.submit();

    expect(authServiceMock.resetPassword).toHaveBeenCalledWith({
      token,
      newPassword: validForm.newPassword,
    });

    expect(component.success()).toBe(true);
    expect(component.loading()).toBe(false);

    expect(component.form.controls.newPassword.value).toBe('');

    harness.detectChanges();

    expect(harness.routeNativeElement?.textContent)
      .toContain('Senha redefinida!');
  });

  it('should display invalid link when backend rejects token', async () => {
    const component = await openValidLink();

    authServiceMock.resetPassword.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 400 })),
    );

    component.form.setValue(validForm);
    component.submit();

    expect(component.invalidLink()).toBe(true);
    expect(component.success()).toBe(false);
    expect(component.loading()).toBe(false);
  });

  it('should allow retry when server fails', async () => {
    const component = await openValidLink();

    authServiceMock.resetPassword.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );

    component.form.setValue(validForm);
    component.submit();

    expect(component.errorMessage()).not.toBe('');
    expect(component.invalidLink()).toBe(false);
    expect(component.success()).toBe(false);
    expect(component.loading()).toBe(false);
  });

  it('should allow access even when user is authenticated', async () => {
    authServiceMock.getCurrentUser.mockReturnValue(
      of({
        id: '123',
        name: 'Testes',
        email: 'testes@secretly.com',
      }),
    );

    const component = await openValidLink();

    expect(component).toBeTruthy();
    expect(component.invalidLink()).toBe(false);
  });
});