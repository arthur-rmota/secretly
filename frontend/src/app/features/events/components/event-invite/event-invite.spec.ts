import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { of } from 'rxjs';
import { vi } from 'vitest';

import { EventInvite } from './event-invite';
import { EventService } from '../../services/event.service';
import { AuthService } from '../../../auth/services/auth.service';

describe('EventInvite', () => {
  const eventServiceMock = {
    getInvite: vi.fn(),
  };

  beforeEach(async () => {
    eventServiceMock.getInvite.mockReset();

    eventServiceMock.getInvite.mockReturnValue(
      of({
        inviteCode: 'invite-123',
        acceptingParticipants: true,
      }),
    );

    await TestBed.configureTestingModule({
      imports: [EventInvite],
      providers: [
        provideRouter([]),
        {
          provide: EventService,
          useValue: eventServiceMock,
        },
        {
          provide: AuthService,
          useValue: {
            clearSession: vi.fn(),
          },
        },
      ],
    }).compileComponents();
  });

  function createComponent() {
    const fixture = TestBed.createComponent(EventInvite);

    fixture.componentRef.setInput(
      'eventId', 'event-123',
    );

    fixture.detectChanges();

    return fixture;
  }

  it('should build the collective invite URL', () => {
    const fixture = createComponent();

    expect(eventServiceMock.getInvite)
      .toHaveBeenCalledWith('event-123');

    expect(fixture.componentInstance.inviteUrl())
      .toBe(`${window.location.origin}/convite/invite-123`);

    expect(fixture.nativeElement.textContent)
      .toContain('Copiar link');
  });

  it('should hide sharing when registrations are closed', () => {
    eventServiceMock.getInvite.mockReturnValue(
      of({
        inviteCode: 'invite-123',
        acceptingParticipants: false,
      }),
    );

    const fixture = createComponent();

    expect(fixture.nativeElement.textContent)
      .not.toContain('Copiar link');

    expect(fixture.nativeElement.textContent)
      .toContain('Este evento não está aceitando novos participantes.');
  });
});