import {
  ComponentFixture,
  TestBed,
} from '@angular/core/testing';

import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';

import { EventCreate } from './event-create';
import { EventService } from '../../services/event.service';

import {
  BudgetMode,
  CreateEventResponse,
} from '../../models/event.model';

describe('EventCreate', () => {
  let fixture: ComponentFixture<EventCreate>;
  let component: EventCreate;

  const eventServiceMock = {
    create: vi.fn(),
  };

  const response: CreateEventResponse = {
    id: 'event-123',
    name: 'Amigo secreto da família',
    description: null,
    exchangeDate: null,
    budgetMode: 'NONE',
    budgetMin: null,
    budgetMax: null,
    status: 'OPEN',
    hostParticipantId: 'participant-123',
    createdAt: '2026-12-08T12:00:00Z',
  };

  beforeEach(async () => {
    eventServiceMock.create.mockReset();

    await TestBed.configureTestingModule({
      imports: [EventCreate],
      providers: [
        provideRouter([]),
        {
          provide: EventService,
          useValue: eventServiceMock,
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(EventCreate);
    component = fixture.componentInstance;

    fixture.detectChanges();
  });

  function fillValidForm(): void {
    component.form.patchValue({
      name: 'Amigo secreto da família',
      budgetMode: 'NONE',
    });
  }

  it('should create the component', () => {
    expect(component).toBeTruthy();
  });

  it('should reject empty event name', () => {
    component.form.patchValue({
      budgetMode: 'NONE',
    });

    component.submit();

    expect(component.form.invalid).toBe(true);
    expect(eventServiceMock.create).not.toHaveBeenCalled();
  });

  it('should reject whitespace-only event name', () => {
    fillValidForm();

    component.form.controls.name.setValue('   ');

    component.submit();

    expect(component.form.invalid).toBe(true);
    expect(eventServiceMock.create).not.toHaveBeenCalled();
  });

  it('should require a budget option', () => {
    component.form.patchValue({
      name: 'Amigo secreto',
    });

    component.submit();

    expect(component.form.invalid).toBe(true);
    expect(eventServiceMock.create).not.toHaveBeenCalled();
  });

  it('should reject past exchange date', () => {
    fillValidForm();

    component.form.controls.exchangeDate.setValue('2000-01-01');

    component.submit();

    expect(
      component.form.controls.exchangeDate.hasError('pastDate'),
    ).toBe(true);

    expect(eventServiceMock.create).not.toHaveBeenCalled();
  });

  it.each([
    ['NONE', null, null],
    ['MINIMUM', 50, null],
    ['MAXIMUM', null, 100],
    ['RANGE', 50, 100],
  ] as [BudgetMode, number | null, number | null][])(
    'should accept budget mode %s',
    (mode, min, max) => {
      component.form.patchValue({
        name: 'Amigo secreto',
        budgetMode: mode,
        budgetMin: min,
        budgetMax: max,
      });

      expect(component.form.valid).toBe(true);
    },
  );

  it('should reject negative budget', () => {
    fillValidForm();

    component.form.patchValue({
      budgetMode: 'MINIMUM',
      budgetMin: -10,
    });

    component.submit();

    expect(component.form.hasError('invalidMinimum')).toBe(true);

    expect(eventServiceMock.create).not.toHaveBeenCalled();
  });

  it('should reject budget with more than two decimal places', () => {
    fillValidForm();

    component.form.patchValue({
      budgetMode: 'MAXIMUM',
      budgetMax: 50.123,
    });

    component.submit();

    expect(component.form.hasError('invalidMaximum')).toBe(true);

    expect(eventServiceMock.create).not.toHaveBeenCalled();
  });

  it('should reject inverted budget range', () => {
    fillValidForm();

    component.form.patchValue({
      budgetMode: 'RANGE',
      budgetMin: 100,
      budgetMax: 50,
    });

    component.submit();

    expect(component.form.hasError('invalidRange')).toBe(true);

    expect(eventServiceMock.create).not.toHaveBeenCalled();
  });

  it('should clear unused budget values', () => {
    component.form.patchValue({
      budgetMode: 'RANGE',
      budgetMin: 50,
      budgetMax: 100,
    });

    component.form.controls.budgetMode.setValue('NONE');

    component.onBudgetModeChange();

    expect(component.form.controls.budgetMin.value).toBeNull();
    expect(component.form.controls.budgetMax.value).toBeNull();
  });

  it('should reject unsupported image format', () => {
    const file = new File(
      ['image-content'],
      'cover.gif',
      { type: 'image/gif' },
    );

    const input = document.createElement('input');

    Object.defineProperty(input, 'files', {
      value: [file],
    });

    component.selectCover({
      target: input,
    } as unknown as Event);

    expect(component.cover()).toBeNull();
    expect(component.coverError()).not.toBe('');
  });

  it('should reject oversized image', () => {
    const file = new File(
      [new Uint8Array(5 * 1024 * 1024 + 1)],
      'cover.png',
      { type: 'image/png' },
    );

    const input = document.createElement('input');

    Object.defineProperty(input, 'files', {
      value: [file],
    });

    component.selectCover({
      target: input,
    } as unknown as Event);

    expect(component.cover()).toBeNull();
    expect(component.coverError()).not.toBe('');
  });

  it('should create event successfully', () => {
    eventServiceMock.create.mockReturnValue(of(response));

    fillValidForm();

    component.submit();

    expect(eventServiceMock.create).toHaveBeenCalledWith(
      {
        name: 'Amigo secreto da família',
        description: null,
        exchangeDate: null,
        budgetMode: 'NONE',
        budgetMin: null,
        budgetMax: null,
      },
      null,
    );

    expect(component.createdEvent()).toEqual(response);
    expect(component.submitting()).toBe(false);

    fixture.detectChanges();

    expect(fixture.nativeElement.textContent)
      .toContain('Evento criado com sucesso');
  });

  it('should submit selected cover', () => {
    const cover = new File(
      ['image-content'],
      'cover.png',
      { type: 'image/png' },
    );

    eventServiceMock.create.mockReturnValue(of(response));

    fillValidForm();

    component.cover.set(cover);

    component.submit();

    expect(eventServiceMock.create).toHaveBeenCalledWith(
      expect.objectContaining({
        name: 'Amigo secreto da família',
      }),
      cover,
    );

    expect(component.createdEvent()).toEqual(response);
    expect(component.cover()).toBeNull();
  });

  it('should prevent duplicate submissions', () => {
    const pendingResponse = new Subject<CreateEventResponse>();

    eventServiceMock.create.mockReturnValue(pendingResponse);

    fillValidForm();

    component.submit();
    component.submit();

    expect(component.submitting()).toBe(true);
    expect(component.form.disabled).toBe(true);

    expect(eventServiceMock.create).toHaveBeenCalledOnce();

    pendingResponse.next(response);
    pendingResponse.complete();

    expect(component.submitting()).toBe(false);
  });

  it('should preserve form and allow retry on error', () => {
    eventServiceMock.create.mockReturnValue(
      throwError(
        () => new HttpErrorResponse({
          status: 503,
        }),
      ),
    );

    fillValidForm();

    component.submit();

    expect(component.createdEvent()).toBeNull();
    expect(component.submitting()).toBe(false);
    expect(component.form.enabled).toBe(true);
    expect(component.errorMessage()).not.toBe('');

    expect(component.form.controls.name.value)
      .toBe('Amigo secreto da família');

    eventServiceMock.create.mockReturnValue(of(response));

    component.submit();

    expect(component.createdEvent()).toEqual(response);
  });

  it('should update event preview', () => {
    component.form.patchValue({
      name: 'Natal em família',
      description: 'Nossa confraternização',
      budgetMode: 'NONE',
    });

    expect(component.previewName).toBe('Natal em família');

    expect(component.previewDescription)
      .toBe('Nossa confraternização');

    expect(component.previewBudget)
      .toBe('Sem limite de valor');
  });

  it('should toggle mobile preview', () => {
    expect(component.mobilePreviewOpen()).toBe(false);

    component.toggleMobilePreview();

    expect(component.mobilePreviewOpen()).toBe(true);

    component.toggleMobilePreview();

    expect(component.mobilePreviewOpen()).toBe(false);
  });
});