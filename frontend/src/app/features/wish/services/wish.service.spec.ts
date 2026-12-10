import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';

import { firstValueFrom } from 'rxjs';
import { WishService } from './wish.service';

describe('WishService', () => {
  let service: WishService;
  let httpTesting: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClientTesting()],
    });

    service = TestBed.inject(WishService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it.each([
    { mode: 'host', url: '/api/events/event-123/wishes' },
    { mode: 'guest', url: '/api/guest/event-123/wishes' },
  ])('should create wishes for $mode', async ({ mode, url }) => {
    const request = {
      name: 'Livro',
      description: null,
    };

    const response = {
      id: 'wish-123',
      ...request,
      hasImage: false,
      createdAt: '2026-12-09T12:00:00Z',
      updatedAt: '2026-12-09T12:00:00Z',
    };

    const result = firstValueFrom(
      mode === 'host'
        ? service.createForHost('event-123', request, null)
        : service.createForGuest('event-123', request, null),
    );

    const csrf = httpTesting.expectOne('/api/auth/csrf');

    expect(csrf.request.method).toBe('GET');

    httpTesting.expectNone(url);

    csrf.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    const httpRequest = httpTesting.expectOne(url);

    expect(httpRequest.request.method).toBe('POST');

    const body = httpRequest.request.body as FormData;

    expect(body.has('wish')).toBe(true);
    expect(body.has('image')).toBe(false);

    httpRequest.flush(response);

    expect(await result).toEqual(response);
  });
  it.each([
    { mode: 'host', url: '/api/events/event-123/wishes' },
    { mode: 'guest', url: '/api/guest/event-123/wishes' },
  ])('should list wishes for $mode', async ({ mode, url }) => {
    const response = [
      {
        id: 'wish-123',
        name: 'Livro',
        description: null,
        hasImage: true,
        createdAt: '2026-12-09T12:00:00Z',
        updatedAt: '2026-12-09T12:00:00Z',
      },
    ];

    const result = firstValueFrom(
      mode === 'host' ? service.listForHost('event-123') : service.listForGuest('event-123'),
    );

    const request = httpTesting.expectOne(url);

    expect(request.request.method).toBe('GET');

    request.flush(response);

    expect(await result).toEqual(response);
  });

  it('should generate protected image URLs', () => {
    expect(service.getHostImageUrl('event-123', 'wish-123')).toBe(
      '/api/events/event-123/wishes/wish-123/image',
    );

    expect(service.getGuestImageUrl('invite-123', 'wish-123')).toBe(
      '/api/guest/invite-123/wishes/wish-123/image',
    );
  });

  it.each([
    {
      mode: 'host',
      url: '/api/events/event-123/wishes/wish-123',
    },
    {
      mode: 'guest',
      url: '/api/guest/event-123/wishes/wish-123',
    },
  ])('should update wishes as $mode', async ({ mode, url }) => {
    const request = {
      name: 'Teclado',
      description: 'Mecânico',
    };

    const response = {
      id: 'wish-123',
      ...request,
      hasImage: false,
      createdAt: '2026-12-09T12:00:00Z',
      updatedAt: '2026-12-09T13:00:00Z',
    };

    const result = firstValueFrom(
      mode === 'host'
        ? service.updateForHost('event-123', 'wish-123', request, 'REMOVE', null)
        : service.updateForGuest('event-123', 'wish-123', request, 'REMOVE', null),
    );

    httpTesting.expectOne('/api/auth/csrf').flush(null);

    const httpRequest = httpTesting.expectOne(url);

    expect(httpRequest.request.method).toBe('PUT');

    const body = httpRequest.request.body as FormData;

    expect(body.has('wish')).toBe(true);
    expect(body.get('imageAction')).toBe('REMOVE');
    expect(body.has('image')).toBe(false);

    httpRequest.flush(response);

    expect(await result).toEqual(response);
  });
  it.each([
    {
      mode: 'host',
      url: '/api/events/event-123/wishes/wish-123',
    },
    {
      mode: 'guest',
      url: '/api/guest/event-123/wishes/wish-123',
    },
  ])('should delete wishes as $mode', async ({ mode, url }) => {
    const result = firstValueFrom(
      mode === 'host'
        ? service.deleteForHost('event-123', 'wish-123')
        : service.deleteForGuest('event-123', 'wish-123'),
    );

    const csrf = httpTesting.expectOne('/api/auth/csrf');

    expect(csrf.request.method).toBe('GET');

    httpTesting.expectNone(url);

    csrf.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    const request = httpTesting.expectOne(url);

    expect(request.request.method).toBe('DELETE');

    request.flush(null, {
      status: 204,
      statusText: 'No Content',
    });

    expect(await result).toBeNull();
  });
});
