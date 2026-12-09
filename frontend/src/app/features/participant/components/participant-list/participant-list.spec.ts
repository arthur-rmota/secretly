import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { HttpErrorResponse } from '@angular/common/http';
import { ParticipantList } from './participant-list';
import { ParticipantService } from '../../services/participant.service';
import { AuthService } from '../../../auth/services/auth.service';

describe('ParticipantList', () => {
  const participantServiceMock = {
    listByEvent: vi.fn(),
    updateName: vi.fn(),
    remove: vi.fn(),
  };

  const authServiceMock = {
    clearSession: vi.fn(),
  };

  beforeEach(async () => {
    participantServiceMock.listByEvent.mockReset();
    participantServiceMock.updateName.mockReset();
    authServiceMock.clearSession.mockReset();
    participantServiceMock.remove.mockReset();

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
  it('should refresh the participant list', async () => {
    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');
    fixture.detectChanges();

    await fixture.whenStable();

    participantServiceMock.listByEvent.mockReturnValue(
      of([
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
      ]),
    );

    fixture.componentInstance.retry();

    await fixture.whenStable();
    fixture.detectChanges();

    expect(participantServiceMock.listByEvent).toHaveBeenCalledTimes(2);

    expect(fixture.nativeElement.textContent).toContain('João');
  });

  it('should display an error when loading fails', async () => {
    participantServiceMock.listByEvent.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );

    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');
    fixture.detectChanges();

    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain(
      'Não foi possível carregar os participantes.',
    );
  });

  it('should redirect to login when the session expires', async () => {
    const router = TestBed.inject(Router);

    const navigate = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    participantServiceMock.listByEvent.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401 })),
    );

    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');
    fixture.detectChanges();

    await fixture.whenStable();
    fixture.detectChanges();

    expect(authServiceMock.clearSession).toHaveBeenCalledOnce();

    expect(navigate).toHaveBeenCalledWith('/login', { replaceUrl: true });
  });
  it('should rename participant when the form is submitted', async () => {
    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');
    fixture.componentRef.setInput('eventStatus', 'OPEN');

    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const component = fixture.componentInstance;

    const dialog = fixture.nativeElement.querySelector('.edit-dialog') as HTMLDialogElement;

    Object.defineProperty(dialog, 'showModal', {
      configurable: true,
      value: vi.fn(),
    });

    Object.defineProperty(dialog, 'close', {
      configurable: true,
      value: vi.fn(),
    });

    participantServiceMock.updateName.mockReturnValue(
      of({
        id: 'participant-123',
        name: 'Felipe',
        host: true,
      }),
    );

    fixture.nativeElement.querySelector('.edit-button').click();

    expect(component.nameControl.value).toBe('Arthur');

    component.nameControl.setValue('Felipe');

    fixture.detectChanges();

    const form = dialog.querySelector('form')!;

    form.dispatchEvent(
      new Event('submit', {
        bubbles: true,
        cancelable: true,
      }),
    );

    await fixture.whenStable();
    fixture.detectChanges();

    expect(participantServiceMock.updateName).toHaveBeenCalledWith('event-123', 'participant-123', {
      name: 'Felipe',
    });

    expect(dialog.close).toHaveBeenCalled();

    expect(component.saving()).toBe(false);

    expect(fixture.nativeElement.querySelector('.participant-information strong').textContent).toBe(
      'Felipe',
    );
  });
  it.each([
    { status: 'OPEN', allowed: true },
    { status: 'REGISTRATION_CLOSED', allowed: true },
    { status: 'DRAWN', allowed: false },
    { status: 'CLOSED', allowed: false },
  ])('should respect editing permissions for $status', async ({ status, allowed }) => {
    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');
    fixture.componentRef.setInput('eventStatus', status);

    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.componentInstance.canEdit()).toBe(allowed);

    expect(Boolean(fixture.nativeElement.querySelector('.edit-button'))).toBe(allowed);
  });
  it('should reject a blank participant name', async () => {
    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');
    fixture.componentRef.setInput('eventStatus', 'OPEN');

    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const component = fixture.componentInstance;

    component.selectedParticipant.set({
      id: 'participant-123',
      name: 'Arthur',
      host: true,
    });

    component.nameControl.setValue('   ');

    const dialog = {
      close: vi.fn(),
    } as unknown as HTMLDialogElement;

    component.saveName(dialog);

    expect(participantServiceMock.updateName).not.toHaveBeenCalled();

    expect(component.editError()).toBe('Informe um nome válido.');
  });
  it('should remove a guest and update the participant list', async () => {
    participantServiceMock.listByEvent.mockReturnValue(
      of([
        {
          id: 'participant-123',
          name: 'Arthur',
          host: true,
        },
        {
          id: 'participant-456',
          name: 'Felipe',
          host: false,
        },
      ]),
    );

    participantServiceMock.remove.mockReturnValue(of(undefined));

    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');
    fixture.componentRef.setInput('eventStatus', 'OPEN');

    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const dialog = fixture.nativeElement.querySelector('.remove-dialog') as HTMLDialogElement;

    Object.defineProperty(dialog, 'showModal', {
      configurable: true,
      value: vi.fn(),
    });

    Object.defineProperty(dialog, 'close', {
      configurable: true,
      value: vi.fn(),
    });

    fixture.nativeElement.querySelector('.remove-button').click();

    fixture.detectChanges();

    expect(fixture.componentInstance.participantToRemove()?.name).toBe('Felipe');

    dialog.querySelector<HTMLButtonElement>('.danger-button')!.click();

    await fixture.whenStable();
    fixture.detectChanges();

    expect(participantServiceMock.remove).toHaveBeenCalledWith('event-123', 'participant-456');

    expect(dialog.close).toHaveBeenCalled();

    expect(fixture.nativeElement.querySelectorAll('.participant-item').length).toBe(1);

    expect(fixture.nativeElement.querySelector('.participants-count').textContent).toContain(
      '1 participante',
    );

    expect(fixture.componentInstance.removing()).toBe(false);
  });
  it('should not allow removing the host', async () => {
    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');
    fixture.componentRef.setInput('eventStatus', 'OPEN');

    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.remove-button')).toBeNull();

    const component = fixture.componentInstance;

    component.participantToRemove.set({
      id: 'participant-123',
      name: 'Arthur',
      host: true,
    });

    const dialog = {
      close: vi.fn(),
    } as unknown as HTMLDialogElement;

    component.removeParticipant(dialog);

    expect(participantServiceMock.remove).not.toHaveBeenCalled();
  });
  it.each([
    { status: 'OPEN', allowed: true },
    { status: 'REGISTRATION_CLOSED', allowed: true },
    { status: 'DRAWN', allowed: false },
    { status: 'CLOSED', allowed: false },
  ])('should respect removal permissions for $status', async ({ status, allowed }) => {
    participantServiceMock.listByEvent.mockReturnValue(
      of([
        {
          id: 'participant-456',
          name: 'Felipe',
          host: false,
        },
      ]),
    );

    const fixture = TestBed.createComponent(ParticipantList);

    fixture.componentRef.setInput('eventId', 'event-123');
    fixture.componentRef.setInput('eventStatus', status);

    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(Boolean(fixture.nativeElement.querySelector('.remove-button'))).toBe(allowed);
  });
});
