import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';

import { ActivatedRoute, Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { catchError, combineLatest, from, map, of, startWith, Subject, switchMap } from 'rxjs';

import { ParticipantService } from '../../services/participant.service';

type AccessState = 'loading' | 'invalid' | 'error';

@Component({
  selector: 'app-guest-access',
  imports: [],
  templateUrl: './guest-access.html',
  styleUrls: ['../../../events/pages/public-invite/public-invite.scss', './guest-access.scss'],
})
export class GuestAccess implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly participantService = inject(ParticipantService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly retry$ = new Subject<void>();

  readonly state = signal<AccessState>('loading');

  ngOnInit(): void {
    combineLatest([this.route.paramMap, this.retry$.pipe(startWith(undefined))])
      .pipe(
        switchMap(([params]) => {
          const token = params.get('token');

          if (!token || !/^[A-Za-z0-9_-]{43}$/.test(token)) {
            return of<AccessState>('invalid');
          }

          return this.participantService.recoverAccess(token).pipe(
            switchMap((session) =>
              from(
                this.router.navigate(['/participacao', session.inviteCode], { replaceUrl: true }),
              ).pipe(map((navigated): AccessState => (navigated ? 'loading' : 'error'))),
            ),

            startWith<AccessState>('loading'),

            catchError((error: HttpErrorResponse) => {
              if (error.status === 400 || error.status === 401) {
                return of<AccessState>('invalid');
              }

              return of<AccessState>('error');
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
}
