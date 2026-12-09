import {
  Component,
  DestroyRef,
  inject,
  OnInit,
  signal,
} from '@angular/core';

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
} from 'rxjs';

import { ParticipantService } from '../../services/participant.service';
import { GuestSessionResponse } from '../../models/participant.model';

import { EventService } from '../../../events/services/event.service';

import {
  EventStatus,
  PublicInviteResponse,
} from '../../../events/models/event.model';

import {
  formatEventDate,
  formatEventBudget,
} from '../../../events/utils/event-display';

type DashboardState =
  | { status: 'loading' }
  | {
      status: 'ready';
      guest: GuestSessionResponse;
      invite: PublicInviteResponse;
    }
  | { status: 'unauthorized' }
  | { status: 'error' };

@Component({
  selector: 'app-guest-dashboard',
  imports: [RouterLink],
  templateUrl: './guest-dashboard.html',
  styleUrls: [
    '../../../events/pages/public-invite/public-invite.scss',
    './guest-dashboard.scss',
  ],
})
export class GuestDashboard implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly participantService = inject(ParticipantService);
  private readonly eventService = inject(EventService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly retry$ = new Subject<void>();

  readonly inviteCode = signal('');
  readonly failedCover = signal<string | null>(null);

  readonly state = signal<DashboardState>({
    status: 'loading',
  });

  readonly formatDate = formatEventDate;
  readonly formatBudget = formatEventBudget;

  readonly statusLabels: Record<EventStatus, string> = {
    OPEN: 'Inscrições abertas',
    REGISTRATION_CLOSED: 'Inscrições encerradas',
    DRAWN: 'Sorteio realizado',
    CLOSED: 'Evento encerrado',
  };

  ngOnInit(): void {
    combineLatest([
      this.route.paramMap,
      this.retry$.pipe(startWith(undefined)),
    ])
      .pipe(
        switchMap(([params]) => {
          const inviteCode = params.get('inviteCode');

          this.inviteCode.set(inviteCode ?? '');
          this.failedCover.set(null);

          if (!inviteCode) {
            return of<DashboardState>({
              status: 'unauthorized',
            });
          }

          return this.participantService
            .getGuestSession(inviteCode)
            .pipe(
              switchMap((guest) =>
                this.eventService
                  .getPublicInvite(inviteCode)
                  .pipe(
                    map((invite): DashboardState => ({
                      status: 'ready',
                      guest,
                      invite,
                    })),
                  ),
              ),

              startWith<DashboardState>({
                status: 'loading',
              }),

              catchError((error: HttpErrorResponse) => {
                if (error.status === 401) {
                  return of<DashboardState>({
                    status: 'unauthorized',
                  });
                }

                return of<DashboardState>({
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
}