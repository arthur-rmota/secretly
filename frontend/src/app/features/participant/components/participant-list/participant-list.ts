import { Component, DestroyRef, inject, input, OnInit, signal } from '@angular/core';

import { HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { catchError, combineLatest, map, of, startWith, Subject, switchMap } from 'rxjs';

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
}
