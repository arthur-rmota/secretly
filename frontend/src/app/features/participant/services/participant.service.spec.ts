import { TestBed } from '@angular/core/testing';

import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';

import { firstValueFrom } from 'rxjs';

import { ParticipantService } from './participant.service';

describe('ParticipantService', () => {
  let service: ParticipantService;
  let httpTesting: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClientTesting()],
    });

    service = TestBed.inject(ParticipantService);

    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('should request CSRF before joining an event', async () => {
    const response = {
      participantId: 'participant-123',
      name: 'Arthur',
      eventName: 'Amigo secreto',
      accessToken: 'test-token',
    };

    const result = firstValueFrom(service.join('invite-123', { name: 'Arthur' }));

    const csrf = httpTesting.expectOne('/api/auth/csrf');

    expect(csrf.request.method).toBe('GET');

    httpTesting.expectNone('/api/invites/invite-123/join');

    csrf.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    const request = httpTesting.expectOne('/api/invites/invite-123/join');

    expect(request.request.method).toBe('POST');

    expect(request.request.body).toEqual({
      name: 'Arthur',
    });

    request.flush(response, {
      status: 201,
      statusText: 'Created',
    });

    expect(await result).toEqual(response);
  });

  it('should retrieve the existing guest session', async () => {
    const session = {
      participantId: 'participant-123',
      name: 'Arthur',
      inviteCode: 'invite-123',
      eventName: 'Amigo secreto',
      eventStatus: 'OPEN',
    };

    const result = firstValueFrom(service.getGuestSession('invite-123'));

    const request = httpTesting.expectOne('/api/guest/invite-123/me');

    expect(request.request.method).toBe('GET');

    httpTesting.expectNone('/api/auth/csrf');

    request.flush(session);

    expect(await result).toEqual(session);
  });
  it('should request CSRF before recovering guest access', async () => {
    const token = 'a'.repeat(43);

    const session = {
      participantId: 'participant-123',
      name: 'Arthur',
      inviteCode: 'invite-123',
      eventName: 'Amigo secreto',
      eventStatus: 'OPEN',
    };

    const result = firstValueFrom(service.recoverAccess(token));

    const csrf = httpTesting.expectOne('/api/auth/csrf');

    expect(csrf.request.method).toBe('GET');

    httpTesting.expectNone('/api/guest/recover');

    csrf.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    const request = httpTesting.expectOne('/api/guest/recover');

    expect(request.request.method).toBe('POST');

    expect(request.request.body).toEqual({
      accessToken: token,
    });

    request.flush(session);

    expect(await result).toEqual(session);
  });
  it('should list participants from an event', async () => {
    const participants = [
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
    ];

    const result = firstValueFrom(service.listByEvent('event-123'));

    const request = httpTesting.expectOne('/api/events/event-123/participants');

    expect(request.request.method).toBe('GET');

    httpTesting.expectNone('/api/auth/csrf');

    request.flush(participants);

    expect(await result).toEqual(participants);
  });
  it('should request CSRF before renaming a participant', async () => {
    const participant = {
      id: 'participant-123',
      name: 'Felipe',
      host: false,
    };

    const url = '/api/events/event-123/participants/participant-123/name';

    const result = firstValueFrom(
      service.updateName('event-123', 'participant-123', { name: 'Felipe' }),
    );

    const csrf = httpTesting.expectOne('/api/auth/csrf');

    expect(csrf.request.method).toBe('GET');

    httpTesting.expectNone(url);

    csrf.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    const request = httpTesting.expectOne(url);

    expect(request.request.method).toBe('PATCH');

    expect(request.request.body).toEqual({
      name: 'Felipe',
    });

    request.flush(participant);

    expect(await result).toEqual(participant);
  });
  it('should request CSRF before renaming a participant', async () => {
    const participant = {
      id: 'participant-123',
      name: 'Felipe',
      host: false,
    };

    const url = '/api/events/event-123/participants/participant-123/name';

    const result = firstValueFrom(
      service.updateName('event-123', 'participant-123', { name: 'Felipe' }),
    );

    const csrf = httpTesting.expectOne('/api/auth/csrf');

    expect(csrf.request.method).toBe('GET');

    httpTesting.expectNone(url);

    csrf.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    const request = httpTesting.expectOne(url);

    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ name: 'Felipe' });

    request.flush(participant);

    expect(await result).toEqual(participant);
  });
});
