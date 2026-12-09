import { Component, DestroyRef, inject, OnInit, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  catchError,
  combineLatest,
  map,
  of,
  startWith,
  Subject,
  switchMap,
  finalize,
  filter,
  takeUntil,
} from 'rxjs';
import { EventService } from '../../services/event.service';
import { EventSummary } from '../../models/event.model';
import { AuthService } from '../../../auth/services/auth.service';
import { EventDetailsContent } from '../../components/event-details-content/event-details-content';
import { EventInvite } from '../../components/event-invite/event-invite';
import { ParticipantList } from '../../../participant/components/participant-list/participant-list';
import { WishCreate } from '../../../wish/components/wish-create/wish-create';

type DetailsState =
  | { status: 'loading' }
  | { status: 'ready'; event: EventSummary }
  | { status: 'not-found' }
  | { status: 'error' }
  | { status: 'unauthorized' };

@Component({
  selector: 'app-event-details',
  imports: [RouterLink, EventDetailsContent, EventInvite, ParticipantList, WishCreate],
  templateUrl: './event-details.html',
  styleUrl: './event-details.scss',
})
export class EventDetails implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly eventService = inject(EventService);
  private readonly authService = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly retry$ = new Subject<void>();

  readonly closing = signal(false);
  readonly closeError = signal('');
  readonly state = signal<DetailsState>({
    status: 'loading',
  });

  ngOnInit(): void {
    combineLatest([this.route.paramMap, this.retry$.pipe(startWith(undefined))])
      .pipe(
        switchMap(([params]) => {
          const eventId = params.get('id');

          if (!eventId) {
            return of<DetailsState>({
              status: 'not-found',
            });
          }

          return this.eventService.getDetails(eventId).pipe(
            map((event): DetailsState => ({
              status: 'ready',
              event,
            })),

            startWith<DetailsState>({
              status: 'loading',
            }),

            catchError((error: HttpErrorResponse) => {
              if (error.status === 401) {
                this.authService.clearSession();

                void this.router.navigateByUrl('/login', {
                  replaceUrl: true,
                });

                return of<DetailsState>({
                  status: 'unauthorized',
                });
              }

              if (error.status === 404 || error.status === 400) {
                return of<DetailsState>({
                  status: 'not-found',
                });
              }

              return of<DetailsState>({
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
  closeEvent(): void {
    const view = this.state();

    if (view.status !== 'ready' || view.event.status !== 'DRAWN' || this.closing()) {
      return;
    }

    const eventId = view.event.id;

    this.closeError.set('');
    this.closing.set(true);

    this.eventService
      .close(eventId)
      .pipe(
        takeUntil(this.route.paramMap.pipe(filter((params) => params.get('id') !== eventId))),

        takeUntilDestroyed(this.destroyRef),

        finalize(() => this.closing.set(false)),
      )
      .subscribe({
        next: (event) => {
          this.state.set({
            status: 'ready',
            event,
          });
        },

        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            this.authService.clearSession();

            this.state.set({ status: 'unauthorized' });

            void this.router.navigateByUrl('/login', {
              replaceUrl: true,
            });

            return;
          }

          if (error.status === 404) {
            this.state.set({ status: 'not-found' });
            return;
          }

          this.closeError.set(
            error.status === 409
              ? 'O estado do evento mudou. Atualize a página.'
              : 'Não foi possível encerrar o evento. Tente novamente.',
          );
        },
      });
  }
  onCloseDialogClick(event: MouseEvent, dialog: HTMLDialogElement): void {
    if (!this.closing() && event.target === dialog) {
      dialog.close();
    }
  }
}
