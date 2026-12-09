import { TestBed } from '@angular/core/testing';

import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';

import { of } from 'rxjs';
import { vi } from 'vitest';

import { EventEdit } from './event-edit';
import { EventService } from '../../services/event.service';
import { EventSummary } from '../../models/event.model';
import { AuthService } from '../../../auth/services/auth.service';

describe('EventEdit', () => {
  const event: EventSummary = {
    id: 'event-123',
    name: 'Amigo secreto',
    description: 'Evento de teste',
    exchangeDate: null,
    coverUrl: '/api/events/event-123/cover',
    budgetMode: 'MINIMUM',
    budgetMin: 100,
    budgetMax: null,
    status: 'OPEN',
    createdAt: '2026-12-08T12:00:00Z',
  };

  const serviceMock = {
    getDetails: vi.fn(),
    update: vi.fn(),
  };

  beforeEach(async () => {
    serviceMock.getDetails.mockReset();
    serviceMock.update.mockReset();

    serviceMock.getDetails.mockReturnValue(of(event));
    serviceMock.update.mockReturnValue(of(event));

    await TestBed.configureTestingModule({
      imports: [EventEdit],
      providers: [
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: {
            paramMap: of(convertToParamMap({ id: event.id })),
          },
        },
        {
          provide: EventService,
          useValue: serviceMock,
        },
        {
          provide: AuthService,
          useValue: { clearSession: vi.fn() },
        },
      ],
    }).compileComponents();
  });

  function createComponent() {
    const fixture = TestBed.createComponent(EventEdit);
    fixture.detectChanges();
    return fixture.componentInstance;
  }

  it('should populate form with event information', () => {
    const component = createComponent();

    expect(component.form.controls.name.value).toBe(event.name);

    expect(component.form.controls.budgetMin.value).toBe(100);

    expect(component.coverPreview()).toBe(event.coverUrl);
  });

  it('should lock budget after draw', () => {
    serviceMock.getDetails.mockReturnValue(of({ ...event, status: 'DRAWN' }));

    const component = createComponent();

    expect(component.form.controls.budgetMode.disabled).toBe(true);

    expect(component.form.controls.budgetMin.disabled).toBe(true);

    expect(component.form.controls.name.enabled).toBe(true);
  });

  it('should prevent editing closed events', () => {
    serviceMock.getDetails.mockReturnValue(of({ ...event, status: 'CLOSED' }));

    const component = createComponent();

    component.submit();

    expect(serviceMock.update).not.toHaveBeenCalled();
  });

  it('should save event and return to details', () => {
    const router = TestBed.inject(Router);

    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    const component = createComponent();

    component.form.controls.name.setValue('Novo nome');

    component.submit();

    expect(serviceMock.update).toHaveBeenCalledWith(
      event.id,
      expect.objectContaining({ name: 'Novo nome' }),
      'KEEP',
      null,
    );

    expect(navigate).toHaveBeenCalledWith(['/eventos', event.id], { replaceUrl: true });
  });
});
