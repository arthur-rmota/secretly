import {
  Component,
  DestroyRef,
  inject,
  input,
  OnInit,
  signal,
} from '@angular/core';

import { HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { EventService } from '../../services/event.service';
import { AuthService } from '../../../auth/services/auth.service';

@Component({
  selector: 'app-event-invite',
  templateUrl: './event-invite.html',
  styleUrl: './event-invite.scss',
})
export class EventInvite implements OnInit {
  private readonly eventService = inject(EventService);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  readonly eventId = input.required<string>();

  readonly loading = signal(true);
  readonly errorMessage = signal('');
  readonly feedback = signal('');
  readonly inviteUrl = signal('');
  readonly acceptingParticipants = signal(false);

  readonly canShare =
    typeof navigator !== 'undefined' &&
    typeof navigator.share === 'function';

  ngOnInit(): void {
    this.loadInvite();
  }

  loadInvite(): void {
    this.loading.set(true);
    this.errorMessage.set('');
    this.feedback.set('');
    this.inviteUrl.set('');
    this.acceptingParticipants.set(false);

    this.eventService
      .getInvite(this.eventId())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (invite) => {
          this.acceptingParticipants.set(
            invite.acceptingParticipants,
          );

          this.inviteUrl.set(
            `${window.location.origin}/convite/${invite.inviteCode}`,
          );

          this.loading.set(false);
        },

        error: (error: HttpErrorResponse) => {
          this.loading.set(false);

          if (error.status === 401) {
            this.authService.clearSession();

            void this.router.navigateByUrl('/login', {
              replaceUrl: true,
            });

            return;
          }

          this.errorMessage.set(
            'Não foi possível carregar o convite.',
          );
        },
      });
  }

  async copyInvite(): Promise<void> {
    if (!this.inviteUrl() || !this.acceptingParticipants()) {
      return;
    }

    try {
      await navigator.clipboard.writeText(this.inviteUrl());

      this.feedback.set('Link copiado!');
    } catch {
      this.feedback.set(
        'Não foi possível copiar. Selecione o link manualmente.',
      );
    }
  }

  async shareInvite(): Promise<void> {
    if (!this.inviteUrl() || !this.acceptingParticipants()) {
      return;
    }

    if (!this.canShare) {
      await this.copyInvite();
      return;
    }

    try {
      await navigator.share({
        title: 'Você recebeu um convite!',
        text: 'Participe do nosso amigo secreto no Secretly.',
        url: this.inviteUrl(),
      });
    } catch (error) {
      if (error instanceof DOMException && error.name === 'AbortError') {
        return;
      }

      this.feedback.set(
        'Não foi possível compartilhar. Tente copiar o link.',
      );
    }
  }
}