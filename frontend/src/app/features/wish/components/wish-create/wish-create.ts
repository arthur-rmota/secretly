import { Component, DestroyRef, computed, inject, input, output, signal } from '@angular/core';

import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';

import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';

import { EventStatus } from '../../../events/models/event.model';

import { CreateWishRequest, WishMode } from '../../models/wish.model';

import { WishService } from '../../services/wish.service';

@Component({
  selector: 'app-wish-create',
  imports: [ReactiveFormsModule],
  templateUrl: './wish-create.html',
  styleUrl: './wish-create.scss',
})
export class WishCreate {
  private readonly wishService = inject(WishService);
  private readonly destroyRef = inject(DestroyRef);

  readonly mode = input.required<WishMode>();
  readonly contextId = input.required<string>();
  readonly eventStatus = input.required<EventStatus>();
  readonly accessExpired = output<void>();
  readonly wishCreated = output<void>();
  readonly canCreate = computed(() => this.eventStatus() !== 'CLOSED');
  readonly showForm = signal(false);
  readonly saving = signal(false);
  readonly image = signal<File | null>(null);
  readonly imageError = signal('');
  readonly error = signal('');
  readonly success = signal('');
  readonly form = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.maxLength(120)],
    }),

    description: new FormControl('', {
      nonNullable: true,
      validators: [Validators.maxLength(1000)],
    }),
  });

  openForm(): void {
    if (!this.canCreate() || this.saving()) {
      return;
    }

    this.resetForm();
    this.success.set('');
    this.showForm.set(true);
  }

  cancel(): void {
    if (this.saving()) {
      return;
    }

    this.resetForm();
    this.showForm.set(false);
  }

  selectImage(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];

    this.image.set(null);
    this.imageError.set('');

    if (!file) {
      return;
    }

    if (!['image/jpeg', 'image/png'].includes(file.type)) {
      this.imageError.set('Utilize uma imagem JPEG ou PNG.');
      input.value = '';
      return;
    }

    if (file.size > 5 * 1024 * 1024 || file.size === 0) {
      this.imageError.set('A imagem deve possuir até 5 MB.');
      input.value = '';
      return;
    }

    this.image.set(file);
  }

  clearImage(input: HTMLInputElement): void {
    this.image.set(null);
    this.imageError.set('');
    input.value = '';
  }

  submit(): void {
    if (!this.canCreate() || this.saving()) {
      return;
    }

    const name = this.form.controls.name.value.trim();

    if (this.form.invalid || !name || this.imageError()) {
      this.form.markAllAsTouched();
      return;
    }

    const request: CreateWishRequest = {
      name,
      description: this.form.controls.description.value.trim() || null,
    };

    this.saving.set(true);
    this.error.set('');
    this.success.set('');

    const creation$ =
      this.mode() === 'host'
        ? this.wishService.createForHost(this.contextId(), request, this.image())
        : this.wishService.createForGuest(this.contextId(), request, this.image());

    creation$
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: () => {
          this.resetForm();
          this.showForm.set(false);

          this.success.set('Desejo adicionado com sucesso!');
          this.wishCreated.emit();
        },

        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            this.accessExpired.emit();
            return;
          }

          if (error.status === 409) {
            this.error.set('Não é possível adicionar desejos neste evento.');
            return;
          }

          if (error.status === 400 || error.status === 413) {
            this.error.set('Confira os dados e a imagem selecionada.');
            return;
          }

          this.error.set('Não foi possível adicionar o desejo. Tente novamente.');
        },
      });
  }

  private resetForm(): void {
    this.form.reset();
    this.image.set(null);
    this.imageError.set('');
    this.error.set('');
  }
}
