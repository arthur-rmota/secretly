import { Component, input, output } from '@angular/core';
import { ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { EventFormGroup } from '../../utils/event-form';

@Component({
  selector: 'app-event-form-fields',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './event-form-fields.html',
  styleUrl: './event-form-fields.scss',
})
export class EventFormFields {
  readonly eventForm = input.required<EventFormGroup>();

  readonly minimumDate = input<string | null>(null);
  readonly editing = input(false);
  readonly budgetLocked = input(false);

  readonly coverPreview = input<string | null>(null);
  readonly coverError = input('');
  readonly errorMessage = input('');
  readonly submitting = input(false);

  readonly cancelLink = input('/eventos');

  readonly formSubmitted = output<void>();
  readonly budgetModeChanged = output<void>();
  readonly coverSelected = output<Event>();
  readonly coverRemoved = output<void>();

  get form(): EventFormGroup {
    return this.eventForm();
  }

  get showMinimum(): boolean {
    const mode = this.form.controls.budgetMode.value;

    return mode === 'MINIMUM' || mode === 'RANGE';
  }

  get showMaximum(): boolean {
    const mode = this.form.controls.budgetMode.value;

    return mode === 'MAXIMUM' || mode === 'RANGE';
  }
}
