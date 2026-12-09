import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';

import { ActivatedRoute, convertToParamMap, Router } from '@angular/router';

import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { GuestAccess } from './guest-access';
import { ParticipantService } from '../../services/participant.service';

describe('GuestAccess', () => {
  const token = 'a'.repeat(43);

  const session = {
    participantId: 'participant-123',
    name: 'Arthur',
    inviteCode: 'invite-123',
    eventName: 'Amigo secreto',
    eventStatus: 'OPEN',
  };

  const participantServiceMock = {
    recoverAccess: vi.fn(),
  };

  const routerMock = {
    navigate: vi.fn(),
  };

  const routeMock = {
    paramMap: of(convertToParamMap({ token })),
  };

  beforeEach(async () => {
    participantServiceMock.recoverAccess.mockReset();
    routerMock.navigate.mockReset();

    routeMock.paramMap = of(convertToParamMap({ token }));

    participantServiceMock.recoverAccess.mockReturnValue(of(session));

    routerMock.navigate.mockResolvedValue(true);

    await TestBed.configureTestingModule({
      imports: [GuestAccess],
      providers: [
        {
          provide: ActivatedRoute,
          useValue: routeMock,
        },
        {
          provide: Router,
          useValue: routerMock,
        },
        {
          provide: ParticipantService,
          useValue: participantServiceMock,
        },
      ],
    }).compileComponents();
  });

  function createComponent() {
    const fixture = TestBed.createComponent(GuestAccess);

    fixture.detectChanges();

    return fixture;
  }

  it('should recover access and redirect to the dashboard', () => {
    createComponent();

    expect(participantServiceMock.recoverAccess).toHaveBeenCalledWith(token);

    expect(routerMock.navigate).toHaveBeenCalledWith(['/participacao', 'invite-123'], {
      replaceUrl: true,
    });
  });

  it('should reject malformed tokens without calling the API', () => {
    routeMock.paramMap = of(
      convertToParamMap({
        token: 'invalid-token',
      }),
    );

    const fixture = createComponent();

    expect(fixture.nativeElement.textContent).toContain('Link de acesso inválido');

    expect(participantServiceMock.recoverAccess).not.toHaveBeenCalled();

    expect(routerMock.navigate).not.toHaveBeenCalled();
  });

  it('should display an error for an unknown token', () => {
    participantServiceMock.recoverAccess.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401 })),
    );

    const fixture = createComponent();

    expect(fixture.nativeElement.textContent).toContain('Link de acesso inválido');

    expect(routerMock.navigate).not.toHaveBeenCalled();
  });

  it('should allow retry after a server error', () => {
    participantServiceMock.recoverAccess.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );

    const fixture = createComponent();

    expect(fixture.nativeElement.textContent).toContain('Algo deu errado');

    participantServiceMock.recoverAccess.mockReturnValue(of(session));

    fixture.componentInstance.retry();

    expect(routerMock.navigate).toHaveBeenCalledWith(['/participacao', 'invite-123'], {
      replaceUrl: true,
    });
  });
});
