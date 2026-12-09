import { EventStatus, EventSummary } from '../models/event.model';

const currencyFormatter = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
});

const dateFormatter = new Intl.DateTimeFormat('pt-BR', {
  day: 'numeric',
  month: 'long',
  year: 'numeric',
  timeZone: 'UTC',
});

const statusLabels: Record<EventStatus, string> = {
  OPEN: 'Inscrições abertas',
  REGISTRATION_CLOSED: 'Inscrições encerradas',
  DRAWN: 'Sorteio realizado',
  CLOSED: 'Evento encerrado',
};

export function formatEventStatus(status: EventStatus): string {
  return statusLabels[status];
}

export function formatEventDate(date: string | null): string {
  if (!date) return 'Data a definir';

  return dateFormatter.format(new Date(`${date}T00:00:00Z`));
}

function formatMoney(value: number | null): string {
  return value === null ? 'A definir' : currencyFormatter.format(value);
}

export function formatEventBudget(
  event: Pick<EventSummary, 'budgetMode' | 'budgetMin' | 'budgetMax'>,
): string {
  switch (event.budgetMode) {
    case 'MINIMUM':
      return `A partir de ${formatMoney(event.budgetMin)}`;

    case 'MAXIMUM':
      return `Até ${formatMoney(event.budgetMax)}`;

    case 'RANGE':
      return `${formatMoney(event.budgetMin)} a ${formatMoney(event.budgetMax)}`;

    default:
      return 'Sem limite de valor';
  }
}
