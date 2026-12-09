import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';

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
});
