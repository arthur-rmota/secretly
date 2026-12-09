import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { Router, provideRouter } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { signal } from '@angular/core';
import { EventList } from './event-list';
import { AuthService } from '../../../auth/services/auth.service';
import { EventService } from '../../services/event.service';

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
});
