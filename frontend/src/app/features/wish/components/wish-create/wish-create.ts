import { Component, DestroyRef, computed, inject, input, output, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { EventStatus } from '../../../events/models/event.model';
import { CreateWishRequest, WishMode, WishResponse, ImageAction } from '../../models/wish.model';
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
  readonly wishUpdated = output<void>();
  readonly editingWish = signal<WishResponse | null>(null);
  readonly isEditing = computed(() => this.editingWish() !== null);
  readonly removeExistingImage = signal(false);
  readonly canCreate = computed(() => this.eventStatus() !== 'CLOSED');
  readonly showForm = signal(false);
  readonly saving = signal(false);
  readonly image = signal<File | null>(null);
  readonly imageAction = computed<ImageAction>(() => {
    if (this.image()) {
      return 'REPLACE';
    }

    return this.removeExistingImage() ? 'REMOVE' : 'KEEP';
  });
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

  openEdit(wish: WishResponse): void {
    if (!this.canCreate() || this.saving()) {
      return;
    }

    this.resetForm();
    this.success.set('');

    this.editingWish.set(wish);

    this.form.setValue({
      name: wish.name,
      description: wish.description ?? '',
    });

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
    this.removeExistingImage.set(false);
  }

  clearImage(input: HTMLInputElement): void {
    this.image.set(null);
    this.imageError.set('');
    input.value = '';
  }

  toggleExistingImage(): void {
    if (this.saving() || !this.editingWish()?.hasImage) {
      return;
    }

    this.removeExistingImage.update((value) => !value);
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

    const editingWish = this.editingWish();

    const request$ = editingWish
      ? this.mode() === 'host'
        ? this.wishService.updateForHost(
            this.contextId(),
            editingWish.id,
            request,
            this.imageAction(),
            this.image(),
          )
        : this.wishService.updateForGuest(
            this.contextId(),
            editingWish.id,
            request,
            this.imageAction(),
            this.image(),
          )
      : this.mode() === 'host'
        ? this.wishService.createForHost(this.contextId(), request, this.image())
        : this.wishService.createForGuest(this.contextId(), request, this.image());

    request$
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: () => {
          this.resetForm();
          this.showForm.set(false);

          if (editingWish) {
            this.success.set('Desejo atualizado com sucesso!');
            this.wishUpdated.emit();
          } else {
            this.success.set('Desejo adicionado com sucesso!');
            this.wishCreated.emit();
          }
        },

        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            this.accessExpired.emit();
            return;
          }

          if (error.status === 409) {
            this.error.set('Não é possível alterar desejos neste evento.');
            return;
          }

          if (error.status === 404 && editingWish) {
            this.error.set('Desejo não encontrado.');
            return;
          }

          if (error.status === 400 || error.status === 413) {
            this.error.set('Confira os dados e a imagem selecionada.');
            return;
          }

          this.error.set(
            editingWish
              ? 'Não foi possível atualizar o desejo. Tente novamente.'
              : 'Não foi possível adicionar o desejo. Tente novamente.',
          );
        },
      });
  }

  private resetForm(): void {
    this.form.reset();
    this.image.set(null);
    this.imageError.set('');
    this.error.set('');
    this.editingWish.set(null);
    this.removeExistingImage.set(false);
  }
}
