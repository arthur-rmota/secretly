import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { provideRouter } from '@angular/router';
import { Register } from './register';
import { AuthService } from '../../services/auth.service';

describe('Register', () => {
  let component: Register;
  let fixture: ComponentFixture<Register>;

  const authServiceMock = {
    register: vi.fn(),
  };

  const validRequest = {
    name: 'Arthur',
    email: 'arthur@example.com',
    password: 'Segredo8',
  };

  beforeEach(async () => {
    authServiceMock.register.mockReset();

    await TestBed.configureTestingModule({
      imports: [Register],
      providers: [
        {
          provide: AuthService,
          useValue: authServiceMock,
        },
        provideRouter([]),
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(Register);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create the component', () => {
    expect(component).toBeTruthy();
  });

  it('should reject empty form', () => {
    component.submit();

    expect(component.form.invalid).toBe(true);
    expect(authServiceMock.register).not.toHaveBeenCalled();
  });

  it('should reject password shorter than 8 characters', () => {
    component.form.setValue({
      ...validRequest,
      password: '1234567',
    });

    component.submit();

    expect(component.form.invalid).toBe(true);
    expect(authServiceMock.register).not.toHaveBeenCalled();
  });

  it('should register with a valid 8-character password', () => {
    authServiceMock.register.mockReturnValue(
      of({
        id: '123',
        name: validRequest.name,
        email: validRequest.email,
      }),
    );

    component.form.setValue(validRequest);
    component.submit();

    expect(authServiceMock.register).toHaveBeenCalledWith(validRequest);
    expect(component.success()).toBe(true);
    expect(component.loading()).toBe(false);
  });

  it('should display duplicated email error', () => {
    authServiceMock.register.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            statusText: 'Conflict',
          }),
      ),
    );

    component.form.setValue(validRequest);
    component.submit();

    expect(component.fieldErrors()['email']).toBe('Este e-mail já está cadastrado.');

    expect(component.success()).toBe(false);
    expect(component.loading()).toBe(false);
  });

  it('should toggle password visibility', () => {
    expect(component.showPassword()).toBe(false);

    component.togglePassword();
    expect(component.showPassword()).toBe(true);

    component.togglePassword();
    expect(component.showPassword()).toBe(false);
  });
});
