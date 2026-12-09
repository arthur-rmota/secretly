import { Component, input, output } from '@angular/core';

@Component({
  selector: 'app-event-preview',
  templateUrl: './event-preview.html',
  styleUrl: './event-preview.scss',
})
export class EventPreview {
  readonly name = input.required<string>();
  readonly description = input.required<string>();
  readonly exchangeDate = input.required<string>();
  readonly budget = input.required<string>();
  readonly cover = input<string | null>(null);

  readonly expanded = input(false);
  readonly editing = input(false);

  readonly togglePreview = output<void>();
}
