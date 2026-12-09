import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { EventInviteResponse, PublicInviteResponse } from '../models/event.model';
import { firstValueFrom } from 'rxjs';

import { CreateEventRequest, CreateEventResponse, EventSummary } from '../models/event.model';

import { EventService } from './event.service';

describe('EventService', () => {
  let service: EventService;
  let httpTesting: HttpTestingController;

  const request: CreateEventRequest = {
    name: 'Amigo secreto da família',
    description: null,
    exchangeDate: null,
    budgetMode: 'NONE',
    budgetMin: null,
    budgetMax: null,
  };

  const response: CreateEventResponse = {
    ...request,
    id: 'event-123',
    status: 'OPEN',
    hostParticipantId: 'participant-123',
    createdAt: '2026-12-08T12:00:00Z',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClientTesting()],
    });

    service = TestBed.inject(EventService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  function completeCsrfRequest(): void {
    const csrfRequest = httpTesting.expectOne('/api/auth/csrf');

    expect(csrfRequest.request.method).toBe('GET');

    httpTesting.expectNone('/api/events');

    csrfRequest.flush(null, {
      status: 204,
      statusText: 'No Content',
    });
  }

  it('should create event without cover', async () => {
    const result = firstValueFrom(service.create(request));

    completeCsrfRequest();

    const eventRequest = httpTesting.expectOne('/api/events');

    expect(eventRequest.request.method).toBe('POST');
    expect(eventRequest.request.body).toEqual(request);

    eventRequest.flush(response, {
      status: 201,
      statusText: 'Created',
    });

    expect(await result).toEqual(response);
  });

  it('should create event with cover using multipart', async () => {
    const cover = new File(['image-content'], 'cover.png', { type: 'image/png' });

    const result = firstValueFrom(service.create(request, cover));

    completeCsrfRequest();

    const eventRequest = httpTesting.expectOne('/api/events');

    expect(eventRequest.request.method).toBe('POST');
    expect(eventRequest.request.body).toBeInstanceOf(FormData);

    const body = eventRequest.request.body as FormData;

    const eventPart = body.get('event') as Blob;
    const coverPart = body.get('cover') as File;

    expect(eventPart.type).toBe('application/json');

    const eventJson = await new Promise<string>((resolve, reject) => {
      const reader = new FileReader();

      reader.onload = () => resolve(String(reader.result));
      reader.onerror = () => reject(reader.error);

      reader.readAsText(eventPart);
    });

    expect(JSON.parse(eventJson)).toEqual(request);

    expect(coverPart.name).toBe('cover.png');
    expect(coverPart.type).toBe('image/png');
    expect(coverPart.size).toBe(cover.size);

    expect(eventRequest.request.headers.has('Content-Type')).toBe(false);

    eventRequest.flush(response, {
      status: 201,
      statusText: 'Created',
    });

    expect(await result).toEqual(response);
  });

  it('should propagate creation errors', async () => {
    const result = firstValueFrom(service.create(request));

    completeCsrfRequest();

    httpTesting.expectOne('/api/events').flush(
      { detail: 'Evento inválido.' },
      {
        status: 400,
        statusText: 'Bad Request',
      },
    );

    await expect(result).rejects.toMatchObject({
      status: 400,
    });
  });

  it('should not create event when CSRF request fails', async () => {
    const result = firstValueFrom(service.create(request));

    httpTesting.expectOne('/api/auth/csrf').flush(null, {
      status: 500,
      statusText: 'Internal Server Error',
    });

    httpTesting.expectNone('/api/events');

    await expect(result).rejects.toMatchObject({
      status: 500,
    });
  });

  it('should return protected cover URL', () => {
    expect(service.getCoverUrl('event-123')).toBe('/api/events/event-123/cover');
  });

  it('should list host events without requesting CSRF', async () => {
    const event: EventSummary = {
      ...request,
      id: 'event-123',
      coverUrl: null,
      status: 'OPEN',
      createdAt: '2026-12-08T12:00:00Z',
    };

    const result = firstValueFrom(service.listMyEvents());

    httpTesting.expectNone('/api/auth/csrf');

    const eventRequest = httpTesting.expectOne('/api/events');

    expect(eventRequest.request.method).toBe('GET');

    eventRequest.flush([event]);

    expect(await result).toEqual([event]);
  });

  it('should return an empty event list', async () => {
    const result = firstValueFrom(service.listMyEvents());

    httpTesting.expectOne('/api/events').flush([]);

    expect(await result).toEqual([]);
  });

  it('should propagate event listing errors', async () => {
    const result = firstValueFrom(service.listMyEvents());

    httpTesting.expectOne('/api/events').flush(null, {
      status: 401,
      statusText: 'Unauthorized',
    });

    await expect(result).rejects.toMatchObject({
      status: 401,
    });
  });

  it('should retrieve event details by ID', async () => {
    const event: EventSummary = {
      ...request,
      id: 'event-123',
      coverUrl: null,
      status: 'OPEN',
      createdAt: '2026-12-08T12:00:00Z',
    };

    const result = firstValueFrom(service.getDetails(event.id));

    const eventRequest = httpTesting.expectOne('/api/events/event-123');

    expect(eventRequest.request.method).toBe('GET');

    eventRequest.flush(event);

    expect(await result).toEqual(event);
  });

  it('should update event using PUT', async () => {
    const event: EventSummary = {
      ...request,
      id: 'event-123',
      coverUrl: null,
      status: 'OPEN',
      createdAt: '2026-12-08T12:00:00Z',
    };

    const result = firstValueFrom(service.update(event.id, request));

    completeCsrfRequest();

    const updateRequest = httpTesting.expectOne('/api/events/event-123');

    expect(updateRequest.request.method).toBe('PUT');
    expect(updateRequest.request.body).toEqual(request);

    updateRequest.flush(event);

    expect(await result).toEqual(event);
  });

  it('should send multipart when removing cover', async () => {
    const event: EventSummary = {
      ...request,
      id: 'event-123',
      coverUrl: null,
      status: 'OPEN',
      createdAt: '2026-12-08T12:00:00Z',
    };

    const result = firstValueFrom(service.update(event.id, request, 'REMOVE'));

    completeCsrfRequest();

    const updateRequest = httpTesting.expectOne('/api/events/event-123');

    expect(updateRequest.request.method).toBe('PUT');

    const body = updateRequest.request.body as FormData;

    expect(body.get('coverAction')).toBe('REMOVE');
    expect(body.has('cover')).toBe(false);

    updateRequest.flush(event);

    expect(await result).toEqual(event);
  });

  it('should send multipart when replacing cover', async () => {
    const cover = new File(['image'], 'cover.png', { type: 'image/png' });

    const result = firstValueFrom(service.update('event-123', request, 'REPLACE', cover));

    completeCsrfRequest();

    const updateRequest = httpTesting.expectOne('/api/events/event-123');

    const body = updateRequest.request.body as FormData;

    expect(updateRequest.request.method).toBe('PUT');
    expect(body.get('coverAction')).toBe('REPLACE');
    expect((body.get('cover') as File).name).toBe('cover.png');

    updateRequest.flush({
      ...request,
      id: 'event-123',
      coverUrl: '/api/events/event-123/cover',
      status: 'OPEN',
      createdAt: '2026-12-08T12:00:00Z',
    });

    await result;
  });

  it('should close event using POST', async () => {
    const event: EventSummary = {
      ...request,
      id: 'event-123',
      coverUrl: null,
      status: 'CLOSED',
      createdAt: '2026-12-08T12:00:00Z',
    };

    const result = firstValueFrom(service.close(event.id));

    httpTesting.expectNone('/api/events/event-123/close');

    completeCsrfRequest();

    const closeRequest = httpTesting.expectOne('/api/events/event-123/close');

    expect(closeRequest.request.method).toBe('POST');
    expect(closeRequest.request.body).toBeNull();

    closeRequest.flush(event);

    expect(await result).toEqual(event);
  });
  it('should retrieve the host invite', async () => {
    const invite: EventInviteResponse = {
      inviteCode: 'invite-123',
      acceptingParticipants: true,
    };

    const result = firstValueFrom(service.getInvite('event-123'));

    const req = httpTesting.expectOne('/api/events/event-123/invite');

    expect(req.request.method).toBe('GET');

    httpTesting.expectNone('/api/auth/csrf');

    req.flush(invite);

    expect(await result).toEqual(invite);
  });

  it('should retrieve the public invite', async () => {
    const invite: PublicInviteResponse = {
      ...request,
      coverUrl: null,
      acceptingParticipants: true,
    };

    const result = firstValueFrom(service.getPublicInvite('invite-123'));

    const req = httpTesting.expectOne('/api/invites/invite-123');

    expect(req.request.method).toBe('GET');

    httpTesting.expectNone('/api/auth/csrf');

    req.flush(invite);

    expect(await result).toEqual(invite);
  });
});
