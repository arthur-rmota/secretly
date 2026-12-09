import { Component, inject, signal, DestroyRef, OnInit } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { EventCard } from '../../components/event-card/event-card';
import { EventSummary } from '../../models/event.model';
import { AuthService } from '../../../auth/services/auth.service';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EventService } from '../../services/event.service';

@Component({
  selector: 'app-event-list',
  templateUrl: './event-list.html',
  imports: [RouterLink, EventCard],
  styleUrl: './event-list.scss',
})
export class EventList implements OnInit {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  readonly loggingOut = signal(false);
  readonly errorMessage = signal('');
  readonly currentUser = this.authService.currentUser;
  private readonly eventService = inject(EventService);
  private readonly destroyRef = inject(DestroyRef);

  readonly loading = signal(false);
  readonly listError = signal('');

  logout(): void {
    if (this.loggingOut()) return;

    this.errorMessage.set('');
    this.loggingOut.set(true);

    this.authService
      .logout()
      .pipe(finalize(() => this.loggingOut.set(false)))
      .subscribe({
        next: () => this.redirectToLogin(),
        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            this.redirectToLogin();
            return;
          }

          this.errorMessage.set('Não foi possível sair. Tente novamente.');
        },
      });
  }

  private redirectToLogin(): void {
    void this.router.navigateByUrl('/login', {
      replaceUrl: true,
    });
  }

  readonly events = signal<EventSummary[]>([]);

  get firstName(): string {
    const name = this.currentUser()?.name.trim();

    return name?.split(/\s+/)[0] || '';
  }

  ngOnInit(): void {
    this.loadEvents();
  }

  loadEvents(): void {
    if (this.loading() || this.loggingOut()) return;

    this.loading.set(true);
    this.listError.set('');
    this.events.set([]);

    this.eventService
      .listMyEvents()
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.loading.set(false)),
      )
      .subscribe({
        next: (events) => {
          this.events.set(events);
        },
        error: (error: HttpErrorResponse) => {
          if (error.status === 401) {
            this.authService.clearSession();
            this.redirectToLogin();
            return;
          }

          this.listError.set('Não foi possível carregar seus eventos. Tente novamente.');
        },
      });
  }
}
