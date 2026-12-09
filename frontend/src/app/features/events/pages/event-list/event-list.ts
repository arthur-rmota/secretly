import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { EventCard } from '../../components/event-card/event-card';
import { EventSummary } from '../../models/event.model';
import { AuthService } from '../../../auth/services/auth.service';

@Component({
  selector: 'app-event-list',
  templateUrl: './event-list.html',
  imports: [RouterLink, EventCard],
  styleUrl: './event-list.scss',
})
export class EventList {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  readonly loggingOut = signal(false);
  readonly errorMessage = signal('');
  readonly currentUser = this.authService.currentUser;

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
}
