import { Component, DestroyRef, inject, input, OnInit, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, combineLatest, map, of, startWith, Subject, switchMap } from 'rxjs';
import { computed } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { EventStatus } from '../../../events/models/event.model';
import { toObservable } from '@angular/core/rxjs-interop';
import { ParticipantService } from '../../services/participant.service';
import { ParticipantSummary } from '../../models/participant.model';
import { AuthService } from '../../../auth/services/auth.service';

type ParticipantsState =
  | { status: 'loading' }
  | { status: 'ready'; participants: ParticipantSummary[] }
  | { status: 'error' }
  | { status: 'unauthorized' };

@Component({
  selector: 'app-participant-list',
  templateUrl: './participant-list.html',
  imports: [ReactiveFormsModule],
  styleUrl: './participant-list.scss',
})
export class ParticipantList implements OnInit {
  private readonly participantService = inject(ParticipantService);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly eventId = input.required<string>();

  private readonly eventId$ = toObservable(this.eventId);
  private readonly retry$ = new Subject<void>();

  readonly state = signal<ParticipantsState>({
    status: 'loading',
  });

  ngOnInit(): void {
    combineLatest([this.eventId$, this.retry$.pipe(startWith(undefined))])
      .pipe(
        switchMap(([eventId]) =>
          this.participantService.listByEvent(eventId).pipe(
            map((participants): ParticipantsState => ({
              status: 'ready',
              participants,
            })),

            startWith<ParticipantsState>({
              status: 'loading',
            }),

            catchError((error: HttpErrorResponse) => {
              if (error.status === 401) {
                this.authService.clearSession();

                void this.router.navigateByUrl('/login', {
                  replaceUrl: true,
                });

                return of<ParticipantsState>({
                  status: 'unauthorized',
                });
              }

              return of<ParticipantsState>({
                status: 'error',
              });
            }),
          ),
        ),

        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((state) => this.state.set(state));
  }

  retry(): void {
    this.retry$.next();
  }

  readonly eventStatus = input<EventStatus>('CLOSED');

  readonly canEdit = computed(
    () => this.eventStatus() === 'OPEN' || this.eventStatus() === 'REGISTRATION_CLOSED',
  );

  readonly selectedParticipant = signal<ParticipantSummary | null>(null);

  readonly saving = signal(false);

  readonly editError = signal('');

  readonly nameControl = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(120)],
  });

  openEdit(participant: ParticipantSummary, dialog: HTMLDialogElement): void {
    if (!this.canEdit() || this.saving() || this.removing()) {
      return;
    }

    this.selectedParticipant.set(participant);
    this.editError.set('');

    this.nameControl.reset(participant.name);

    dialog.showModal();
  }
  saveName(dialog: HTMLDialogElement): void {
    const participant = this.selectedParticipant();

    if (!participant || !this.canEdit() || this.saving() || this.removing()) {
      return;
    }

    const name = this.nameControl.value.trim();

    if (this.nameControl.invalid || !name) {
      this.nameControl.markAsTouched();

      this.editError.set('Informe um nome válido.');

      return;
    }

    if (name === participant.name) {
      dialog.close();
      return;
    }

    const eventId = this.eventId();

    this.saving.set(true);
    this.editError.set('');

    this.participantService
      .updateName(eventId, participant.id, { name })
      .pipe(
        takeUntilDestroyed(this.destroyRef),

        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: (updatedParticipant) => {
          if (this.eventId() !== eventId) {
            dialog.close();
            return;
          }

          this.state.update((view) => {
            if (view.status !== 'ready') {
              return view;
            }

            return {
              ...view,

              participants: view.participants.map((item) =>
                item.id === updatedParticipant.id ? updatedParticipant : item,
              ),
            };
          });

          dialog.close();
        },

        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            this.authService.clearSession();

            dialog.close();

            void this.router.navigateByUrl('/login', {
              replaceUrl: true,
            });

            return;
          }

          if (error.status === 409) {
            this.editError.set('O estado do evento mudou. Atualize a página.');

            return;
          }

          if (error.status === 404) {
            this.editError.set('Participante não encontrado. Atualize a lista.');

            return;
          }

          this.editError.set('Não foi possível atualizar o nome. Tente novamente.');
        },
      });
  }
  onEditDialogClick(event: MouseEvent, dialog: HTMLDialogElement): void {
    if (!this.saving() && event.target === dialog) {
      dialog.close();
    }
  }
  readonly participantToRemove = signal<ParticipantSummary | null>(null);

  readonly removing = signal(false);

  readonly removeError = signal('');
  openRemove(participant: ParticipantSummary, dialog: HTMLDialogElement): void {
    if (!this.canEdit() || participant.host || this.saving() || this.removing()) {
      return;
    }

    this.participantToRemove.set(participant);
    this.removeError.set('');

    dialog.showModal();
  }
  removeParticipant(dialog: HTMLDialogElement): void {
    const participant = this.participantToRemove();

    if (!participant || participant.host || !this.canEdit() || this.saving() || this.removing()) {
      return;
    }

    const eventId = this.eventId();

    this.removing.set(true);
    this.removeError.set('');

    this.participantService
      .remove(eventId, participant.id)
      .pipe(
        takeUntilDestroyed(this.destroyRef),

        finalize(() => this.removing.set(false)),
      )
      .subscribe({
        next: () => {
          if (this.eventId() !== eventId) {
            dialog.close();
            return;
          }

          this.state.update((view) => {
            if (view.status !== 'ready') {
              return view;
            }

            return {
              ...view,

              participants: view.participants.filter((item) => item.id !== participant.id),
            };
          });

          dialog.close();

          this.participantToRemove.set(null);
        },

        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            this.authService.clearSession();

            dialog.close();

            void this.router.navigateByUrl('/login', {
              replaceUrl: true,
            });

            return;
          }

          if (error.status === 404) {
            this.removeError.set('Participante não encontrado. Atualize a lista.');

            return;
          }

          if (error.status === 409) {
            this.removeError.set('A remoção não é permitida no estado atual do evento.');

            return;
          }

          this.removeError.set('Não foi possível remover o participante. Tente novamente.');
        },
      });
  }
  onRemoveDialogClick(event: MouseEvent, dialog: HTMLDialogElement): void {
    if (!this.removing() && event.target === dialog) {
      dialog.close();
    }
  }
}
