import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  catchError,
  combineLatest,
  map,
  of,
  startWith,
  Subject,
  switchMap,
  throwError,
} from 'rxjs';
import { computed } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { ParticipantService } from '../../../participant/services/participant.service';
import {
  JoinEventResponse,
  GuestSessionResponse,
} from '../../../participant/models/participant.model';
import { EventService } from '../../services/event.service';
import { PublicInviteResponse } from '../../models/event.model';
import { formatEventDate, formatEventBudget } from '../../utils/event-display';

type InviteState =
  | { status: 'loading' }
  | {
      status: 'ready';
      invite: PublicInviteResponse;
      guest: GuestSessionResponse | null;
    }
  | { status: 'not-found' }
  | { status: 'error' };

@Component({
  selector: 'app-public-invite',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './public-invite.html',
  styleUrl: './public-invite.scss',
})
export class PublicInvite implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly eventService = inject(EventService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly retry$ = new Subject<void>();

  readonly failedCover = signal<string | null>(null);
  readonly state = signal<InviteState>({
    status: 'loading',
  });

  readonly formatDate = formatEventDate;
  readonly formatBudget = formatEventBudget;

  ngOnInit(): void {
    combineLatest([this.route.paramMap, this.retry$.pipe(startWith(undefined))])
      .pipe(
        switchMap(([params]) => {
          const inviteCode = params.get('inviteCode');

          if (this.inviteCode() !== inviteCode) {
            this.joinGeneration++;

            this.inviteCode.set(inviteCode);
            this.joinResult.set(null);
            this.joining.set(false);
            this.joinError.set('');
            this.copyFeedback.set('');
            this.nameControl.reset();
          }

          if (!inviteCode) {
            return of<InviteState>({
              status: 'not-found',
            });
          }

          return this.eventService.getPublicInvite(inviteCode).pipe(
            switchMap((invite) =>
              this.participantService.getGuestSession(inviteCode).pipe(
                catchError((error: HttpErrorResponse) => {
                  if (error.status === 401) {
                    return of(null);
                  }

                  return throwError(() => error);
                }),

                map((guest): InviteState => ({
                  status: 'ready',
                  invite,
                  guest,
                })),
              ),
            ),

            startWith<InviteState>({
              status: 'loading',
            }),

            catchError((error: HttpErrorResponse) => {
              if (error.status === 404 || error.status === 400) {
                return of<InviteState>({
                  status: 'not-found',
                });
              }

              return of<InviteState>({
                status: 'error',
              });
            }),
          );
        }),

        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((state) => this.state.set(state));
  }

  retry(): void {
    this.retry$.next();
  }

  onCoverError(url: string): void {
    this.failedCover.set(url);
  }

  private readonly participantService = inject(ParticipantService);

  readonly inviteCode = signal<string | null>(null);
  private joinGeneration = 0;

  readonly nameControl = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(120)],
  });

  readonly joining = signal(false);
  readonly joinError = signal('');
  readonly copyFeedback = signal('');

  readonly joinResult = signal<JoinEventResponse | null>(null);

  readonly accessUrl = computed(() => {
    const participant = this.joinResult();

    if (!participant) {
      return '';
    }

    return `${window.location.origin}/acesso/${participant.accessToken}`;
  });

  joinEvent(): void {
    const view = this.state();
    const inviteCode = this.inviteCode();
    const name = this.nameControl.value.trim();

    this.nameControl.markAsTouched();

    if (
      this.joining() ||
      this.joinResult() ||
      !inviteCode ||
      view.status !== 'ready' ||
      view.guest !== null ||
      !view.invite.acceptingParticipants ||
      this.nameControl.invalid ||
      !name
    ) {
      return;
    }

    const generation = this.joinGeneration;

    this.joining.set(true);
    this.joinError.set('');

    this.participantService
      .join(inviteCode, { name })
      .pipe(
        takeUntilDestroyed(this.destroyRef),

        finalize(() => {
          if (generation === this.joinGeneration) {
            this.joining.set(false);
          }
        }),
      )
      .subscribe({
        next: (participant) => {
          if (generation !== this.joinGeneration) {
            return;
          }

          this.joinResult.set(participant);
        },

        error: (error: HttpErrorResponse) => {
          if (generation !== this.joinGeneration) {
            return;
          }

          if (error.status === 409) {
            this.state.set({
              status: 'ready',
              guest: null,
              invite: {
                ...view.invite,
                acceptingParticipants: false,
              },
            });

            return;
          }

          if (error.status === 404) {
            this.state.set({
              status: 'not-found',
            });

            return;
          }

          this.joinError.set(
            error.status === 400
              ? 'Informe um nome válido.'
              : 'Não foi possível confirmar sua participação. Antes de tentar novamente, consulte o organizador.',
          );
        },
      });
  }

  async copyAccess(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.accessUrl());

      this.copyFeedback.set('Link copiado!');
    } catch {
      this.copyFeedback.set('Selecione e copie o link manualmente.');
    }
  }
}
