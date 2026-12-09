import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { HttpErrorResponse } from '@angular/common/http';
import { ParticipantList } from './participant-list';
import { ParticipantService } from '../../services/participant.service';
import { AuthService } from '../../../auth/services/auth.service';

describe('ParticipantList', () => {
  const participantServiceMock = {
    listByEvent: vi.fn(),
  };

  const authServiceMock = {
    clearSession: vi.fn(),
  };

  beforeEach(async () => {
    participantServiceMock.listByEvent.mockReset();

    authServiceMock.clearSession.mockReset();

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
      imports: [ParticipantList],
      providers: [
        provideRouter([]),
        {
          provide: ParticipantService,
          useValue: participantServiceMock,
        },
        {
          provide: AuthService,
          useValue: authServiceMock,
        },
      ],
    }).compileComponents();
  });

  it('should create and load participants', async () => {
    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');

    fixture.detectChanges();

    await fixture.whenStable();

    fixture.detectChanges();

    expect(fixture.componentInstance).toBeTruthy();

    expect(participantServiceMock.listByEvent).toHaveBeenCalledWith('event-123');

    expect(fixture.nativeElement.textContent).toContain('Arthur');
  });
  it('should refresh the participant list', async () => {
    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');
    fixture.detectChanges();

    await fixture.whenStable();

    participantServiceMock.listByEvent.mockReturnValue(
      of([
        {
          id: 'participant-123',
          name: 'Arthur',
          host: true,
        },
        {
          id: 'participant-456',
          name: 'João',
          host: false,
        },
      ]),
    );

    fixture.componentInstance.retry();

    await fixture.whenStable();
    fixture.detectChanges();

    expect(participantServiceMock.listByEvent).toHaveBeenCalledTimes(2);

    expect(fixture.nativeElement.textContent).toContain('João');
  });

  it('should display an error when loading fails', async () => {
    participantServiceMock.listByEvent.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );

    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');
    fixture.detectChanges();

    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain(
      'Não foi possível carregar os participantes.',
    );
  });

  it('should redirect to login when the session expires', async () => {
    const router = TestBed.inject(Router);

    const navigate = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    participantServiceMock.listByEvent.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401 })),
    );

    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');
    fixture.detectChanges();

    await fixture.whenStable();
    fixture.detectChanges();

    expect(authServiceMock.clearSession).toHaveBeenCalledOnce();

    expect(navigate).toHaveBeenCalledWith('/login', { replaceUrl: true });
  });
});
