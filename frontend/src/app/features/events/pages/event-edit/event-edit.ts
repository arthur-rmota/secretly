import { Component, computed, DestroyRef, inject, OnDestroy, OnInit, signal } from '@angular/core';

import { HttpErrorResponse } from '@angular/common/http';
import { NonNullableFormBuilder } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import {
  catchError,
  combineLatest,
  EMPTY,
  finalize,
  skip,
  startWith,
  Subject,
  switchMap,
  takeUntil,
} from 'rxjs';

import { EventService } from '../../services/event.service';
import { AuthService } from '../../../auth/services/auth.service';

import { CoverAction, EventSummary } from '../../models/event.model';

import { createEventForm, buildEventRequest, getToday } from '../../utils/event-form';

import { formatEventDate, formatEventBudget } from '../../utils/event-display';

import { EventPreview } from '../../components/event-preview/event-preview';
import { EventFormFields } from '../../components/event-form-fields/event-form-fields';

@Component({
  selector: 'app-event-edit',
  imports: [RouterLink, EventPreview, EventFormFields],
  templateUrl: './event-edit.html',
  styleUrls: ['../event-create/event-create.scss', './event-edit.scss'],
})
export class EventEdit implements OnInit, OnDestroy {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly eventService = inject(EventService);
  private readonly authService = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);

  private readonly retry$ = new Subject<void>();

  readonly today = getToday();

  readonly event = signal<EventSummary | null>(null);
  readonly loading = signal(true);
  readonly loadError = signal('');
  readonly errorMessage = signal('');
  readonly submitting = signal(false);

  readonly cover = signal<File | null>(null);
  readonly coverAction = signal<CoverAction>('KEEP');
  readonly coverError = signal('');

  private readonly localPreview = signal<string | null>(null);

  readonly mobilePreviewOpen = signal(false);

  form = createEventForm(this.fb, this.today);

  readonly budgetLocked = computed(() => this.event()?.status === 'DRAWN');

  readonly coverPreview = computed(() => {
    if (this.coverAction() === 'REMOVE') {
      return null;
    }

    return this.localPreview() ?? this.event()?.coverUrl ?? null;
  });

  ngOnInit(): void {
    combineLatest([this.route.paramMap, this.retry$.pipe(startWith(undefined))])
      .pipe(
        switchMap(([params]) => {
          this.loading.set(true);
          this.loadError.set('');
          this.errorMessage.set('');
          this.coverError.set('');
          this.event.set(null);

          this.releasePreview();
          this.cover.set(null);
          this.coverAction.set('KEEP');

          const eventId = params.get('id');

          if (!eventId) {
            this.loading.set(false);
            this.loadError.set('Evento não encontrado.');
            return EMPTY;
          }

          return this.eventService.getDetails(eventId).pipe(
            catchError((error: HttpErrorResponse) => {
              if (error.status === 401) {
                this.redirectToLogin();
              }

              this.loadError.set(
                error.status === 404 || error.status === 400
                  ? 'Evento não encontrado.'
                  : 'Não foi possível carregar o evento.',
              );

              return EMPTY;
            }),
            finalize(() => this.loading.set(false)),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((event) => {
        this.form = createEventForm(this.fb, this.today, event);

        this.event.set(event);
        this.applyBudgetLock();
      });
  }

  retry(): void {
    this.retry$.next();
  }

  private applyBudgetLock(): void {
    if (this.budgetLocked()) {
      this.form.controls.budgetMode.disable();
      this.form.controls.budgetMin.disable();
      this.form.controls.budgetMax.disable();
    }
  }

  get minimumDate(): string | null {
    const originalDate = this.event()?.exchangeDate;

    return originalDate && originalDate < this.today ? null : this.today;
  }

  onBudgetModeChange(): void {
    if (this.budgetLocked()) return;

    const mode = this.form.controls.budgetMode.value;

    if (mode !== 'MINIMUM' && mode !== 'RANGE') {
      this.form.controls.budgetMin.reset();
    }

    if (mode !== 'MAXIMUM' && mode !== 'RANGE') {
      this.form.controls.budgetMax.reset();
    }
  }

  selectCover(event: Event): void {
    if (this.submitting()) return;

    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];

    if (!file) return;

    input.value = '';

    if (!['image/jpeg', 'image/png'].includes(file.type)) {
      this.coverError.set('Selecione uma imagem JPEG ou PNG.');
      return;
    }

    if (file.size === 0 || file.size > 5 * 1024 * 1024) {
      this.coverError.set('A imagem deve possuir até 5 MB.');
      return;
    }

    this.releasePreview();

    this.cover.set(file);
    this.localPreview.set(URL.createObjectURL(file));
    this.coverAction.set('REPLACE');
    this.coverError.set('');
  }

  removeCover(): void {
    if (this.submitting()) return;

    this.releasePreview();
    this.cover.set(null);
    this.coverError.set('');

    this.coverAction.set(this.event()?.coverUrl ? 'REMOVE' : 'KEEP');
  }

  private releasePreview(): void {
    const preview = this.localPreview();

    if (preview) {
      URL.revokeObjectURL(preview);
    }

    this.localPreview.set(null);
  }

  get previewName(): string {
    return this.form.controls.name.value.trim() || 'Seu amigo secreto';
  }

  get previewDescription(): string {
    return this.form.controls.description.value.trim() || 'Nenhuma descrição adicionada.';
  }

  get previewExchangeDate(): string {
    return formatEventDate(this.form.controls.exchangeDate.value || null);
  }

  get previewBudget(): string {
    const event = this.event();
    const request = buildEventRequest(this.form);

    return event && request
      ? formatEventBudget({ ...event, ...request })
      : 'Orçamento ainda não definido';
  }

  toggleMobilePreview(): void {
    this.mobilePreviewOpen.update((value) => !value);
  }

  submit(): void {
    const event = this.event();

    if (!event || event.status === 'CLOSED' || this.submitting()) {
      return;
    }

    this.errorMessage.set('');
    this.form.markAllAsTouched();

    if (this.form.invalid || this.coverError()) {
      this.errorMessage.set('Confira os campos antes de continuar.');
      return;
    }

    const request = buildEventRequest(this.form);

    if (!request) return;

    const submittedForm = this.form;

    this.submitting.set(true);
    submittedForm.disable();

    this.eventService
      .update(event.id, request, this.coverAction(), this.cover())
      .pipe(
        takeUntil(this.route.paramMap.pipe(skip(1))),
        takeUntilDestroyed(this.destroyRef),

        finalize(() => {
          this.submitting.set(false);

          if (this.form === submittedForm) {
            this.form.enable();
            this.applyBudgetLock();
          }
        }),
      )
      .subscribe({
        next: () => {
          void this.router.navigate(['/eventos', event.id], { replaceUrl: true });
        },

        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            this.redirectToLogin();
            return;
          }

          this.errorMessage.set(
            error.status === 409
              ? 'O estado do evento mudou. Confira as permissões antes de tentar novamente.'
              : error.error?.detail || 'Não foi possível salvar as alterações.',
          );
        },
      });
  }

  private redirectToLogin(): void {
    this.authService.clearSession();

    void this.router.navigateByUrl('/login', {
      replaceUrl: true,
    });
  }

  ngOnDestroy(): void {
    this.releasePreview();
  }
}
