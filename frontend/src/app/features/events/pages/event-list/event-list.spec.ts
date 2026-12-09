import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { Router, provideRouter } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { signal } from '@angular/core';
import { EventList } from './event-list';
import { AuthService } from '../../../auth/services/auth.service';
import { EventService } from '../../services/event.service';
import { EventSummary } from '../../models/event.model';

describe('EventList', () => {
  let fixture: ComponentFixture<EventList>;
  let component: EventList;

  const authServiceMock = {
    logout: vi.fn(),
    clearSession: vi.fn(),
    currentUser: signal(null),
  };

  const eventServiceMock = {
    listMyEvents: vi.fn(),
  };

  const routerMock = {
    navigateByUrl: vi.fn(),
  };

  const event: EventSummary = {
    id: 'event-123',
    name: 'Amigo secreto da família',
    description: null,
    exchangeDate: '2026-12-25',
    coverUrl: null,
    budgetMode: 'RANGE',
    budgetMin: 50,
    budgetMax: 100,
    status: 'OPEN',
    createdAt: '2026-12-08T12:00:00Z',
  };

  beforeEach(async () => {
    authServiceMock.clearSession.mockReset();
    eventServiceMock.listMyEvents.mockReset();
    eventServiceMock.listMyEvents.mockReturnValue(of([]));
    authServiceMock.logout.mockReset();
    routerMock.navigateByUrl.mockReset();
    routerMock.navigateByUrl.mockResolvedValue(true);

    await TestBed.configureTestingModule({
      imports: [EventList],
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: authServiceMock,
        },
        {
          provide: EventService,
          useValue: eventServiceMock,
        },
      ],
    }).compileComponents();

    const router = TestBed.inject(Router);

    vi.spyOn(router, 'navigateByUrl').mockImplementation(routerMock.navigateByUrl);

    fixture = TestBed.createComponent(EventList);
    component = fixture.componentInstance;

    fixture.detectChanges();
  });

  it('should create the component', () => {
    expect(component).toBeTruthy();
  });

  it('should logout and redirect to login', () => {
    authServiceMock.logout.mockReturnValue(of(undefined));

    component.logout();

    expect(authServiceMock.logout).toHaveBeenCalledOnce();

    expect(routerMock.navigateByUrl).toHaveBeenCalledWith('/login', { replaceUrl: true });

    expect(component.loggingOut()).toBe(false);
  });

  it('should redirect when session is already expired', () => {
    authServiceMock.logout.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 401,
          }),
      ),
    );

    component.logout();

    expect(routerMock.navigateByUrl).toHaveBeenCalledWith('/login', { replaceUrl: true });

    expect(component.loggingOut()).toBe(false);
  });

  it('should display error when logout fails', () => {
    authServiceMock.logout.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 500,
          }),
      ),
    );

    component.logout();

    expect(component.errorMessage()).toBe('Não foi possível sair. Tente novamente.');

    expect(routerMock.navigateByUrl).not.toHaveBeenCalled();
    expect(component.loggingOut()).toBe(false);
  });

  it('should prevent duplicate logout requests', () => {
    const response = new Subject<void>();

    authServiceMock.logout.mockReturnValue(response);

    component.logout();
    component.logout();

    expect(component.loggingOut()).toBe(true);
    expect(authServiceMock.logout).toHaveBeenCalledOnce();

    response.next();
    response.complete();

    expect(component.loggingOut()).toBe(false);
  });

  it('should load events on initialization and display empty state', () => {
    expect(eventServiceMock.listMyEvents).toHaveBeenCalledOnce();

    expect(component.events()).toEqual([]);
    expect(component.loading()).toBe(false);

    expect(fixture.nativeElement.querySelector('.empty-state')).not.toBeNull();
  });

  it('should display events returned by the API', () => {
    const secondEvent: EventSummary = {
      ...event,
      id: 'event-456',
      name: 'Amigo secreto dos amigos',
    };

    eventServiceMock.listMyEvents.mockReturnValue(of([event, secondEvent]));

    component.loadEvents();
    fixture.detectChanges();

    expect(component.events()).toEqual([event, secondEvent]);

    const cards = fixture.nativeElement.querySelectorAll('app-event-card');

    expect(cards.length).toBe(2);

    expect(cards[0].textContent).toContain(event.name);

    expect(cards[1].textContent).toContain(secondEvent.name);
  });
  it('should display loading state and prevent duplicate requests', () => {
    const response = new Subject<EventSummary[]>();

    eventServiceMock.listMyEvents.mockClear();
    eventServiceMock.listMyEvents.mockReturnValue(response);

    component.loadEvents();
    component.loadEvents();

    fixture.detectChanges();

    expect(component.loading()).toBe(true);

    expect(eventServiceMock.listMyEvents).toHaveBeenCalledOnce();

    expect(fixture.nativeElement.querySelector('.loading-state')).not.toBeNull();

    response.next([event]);
    response.complete();

    fixture.detectChanges();

    expect(component.loading()).toBe(false);
    expect(component.events()).toEqual([event]);
  });
  it('should display listing error and allow retry', () => {
    eventServiceMock.listMyEvents.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );

    component.loadEvents();
    fixture.detectChanges();

    expect(component.loading()).toBe(false);
    expect(component.listError()).not.toBe('');

    expect(fixture.nativeElement.querySelector('.list-error-state')).not.toBeNull();

    eventServiceMock.listMyEvents.mockReturnValue(of([event]));

    const retryButton = fixture.nativeElement.querySelector('.retry-button') as HTMLButtonElement;

    retryButton.click();

    fixture.detectChanges();

    expect(component.listError()).toBe('');
    expect(component.events()).toEqual([event]);
  });
  it('should clear session and redirect when listing returns 401', () => {
    eventServiceMock.listMyEvents.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401 })),
    );

    component.loadEvents();

    expect(authServiceMock.clearSession).toHaveBeenCalledOnce();

    expect(routerMock.navigateByUrl).toHaveBeenCalledWith('/login', { replaceUrl: true });

    expect(component.events()).toEqual([]);
    expect(component.loading()).toBe(false);
  });
  it('should unsubscribe from listing when component is destroyed', () => {
    const response = new Subject<EventSummary[]>();

    eventServiceMock.listMyEvents.mockReturnValue(response);

    component.loadEvents();

    expect(response.observed).toBe(true);

    fixture.destroy();

    expect(response.observed).toBe(false);
  });
  it('should provide navigation to event details', () => {
    eventServiceMock.listMyEvents.mockReturnValue(of([event]));

    component.loadEvents();
    fixture.detectChanges();

    const link = fixture.nativeElement.querySelector('.event-link') as HTMLAnchorElement;

    expect(link.getAttribute('href')).toBe(`/eventos/${event.id}`);
  });
});
