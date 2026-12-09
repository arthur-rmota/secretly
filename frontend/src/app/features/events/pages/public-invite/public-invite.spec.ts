import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { ParticipantService } from '../../../participants/services/participant.service';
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

  beforeEach(async () => {
    eventServiceMock.getPublicInvite.mockReset();
    eventServiceMock.getPublicInvite.mockReturnValue(of(invite));

    await TestBed.configureTestingModule({
      imports: [PublicInvite],
      providers: [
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
          useValue: {
            join: vi.fn(),
          },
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
});
