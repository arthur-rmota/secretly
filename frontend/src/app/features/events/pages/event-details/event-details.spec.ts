import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { ParticipantService } from '../../../participant/services/participant.service';
import { BehaviorSubject, of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { EventDetails } from './event-details';
import { EventService } from '../../services/event.service';
import { EventSummary } from '../../models/event.model';
import { AuthService } from '../../../auth/services/auth.service';
import { WishService } from '../../../wish/services/wish.service';

describe('EventDetails', () => {
  const event: EventSummary = {
    id: 'event-123',
    name: 'Amigo secreto da família',
    description: 'Confraternização de Natal',
    exchangeDate: '2026-12-25',
    coverUrl: null,
    budgetMode: 'RANGE',
    budgetMin: 50,
    budgetMax: 100,
    status: 'OPEN',
    createdAt: '2026-12-08T12:00:00Z',
  };

  const eventServiceMock = {
    getDetails: vi.fn(),
    close: vi.fn(),
    getInvite: vi.fn(),
  };

  const authServiceMock = {
    clearSession: vi.fn(),
  };

  const participantServiceMock = {
    listByEvent: vi.fn(),
  };

  const params$ = new BehaviorSubject(convertToParamMap({ id: event.id }));

  beforeEach(async () => {
    eventServiceMock.getDetails.mockReset();
    eventServiceMock.close.mockReset();
    authServiceMock.clearSession.mockReset();

    params$.next(convertToParamMap({ id: event.id }));

    eventServiceMock.getDetails.mockReturnValue(of(event));

    participantServiceMock.listByEvent.mockReset();

    participantServiceMock.listByEvent.mockReturnValue(
      of([
        {
          id: 'participant-123',
          name: 'Arthur',
          host: true,
        },
      ]),
    );

    await TestBed.configureTestingModule({
      imports: [EventDetails],
      providers: [
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: { paramMap: params$ },
        },
        {
          provide: EventService,
          useValue: eventServiceMock,
        },
        {
          provide: AuthService,
          useValue: authServiceMock,
        },
        {
          provide: ParticipantService,
          useValue: participantServiceMock,
        },
        {
          provide: WishService,
          useValue: {
            createForHost: vi.fn(),
            createForGuest: vi.fn(),
            listForHost: vi.fn().mockReturnValue(of([])),
            listForGuest: vi.fn().mockReturnValue(of([])),
            getHostImageUrl: vi.fn(),
            getGuestImageUrl: vi.fn(),
          },
        },
      ],
    }).compileComponents();
    eventServiceMock.getInvite.mockReset();

    eventServiceMock.getInvite.mockReturnValue(
      of({
        inviteCode: 'invite-123',
        acceptingParticipants: true,
      }),
    );
  });

  function createComponent() {
    const fixture = TestBed.createComponent(EventDetails);

    fixture.detectChanges();

    return fixture;
  }

  it('should load and display event details', () => {
    const fixture = createComponent();

    expect(eventServiceMock.getDetails).toHaveBeenCalledWith(event.id);

    expect(fixture.componentInstance.state()).toEqual({
      status: 'ready',
      event,
    });

    expect(fixture.nativeElement.textContent).toContain(event.name);

    expect(fixture.nativeElement.textContent).toContain(event.description);
  });

  it('should display not found when event is inaccessible', () => {
    eventServiceMock.getDetails.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 404 })),
    );

    const fixture = createComponent();

    expect(fixture.componentInstance.state()).toEqual({
      status: 'not-found',
    });

    expect(fixture.nativeElement.textContent).toContain('Evento não encontrado');
  });

  it('should clear expired session and redirect to login', () => {
    const router = TestBed.inject(Router);

    const navigate = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    eventServiceMock.getDetails.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401 })),
    );

    const fixture = createComponent();

    expect(authServiceMock.clearSession).toHaveBeenCalledOnce();

    expect(navigate).toHaveBeenCalledWith('/login', { replaceUrl: true });

    expect(fixture.componentInstance.state()).toEqual({
      status: 'unauthorized',
    });
  });

  it('should allow retry after a server error', () => {
    eventServiceMock.getDetails.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );

    const fixture = createComponent();

    expect(fixture.componentInstance.state()).toEqual({
      status: 'error',
    });

    eventServiceMock.getDetails.mockReturnValue(of(event));

    fixture.componentInstance.retry();
    fixture.detectChanges();

    expect(fixture.componentInstance.state()).toEqual({
      status: 'ready',
      event,
    });
  });

  it('should reload details when route ID changes', () => {
    const fixture = createComponent();

    const anotherEvent: EventSummary = {
      ...event,
      id: 'event-456',
      name: 'Amigo secreto dos amigos',
    };

    eventServiceMock.getDetails.mockReturnValue(of(anotherEvent));

    params$.next(convertToParamMap({ id: anotherEvent.id }));

    fixture.detectChanges();

    expect(eventServiceMock.getDetails).toHaveBeenLastCalledWith(anotherEvent.id);

    expect(fixture.componentInstance.state()).toEqual({
      status: 'ready',
      event: anotherEvent,
    });
  });

  it('should close drawn event', () => {
    eventServiceMock.getDetails.mockReturnValue(of({ ...event, status: 'DRAWN' }));

    const closedEvent: EventSummary = {
      ...event,
      status: 'CLOSED',
    };

    eventServiceMock.close.mockReturnValue(of(closedEvent));

    const fixture = createComponent();

    fixture.componentInstance.closeEvent();

    expect(eventServiceMock.close).toHaveBeenCalledWith(event.id);

    expect(fixture.componentInstance.state()).toEqual({
      status: 'ready',
      event: closedEvent,
    });
  });

  it('should prevent closing event before draw', () => {
    const fixture = createComponent();

    fixture.componentInstance.closeEvent();

    expect(eventServiceMock.close).not.toHaveBeenCalled();
  });

  it('should preserve event when closing fails', () => {
    eventServiceMock.getDetails.mockReturnValue(of({ ...event, status: 'DRAWN' }));

    eventServiceMock.close.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );

    const fixture = createComponent();
    const component = fixture.componentInstance;

    component.closeEvent();

    expect(component.closing()).toBe(false);
    expect(component.closeError()).not.toBe('');

    expect(component.state()).toEqual({
      status: 'ready',
      event: { ...event, status: 'DRAWN' },
    });
  });
});
