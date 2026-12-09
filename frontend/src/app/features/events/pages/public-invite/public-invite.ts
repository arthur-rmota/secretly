import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';

import { ActivatedRoute } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { catchError, combineLatest, map, of, startWith, Subject, switchMap } from 'rxjs';

import { EventService } from '../../services/event.service';
import { PublicInviteResponse } from '../../models/event.model';

import { formatEventDate, formatEventBudget } from '../../utils/event-display';

type InviteState =
  | { status: 'loading' }
  | { status: 'ready'; invite: PublicInviteResponse }
  | { status: 'not-found' }
  | { status: 'error' };

@Component({
  selector: 'app-public-invite',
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

          if (!inviteCode) {
            return of<InviteState>({
              status: 'not-found',
            });
          }

          return this.eventService.getPublicInvite(inviteCode).pipe(
            map((invite): InviteState => ({
              status: 'ready',
              invite,
            })),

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
}
