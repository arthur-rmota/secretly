import { Component, computed, input, signal } from '@angular/core';

import { EventSummary } from '../../models/event.model';

import {
  formatEventStatus,
  formatEventDate,
  formatEventBudget,
} from '../../utils/event-display';

@Component({
  selector: 'app-event-card',
  templateUrl: './event-card.html',
  styleUrl: './event-card.scss',
})
export class EventCard {
  readonly event = input.required<EventSummary>();

  private readonly failedCover = signal<string | null>(null);

  readonly statusLabel = computed(
    () => formatEventStatus(this.event().status),
  );

  readonly exchangeDateLabel = computed(
    () => formatEventDate(this.event().exchangeDate),
  );

  readonly budgetLabel = computed(
    () => formatEventBudget(this.event()),
  );

  readonly coverUrl = computed(() => {
    const url = this.event().coverUrl;

    return url && url !== this.failedCover()
      ? url
      : null;
  });

  onCoverError(url: string): void {
    this.failedCover.set(url);
  }
}