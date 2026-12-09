import { ComponentFixture, TestBed } from '@angular/core/testing';

import { EventCard } from './event-card';

import {
  EventSummary,
  EventStatus,
  BudgetMode,
} from '../../models/event.model';

describe('EventCard', () => {
  let fixture: ComponentFixture<EventCard>;
  let component: EventCard;

  const event: EventSummary = {
    id: 'event-123',
    name: 'Amigo secreto da família',
    description: null,
    exchangeDate: null,
    coverUrl: null,
    budgetMode: 'NONE',
    budgetMin: null,
    budgetMax: null,
    status: 'OPEN',
    createdAt: '2026-12-08T12:00:00Z',
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [EventCard],
    }).compileComponents();

    fixture = TestBed.createComponent(EventCard);
    component = fixture.componentInstance;

    setEvent({});
  });

  function setEvent(overrides: Partial<EventSummary>): void {
    fixture.componentRef.setInput('event', {
      ...event,
      ...overrides,
    });

    fixture.detectChanges();
  }

  const statuses: [EventStatus, string][] = [
    ['OPEN', 'Inscrições abertas'],
    ['REGISTRATION_CLOSED', 'Inscrições encerradas'],
    ['DRAWN', 'Sorteio realizado'],
    ['CLOSED', 'Evento encerrado'],
  ];

  it.each(statuses)(
    'should format status %s correctly',
    (status, label) => {
      setEvent({ status });

      expect(component.statusLabel()).toBe(label);
      expect(fixture.nativeElement.textContent).toContain(label);
    },
  );

  const budgets: [
    BudgetMode,
    number | null,
    number | null,
    string,
  ][] = [
    ['NONE', null, null, 'Sem limite de valor'],
    ['MINIMUM', 50, null, 'A partir de R$ 50,00'],
    ['MAXIMUM', null, 100, 'Até R$ 100,00'],
    ['RANGE', 50, 100, 'R$ 50,00 a R$ 100,00'],
  ];

  it.each(budgets)(
    'should format budget mode %s correctly',
    (budgetMode, budgetMin, budgetMax, label) => {
      setEvent({
        budgetMode,
        budgetMin,
        budgetMax,
      });

      expect(
        component.budgetLabel().replace(/\s+/g, ' '),
      ).toBe(label);
    },
  );

  it('should display exchange date correctly', () => {
    setEvent({ exchangeDate: '2026-12-25' });

    expect(component.exchangeDateLabel()).toBe(
      '25 de dezembro de 2026',
    );
  });

  it('should display fallback when date is missing', () => {
    expect(component.exchangeDateLabel()).toBe(
      'Data a definir',
    );
  });

  it('should display default cover when image is missing', () => {
    expect(
      fixture.nativeElement.querySelector('.default-cover'),
    ).not.toBeNull();

    expect(
      fixture.nativeElement.querySelector('img'),
    ).toBeNull();
  });

  it('should display custom cover and fallback on image error', () => {
    const coverUrl = '/api/events/event-123/cover';

    setEvent({ coverUrl });

    const image = fixture.nativeElement.querySelector(
      'img',
    ) as HTMLImageElement;

    expect(image).not.toBeNull();
    expect(image.getAttribute('src')).toBe(coverUrl);

    image.dispatchEvent(new Event('error'));

    fixture.detectChanges();

    expect(component.coverUrl()).toBeNull();

    expect(
      fixture.nativeElement.querySelector('.default-cover'),
    ).not.toBeNull();
  });
});