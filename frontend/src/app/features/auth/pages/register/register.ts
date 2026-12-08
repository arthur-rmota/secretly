import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import {
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { finalize } from 'rxjs';

import { AuthService } from '../../services/auth.service';
import { ApiError } from '../../models/auth.model';

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule],
  templateUrl: './register.html',
  styleUrl: './register.scss',
})
export class Register {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly authService = inject(AuthService);

  readonly loading = signal(false);
  readonly success = signal(false);
  readonly errorMessage = signal('');
  readonly fieldErrors = signal<Record<string, string>>({});
  readonly showPassword = signal(false);

  readonly form = this.fb.group({
    name: ['', [
      Validators.required,
      Validators.maxLength(120),
    ]],
    email: ['', [
      Validators.required,
      Validators.email,
      Validators.maxLength(254),
    ]],
    password: ['', [
      Validators.required,
      Validators.minLength(8),
      Validators.maxLength(72),
    ]],
  });

  togglePassword(): void {
    this.showPassword.update(value => !value);
  }

  getFieldError(field: 'name' | 'email' | 'password'): string {
    const control = this.form.controls[field];
    const serverError = this.fieldErrors()[field];

    if (serverError) return serverError;
    if (!control.touched || !control.errors) return '';

    if (control.hasError('required')) {
      return 'Este campo é obrigatório.';
    }

    if (control.hasError('email')) {
      return 'Informe um e-mail válido.';
    }

    if (control.hasError('minlength')) {
      return 'A senha deve ter pelo menos 8 caracteres.';
    }

    if (control.hasError('maxlength')) {
      return 'Limite de caracteres excedido.';
    }

    return 'Campo inválido.';
  }

  submit(): void {
    if (this.loading() || this.success()) return;

    this.errorMessage.set('');
    this.fieldErrors.set({});
    this.form.markAllAsTouched();

    if (this.form.invalid) return;

    const request = this.form.getRawValue();

    if (!request.name.trim()) {
      this.fieldErrors.set({
        name: 'O nome é obrigatório.',
      });
      return;
    }

    if (new TextEncoder().encode(request.password).length > 72) {
      this.fieldErrors.set({
        password: 'A senha deve ter até 72 bytes.',
      });
      return;
    }

    this.loading.set(true);

    this.authService.register(request)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: () => {
          this.success.set(true);
          this.form.reset();
        },
        error: (error: HttpErrorResponse) => {
          const response = error.error as ApiError | null;

          if (error.status === 409) {
            this.fieldErrors.set({
              email: 'Este e-mail já está cadastrado.',
            });
            return;
          }

          if (error.status === 400 && response?.errors) {
            this.fieldErrors.set(response.errors);
            return;
          }

          this.errorMessage.set(
            'Não foi possível realizar o cadastro. Tente novamente.',
          );
        },
      });
  }
}