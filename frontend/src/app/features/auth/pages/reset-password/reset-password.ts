import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { AuthService } from '../../services/auth.service';

@Component({
  selector: 'app-reset-password',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './reset-password.html',
  styleUrl: './reset-password.scss',
})
export class ResetPassword {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly authService = inject(AuthService);
  private readonly route = inject(ActivatedRoute);

  private readonly token =
    this.route.snapshot.queryParamMap.get('token') ?? '';

  readonly loading = signal(false);
  readonly success = signal(false);
  readonly showPassword = signal(false);
  readonly errorMessage = signal('');

  readonly invalidLink = signal(
    !/^[A-Za-z0-9_-]{43}$/.test(this.token),
  );

  readonly form = this.fb.group(
    {
      newPassword: ['', [
        Validators.required,
        Validators.minLength(8),
        Validators.maxLength(72),
        Validators.pattern(/\S/),
        (control: AbstractControl) =>
          new TextEncoder().encode(control.value).length > 72
            ? { maxBytes: true }
            : null,
      ]],

      confirmPassword: ['', [
        Validators.required,
      ]],
    },
    {
      validators: (group: AbstractControl) =>
        group.get('newPassword')?.value ===
        group.get('confirmPassword')?.value
          ? null
          : { passwordMismatch: true },
    },
  );

  togglePassword(): void {
    this.showPassword.update(value => !value);
  }

  submit(): void {
    if (
      this.loading() ||
      this.success() ||
      this.invalidLink()
    ) return;

    this.errorMessage.set('');
    this.form.markAllAsTouched();

    if (this.form.invalid) return;

    this.loading.set(true);

    this.authService.resetPassword({
      token: this.token,
      newPassword: this.form.controls.newPassword.value,
    })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: () => {
          this.form.reset();
          this.showPassword.set(false);
          this.success.set(true);
        },
        error: (error: HttpErrorResponse) => {
          if (error.status === 400) {
            this.form.reset();
            this.invalidLink.set(true);
            return;
          }

          this.errorMessage.set(
            'Não foi possível redefinir sua senha. Tente novamente.',
          );
        },
      });
  }
}