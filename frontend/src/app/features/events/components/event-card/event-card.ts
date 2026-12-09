import {
  Component,
  computed,
  input,
  signal,
} from '@angular/core';

import {
  EventStatus,
  EventSummary,
} from '../../models/event.model';

@Component({
  selector: 'app-event-card',
  templateUrl: './event-card.html',
  styleUrl: './event-card.scss',
})
export class EventCard {
  readonly event = input.required<EventSummary>();

  private readonly failedCover = signal<string | null>(null);

  private readonly currencyFormatter = new Intl.NumberFormat(
    'pt-BR',
    {
      style: 'currency',
      currency: 'BRL',
    },
  );

  private readonly dateFormatter = new Intl.DateTimeFormat(
    'pt-BR',
    {
      day: 'numeric',
      month: 'long',
      year: 'numeric',
      timeZone: 'UTC',
    },
  );

  private readonly statusLabels: Record<EventStatus, string> = {
    OPEN: 'Inscrições abertas',
    REGISTRATION_CLOSED: 'Inscrições encerradas',
    DRAWN: 'Sorteio realizado',
    CLOSED: 'Evento encerrado',
  };

  readonly statusLabel = computed(
    () => this.statusLabels[this.event().status],
  );

  readonly coverUrl = computed(() => {
    const url = this.event().coverUrl;

    return url && url !== this.failedCover()
      ? url
      : null;
  });

  readonly exchangeDateLabel = computed(() => {
    const date = this.event().exchangeDate;

    if (!date) {
      return 'Data a definir';
    }

    return this.dateFormatter.format(
      new Date(`${date}T00:00:00Z`),
    );
  });

  readonly budgetLabel = computed(() => {
    const event = this.event();

    const min = event.budgetMin;
    const max = event.budgetMax;

    switch (event.budgetMode) {
      case 'MINIMUM':
        return `A partir de ${this.formatMoney(min)}`;

      case 'MAXIMUM':
        return `Até ${this.formatMoney(max)}`;

      case 'RANGE':
        return `${this.formatMoney(min)} a ${this.formatMoney(max)}`;

      default:
        return 'Sem limite de valor';
    }
  });

  onCoverError(url: string): void {
    this.failedCover.set(url);
  }

  private formatMoney(value: number | null): string {
    return value === null
      ? 'A definir'
      : this.currencyFormatter.format(value);
  }
}