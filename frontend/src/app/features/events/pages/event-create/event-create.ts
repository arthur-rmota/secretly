import { Component, inject, signal, OnDestroy } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { finalize } from 'rxjs';
import { EventPreview } from '../../components/event-preview/event-preview';
import { EventService } from '../../services/event.service';

import { CreateEventRequest, CreateEventResponse } from '../../models/event.model';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
  FormControl,
} from '@angular/forms';

import { RouterLink } from '@angular/router';

import { BudgetMode } from '../../models/event.model';

@Component({
  selector: 'app-event-create',
  imports: [ReactiveFormsModule, RouterLink, EventPreview],
  templateUrl: './event-create.html',
  styleUrl: './event-create.scss',
})
export class EventCreate implements OnDestroy {
  private readonly fb = inject(NonNullableFormBuilder);

  readonly cover = signal<File | null>(null);
  readonly coverPreview = signal<string | null>(null);
  readonly coverError = signal('');
  readonly errorMessage = signal('');

  readonly today = new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'America/Sao_Paulo',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(new Date());

  private handleCreationError(error: HttpErrorResponse): void {
    switch (error.status) {
      case 400:
        this.errorMessage.set(error.error?.detail || 'Confira as informações do evento.');
        break;

      case 401:
        this.errorMessage.set('Sua sessão expirou. Entre novamente na sua conta.');
        break;

      case 403:
        this.errorMessage.set('Não foi possível autorizar a solicitação. Tente novamente.');
        break;

      case 413:
        this.errorMessage.set('A imagem selecionada excede o tamanho permitido.');
        break;

      case 503:
        this.errorMessage.set('O armazenamento de imagens está indisponível. Tente novamente.');
        break;

      default:
        this.errorMessage.set('Não foi possível criar o evento. Tente novamente.');
    }
  }
  readonly form = this.fb.group(
    {
      name: ['', [Validators.required, Validators.maxLength(120), Validators.pattern(/\S/)]],

      description: ['', [Validators.maxLength(1000)]],

      exchangeDate: [
        '',
        [
          (control: AbstractControl) =>
            control.value && control.value < this.today ? { pastDate: true } : null,
        ],
      ],

      budgetMode: this.fb.control<BudgetMode | ''>('', Validators.required),

      budgetMin: new FormControl<number | null>(null),

      budgetMax: new FormControl<number | null>(null),
    },
    {
      validators: (group: AbstractControl) => {
        const mode = group.get('budgetMode')?.value;
        const min = group.get('budgetMin')?.value;
        const max = group.get('budgetMax')?.value;

        const validAmount = (value: number | null) =>
          value !== null &&
          Number.isFinite(value) &&
          value >= 0 &&
          value <= 9999999999.99 &&
          /^\d+(\.\d{1,2})?$/.test(String(value));

        if ((mode === 'MINIMUM' || mode === 'RANGE') && !validAmount(min)) {
          return { invalidMinimum: true };
        }

        if ((mode === 'MAXIMUM' || mode === 'RANGE') && !validAmount(max)) {
          return { invalidMaximum: true };
        }

        if (mode === 'RANGE' && max < min) {
          return { invalidRange: true };
        }

        return null;
      },
    },
  );

  get showMinimum(): boolean {
    const mode = this.form.controls.budgetMode.value;

    return mode === 'MINIMUM' || mode === 'RANGE';
  }

  get showMaximum(): boolean {
    const mode = this.form.controls.budgetMode.value;

    return mode === 'MAXIMUM' || mode === 'RANGE';
  }

  onBudgetModeChange(): void {
    if (!this.showMinimum) {
      this.form.controls.budgetMin.reset();
    }

    if (!this.showMaximum) {
      this.form.controls.budgetMax.reset();
    }
  }

  selectCover(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];

    if (!file) return;

    input.value = '';

    this.removeCover();

    if (!['image/jpeg', 'image/png'].includes(file.type)) {
      this.coverError.set('Selecione uma imagem JPEG ou PNG.');
      return;
    }

    if (file.size === 0 || file.size > 5 * 1024 * 1024) {
      this.coverError.set('A imagem deve possuir até 5 MB.');
      return;
    }

    this.cover.set(file);
    this.coverPreview.set(URL.createObjectURL(file));
  }

  removeCover(): void {
    const preview = this.coverPreview();

    if (preview) {
      URL.revokeObjectURL(preview);
    }

    this.cover.set(null);
    this.coverPreview.set(null);
    this.coverError.set('');
  }

  submit(): void {
    if (this.submitting() || this.createdEvent()) {
      return;
    }

    this.errorMessage.set('');
    this.form.markAllAsTouched();

    if (this.form.invalid || this.coverError()) {
      this.errorMessage.set('Confira os campos antes de continuar.');

      return;
    }

    const values = this.form.getRawValue();

    if (!values.budgetMode) {
      return;
    }

    const request: CreateEventRequest = {
      name: values.name.trim(),
      description: values.description.trim() || null,
      exchangeDate: values.exchangeDate || null,
      budgetMode: values.budgetMode,
      budgetMin: this.showMinimum ? values.budgetMin : null,
      budgetMax: this.showMaximum ? values.budgetMax : null,
    };

    this.submitting.set(true);
    this.form.disable();

    this.eventService
      .create(request, this.cover())
      .pipe(
        finalize(() => {
          this.submitting.set(false);

          if (!this.createdEvent()) {
            this.form.enable();
          }
        }),
      )
      .subscribe({
        next: (event) => {
          this.createdEvent.set(event);
          this.removeCover();
        },

        error: (error: HttpErrorResponse) => {
          this.handleCreationError(error);
        },
      });
  }

  ngOnDestroy(): void {
    this.removeCover();
  }
  get previewName(): string {
    const value = this.form.controls.name.value?.trim();

    return value || 'Seu amigo secreto';
  }

  get previewDescription(): string {
    const value = this.form.controls.description.value?.trim();

    return value || 'Descreva aqui a proposta do seu evento.';
  }

  get previewExchangeDate(): string {
    const value = this.form.controls.exchangeDate.value;

    if (!value) {
      return 'Data da troca não definida';
    }

    const date = new Date(`${value}T00:00:00Z`);
    return new Intl.DateTimeFormat('pt-BR', {
      dateStyle: 'long',
      timeZone: 'UTC',
    }).format(date);
  }

  get previewBudget(): string {
    const mode = this.form.controls.budgetMode.value;
    const min = this.form.controls.budgetMin.value;
    const max = this.form.controls.budgetMax.value;

    const formatMoney = (value: number | null): string =>
      new Intl.NumberFormat('pt-BR', {
        style: 'currency',
        currency: 'BRL',
      }).format(value ?? 0);

    switch (mode) {
      case 'NONE':
        return 'Sem limite de valor';

      case 'MINIMUM':
        return min !== null ? `A partir de ${formatMoney(min)}` : 'Valor mínimo não informado';

      case 'MAXIMUM':
        return max !== null ? `Até ${formatMoney(max)}` : 'Valor máximo não informado';

      case 'RANGE':
        if (min !== null && max !== null) {
          return `${formatMoney(min)} até ${formatMoney(max)}`;
        }

        return 'Faixa de valores não informada';

      default:
        return 'Orçamento ainda não definido';
    }
  }
  readonly mobilePreviewOpen = signal(false);

  toggleMobilePreview(): void {
    this.mobilePreviewOpen.update((value) => !value);
  }

  private readonly eventService = inject(EventService);

  readonly submitting = signal(false);

  readonly createdEvent = signal<CreateEventResponse | null>(null);
}
