import { AbstractControl, FormControl, NonNullableFormBuilder, Validators } from '@angular/forms';

import { BudgetMode, CreateEventRequest, EventSummary } from '../models/event.model';

export function getToday(): string {
  return new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'America/Sao_Paulo',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(new Date());
}

export function createEventForm(fb: NonNullableFormBuilder, today: string, initial?: EventSummary) {
  return fb.group(
    {
      name: [
        initial?.name ?? '',
        [Validators.required, Validators.maxLength(120), Validators.pattern(/\S/)],
      ],

      description: [initial?.description ?? '', Validators.maxLength(1000)],

      exchangeDate: [
        initial?.exchangeDate ?? '',
        [
          (control: AbstractControl) => {
            const value = control.value;

            if (value && value !== initial?.exchangeDate && value < today) {
              return { pastDate: true };
            }

            return null;
          },
        ],
      ],

      budgetMode: fb.control<BudgetMode | ''>(initial?.budgetMode ?? '', Validators.required),

      budgetMin: new FormControl<number | null>(initial?.budgetMin ?? null),

      budgetMax: new FormControl<number | null>(initial?.budgetMax ?? null),
    },
    {
      validators: validateBudget,
    },
  );
}

function validateBudget(group: AbstractControl) {
  const mode = group.get('budgetMode')?.value;
  const min = group.get('budgetMin')?.value;
  const max = group.get('budgetMax')?.value;

  if ((mode === 'MINIMUM' || mode === 'RANGE') && !validAmount(min)) {
    return { invalidMinimum: true };
  }

  if ((mode === 'MAXIMUM' || mode === 'RANGE') && !validAmount(max)) {
    return { invalidMaximum: true };
  }

  if (mode === 'RANGE' && max < min) {
    return { invalidRange: true };
  }

  return null;
}

function validAmount(value: unknown): boolean {
  return (
    typeof value === 'number' &&
    Number.isFinite(value) &&
    value >= 0 &&
    value <= 9999999999.99 &&
    /^\d+(\.\d{1,2})?$/.test(String(value))
  );
}

export type EventFormGroup = ReturnType<typeof createEventForm>;

export function buildEventRequest(form: EventFormGroup): CreateEventRequest | null {
  const values = form.getRawValue();

  if (!values.budgetMode) {
    return null;
  }

  return {
    name: values.name.trim(),
    description: values.description.trim() || null,
    exchangeDate: values.exchangeDate || null,
    budgetMode: values.budgetMode,

    budgetMin:
      values.budgetMode === 'MINIMUM' || values.budgetMode === 'RANGE' ? values.budgetMin : null,

    budgetMax:
      values.budgetMode === 'MAXIMUM' || values.budgetMode === 'RANGE' ? values.budgetMax : null,
  };
}
