import { TestBed } from '@angular/core/testing';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { firstValueFrom } from 'rxjs';

import { HealthService } from './health.service';
import { HealthResponse } from '../models/health.model';

describe('HealthService', () => {
  let service: HealthService;
  let httpTesting: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClientTesting()],
    });

    service = TestBed.inject(HealthService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('should create the service', () => {
    expect(service).toBeTruthy();
  });

  it('should return application health', async () => {
    const expectedResponse: HealthResponse = {
      application: 'Secretly',
      status: 'UP',
    };

    const result = firstValueFrom(service.getHealth());

    const request = httpTesting.expectOne('/api/health');

    expect(request.request.method).toBe('GET');

    request.flush(expectedResponse);

    expect(await result).toEqual(expectedResponse);
  });
});