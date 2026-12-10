import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';

import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';

import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { WishService } from '../../../wish/services/wish.service';
import { GuestDashboard } from './guest-dashboard';
import { ParticipantService } from '../../services/participant.service';
import { EventService } from '../../../events/services/event.service';

describe('GuestDashboard', () => {
  const guest = {
    participantId: 'participant-123',
    name: 'Arthur',
    inviteCode: 'invite-123',
    eventName: 'Amigo secreto',
    eventStatus: 'OPEN',
  };

  const invite = {
    name: 'Amigo secreto',
    description: null,
    exchangeDate: null,
    coverUrl: null,
    budgetMode: 'NONE',
    budgetMin: null,
    budgetMax: null,
    acceptingParticipants: true,
  };

  const participantServiceMock = {
    getGuestSession: vi.fn(),
  };

  const eventServiceMock = {
    getPublicInvite: vi.fn(),
  };

  beforeEach(async () => {
    participantServiceMock.getGuestSession.mockReset();
    eventServiceMock.getPublicInvite.mockReset();

    participantServiceMock.getGuestSession.mockReturnValue(of(guest));

    eventServiceMock.getPublicInvite.mockReturnValue(of(invite));

    await TestBed.configureTestingModule({
      imports: [GuestDashboard],
      providers: [
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: {
            paramMap: of(
              convertToParamMap({
                inviteCode: 'invite-123',
              }),
            ),
          },
        },
        {
          provide: ParticipantService,
          useValue: participantServiceMock,
        },
        {
          provide: EventService,
          useValue: eventServiceMock,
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
  });

  function createComponent() {
    const fixture = TestBed.createComponent(GuestDashboard);

    fixture.detectChanges();

    return fixture;
  }

  it('should display the authenticated guest dashboard', () => {
    const fixture = createComponent();

    expect(participantServiceMock.getGuestSession).toHaveBeenCalledWith('invite-123');

    expect(eventServiceMock.getPublicInvite).toHaveBeenCalledWith('invite-123');

    expect(fixture.nativeElement.textContent).toContain('Olá, Arthur!');

    expect(fixture.nativeElement.textContent).toContain('Amigo secreto');

    expect(fixture.nativeElement.textContent).toContain('Aguardando sorteio');
  });

  it('should reject access without a valid guest session', () => {
    participantServiceMock.getGuestSession.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401 })),
    );

    const fixture = createComponent();

    expect(fixture.nativeElement.textContent).toContain('Acesso não identificado');

    expect(eventServiceMock.getPublicInvite).not.toHaveBeenCalled();

    expect(fixture.nativeElement.querySelector('.invite-panel')).toBeNull();
  });

  it('should allow retry after a server error', () => {
    participantServiceMock.getGuestSession.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );

    const fixture = createComponent();

    expect(fixture.nativeElement.textContent).toContain('Algo deu errado');

    participantServiceMock.getGuestSession.mockReturnValue(of(guest));

    fixture.componentInstance.retry();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Olá, Arthur!');
  });
});
