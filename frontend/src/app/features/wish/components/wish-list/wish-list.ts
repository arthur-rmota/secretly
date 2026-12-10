import {
  Component,
  DestroyRef,
  computed,
  inject,
  input,
  output,
  OnInit,
  signal,
} from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { catchError, combineLatest, map, of, startWith, Subject, switchMap } from 'rxjs';
import { EventStatus } from '../../../events/models/event.model';
import { WishMode, WishResponse } from '../../models/wish.model';
import { WishService } from '../../services/wish.service';
import { WishCreate } from '../wish-create/wish-create';


type WishesState =
  | { status: 'loading' }
  | { status: 'ready'; wishes: WishResponse[] }
  | { status: 'error' }
  | { status: 'unauthorized' };

@Component({
  selector: 'app-wish-list',
  imports: [WishCreate],
  templateUrl: './wish-list.html',
  styleUrl: './wish-list.scss',
})
export class WishList implements OnInit {
  private readonly wishService = inject(WishService);
  private readonly destroyRef = inject(DestroyRef);

  readonly mode = input.required<WishMode>();
  readonly contextId = input.required<string>();
  readonly eventStatus = input.required<EventStatus>();

  readonly accessExpired = output<void>();

  private readonly context = computed(() => ({
    mode: this.mode(),
    id: this.contextId(),
  }));

  private readonly context$ = toObservable(this.context);
  private readonly retry$ = new Subject<void>();

  readonly state = signal<WishesState>({
    status: 'loading',
  });

  ngOnInit(): void {
    combineLatest([this.context$, this.retry$.pipe(startWith(undefined))])
      .pipe(
        switchMap(([context]) => {
          const wishes$ =
            context.mode === 'host'
              ? this.wishService.listForHost(context.id)
              : this.wishService.listForGuest(context.id);

          return wishes$.pipe(
            map((wishes): WishesState => ({
              status: 'ready',
              wishes,
            })),

            startWith<WishesState>({
              status: 'loading',
            }),

            catchError((error: HttpErrorResponse) => {
              if (error.status === 401) {
                this.accessExpired.emit();

                return of<WishesState>({
                  status: 'unauthorized',
                });
              }

              return of<WishesState>({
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

  getImageUrl(wishId: string): string {
    return this.mode() === 'host'
      ? this.wishService.getHostImageUrl(this.contextId(), wishId)
      : this.wishService.getGuestImageUrl(this.contextId(), wishId);
  }
}
