import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { ParticipantService } from '../../../participant/services/participant.service';
import { PublicInvite } from './public-invite';
import { EventService } from '../../services/event.service';
import { PublicInviteResponse } from '../../models/event.model';

describe('PublicInvite', () => {
  const invite: PublicInviteResponse = {
    name: 'Amigo secreto da família',
    description: 'Confraternização',
    exchangeDate: null,
    coverUrl: null,
    budgetMode: 'NONE',
    budgetMin: null,
    budgetMax: null,
    acceptingParticipants: true,
  };

  const eventServiceMock = {
    getPublicInvite: vi.fn(),
  };

  const participantServiceMock = {
    join: vi.fn(),
    getGuestSession: vi.fn(),
  };
  beforeEach(async () => {
    eventServiceMock.getPublicInvite.mockReset();
    eventServiceMock.getPublicInvite.mockReturnValue(of(invite));

    participantServiceMock.join.mockReset();

    participantServiceMock.getGuestSession.mockReset();
    participantServiceMock.getGuestSession.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401 })),
    );

    await TestBed.configureTestingModule({
      imports: [PublicInvite],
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
          provide: EventService,
          useValue: eventServiceMock,
        },
        {
          provide: ParticipantService,
          useValue: participantServiceMock,
        },
      ],
    }).compileComponents();
  });

  function createComponent() {
    const fixture = TestBed.createComponent(PublicInvite);

    fixture.detectChanges();

    return fixture;
  }

  it('should display a valid invite', () => {
    const fixture = createComponent();

    expect(eventServiceMock.getPublicInvite).toHaveBeenCalledWith('invite-123');

    expect(fixture.nativeElement.textContent).toContain(invite.name);

    expect(fixture.nativeElement.textContent).toContain('Inscrições abertas');
  });

  it('should display closed registration notice', () => {
    eventServiceMock.getPublicInvite.mockReturnValue(
      of({
        ...invite,
        acceptingParticipants: false,
      }),
    );

    const fixture = createComponent();

    expect(fixture.nativeElement.textContent).toContain('Inscrições encerradas');

    expect(fixture.nativeElement.textContent).not.toContain('Participar do evento');
  });

  it('should display not found for invalid invite', () => {
    eventServiceMock.getPublicInvite.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 404 })),
    );

    const fixture = createComponent();

    expect(fixture.componentInstance.state()).toEqual({
      status: 'not-found',
    });

    expect(fixture.nativeElement.textContent).toContain('Convite não encontrado');
  });
  it('should join through the participation form', () => {
    const participant = {
      participantId: 'participant-123',
      name: 'Arthur',
      eventName: invite.name,
      accessToken: 'test-token',
    };

    participantServiceMock.join.mockReturnValue(of(participant));

    const fixture = createComponent();

    fixture.componentInstance.nameControl.setValue('Arthur');

    const form = fixture.nativeElement.querySelector('.join-form') as HTMLFormElement;

    const event = new Event('submit', {
      bubbles: true,
      cancelable: true,
    });

    form.dispatchEvent(event);

    fixture.detectChanges();

    expect(event.defaultPrevented).toBe(true);

    expect(participantServiceMock.join).toHaveBeenCalledWith('invite-123', {
      name: 'Arthur',
    });

    expect(fixture.componentInstance.joinResult()).toEqual(participant);

    expect(fixture.nativeElement.textContent).toContain('Você está dentro!');

    expect(fixture.componentInstance.accessUrl()).toBe(
      `${window.location.origin}/acesso/test-token`,
    );
  });

  it('should reject blank names', () => {
    const fixture = createComponent();

    fixture.componentInstance.nameControl.setValue('   ');

    fixture.componentInstance.joinEvent();

    fixture.detectChanges();

    expect(participantServiceMock.join).not.toHaveBeenCalled();

    expect(fixture.nativeElement.textContent).toContain('Informe um nome válido.');
  });

  it('should handle registration closing before joining', () => {
    participantServiceMock.join.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 409 })),
    );

    const fixture = createComponent();

    fixture.componentInstance.nameControl.setValue('Arthur');

    fixture.componentInstance.joinEvent();

    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Inscrições encerradas');

    expect(fixture.componentInstance.joinResult()).toBeNull();
  });

  it('should recognize an existing guest session', () => {
    participantServiceMock.getGuestSession.mockReturnValue(
      of({
        participantId: 'participant-123',
        name: 'Arthur',
        inviteCode: 'invite-123',
        eventName: invite.name,
        eventStatus: 'OPEN',
      }),
    );

    const fixture = createComponent();

    expect(fixture.nativeElement.textContent).toContain('Que bom ter você de volta!');

    expect(fixture.nativeElement.querySelector('.join-form')).toBeNull();

    fixture.componentInstance.joinEvent();

    expect(participantServiceMock.join).not.toHaveBeenCalled();
  });
});
