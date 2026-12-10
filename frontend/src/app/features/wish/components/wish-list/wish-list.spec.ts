import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { By } from '@angular/platform-browser';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';

import { WishList } from './wish-list';
import { WishCreate } from '../wish-create/wish-create';
import { WishService } from '../../services/wish.service';
import { WishResponse } from '../../models/wish.model';

describe('WishList', () => {
  const wish: WishResponse = {
    id: 'wish-123',
    name: 'Livro',
    description: 'Qualquer edição',
    hasImage: true,
    createdAt: '2026-12-09T12:00:00Z',
    updatedAt: '2026-12-09T12:00:00Z',
  };

  const serviceMock = {
    listForHost: vi.fn(),
    listForGuest: vi.fn(),
    getHostImageUrl: vi.fn(),
    getGuestImageUrl: vi.fn(),
    createForHost: vi.fn(),
    createForGuest: vi.fn(),
    deleteForHost: vi.fn(),
    deleteForGuest: vi.fn(),
  };

  beforeEach(async () => {
    vi.resetAllMocks();

    serviceMock.listForHost.mockReturnValue(of([]));
    serviceMock.listForGuest.mockReturnValue(of([]));

    serviceMock.getHostImageUrl.mockReturnValue('/api/events/event-123/wishes/wish-123/image');

    serviceMock.getGuestImageUrl.mockReturnValue('/api/guest/event-123/wishes/wish-123/image');

    await TestBed.configureTestingModule({
      imports: [WishList],
      providers: [
        {
          provide: WishService,
          useValue: serviceMock,
        },
      ],
    }).compileComponents();
  });

  async function createComponent(mode: 'host' | 'guest' = 'host') {
    const fixture = TestBed.createComponent(WishList);

    fixture.componentRef.setInput('mode', mode);
    fixture.componentRef.setInput('contextId', 'event-123');
    fixture.componentRef.setInput('eventStatus', 'OPEN');

    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    return fixture;
  }

  it.each(['host', 'guest'] as const)('should list wishes as %s', async (mode) => {
    serviceMock.listForHost.mockReturnValue(of([wish]));
    serviceMock.listForGuest.mockReturnValue(of([wish]));

    const fixture = await createComponent(mode);

    const method = mode === 'host' ? serviceMock.listForHost : serviceMock.listForGuest;

    expect(method).toHaveBeenCalledWith('event-123');

    expect(fixture.componentInstance.state()).toEqual({
      status: 'ready',
      wishes: [wish],
    });

    expect(fixture.nativeElement.textContent).toContain('Livro');

    expect(fixture.nativeElement.textContent).toContain('Qualquer edição');

    const image = fixture.nativeElement.querySelector('.wish-image');

    expect(image).not.toBeNull();

    const prefix = mode === 'host' ? 'events' : 'guest';

    expect(image.getAttribute('src')).toBe(`/api/${prefix}/event-123/wishes/wish-123/image`);
  });

  it('should display an empty list', async () => {
    const fixture = await createComponent();

    expect(fixture.nativeElement.textContent).toContain('Nenhum desejo adicionado');
  });

  it('should display loading state', async () => {
    const response$ = new Subject<WishResponse[]>();

    serviceMock.listForHost.mockReturnValue(response$);

    const fixture = await createComponent();

    expect(fixture.componentInstance.state()).toEqual({
      status: 'loading',
    });

    expect(fixture.nativeElement.textContent).toContain('Carregando seus desejos');

    response$.next([]);
    response$.complete();
  });

  it('should display wishes without images', async () => {
    serviceMock.listForHost.mockReturnValue(of([{ ...wish, hasImage: false }]));

    const fixture = await createComponent();

    expect(fixture.nativeElement.querySelector('.wish-image')).toBeNull();
  });

  it('should reload after wish creation', async () => {
    const fixture = await createComponent();

    serviceMock.listForHost.mockReturnValue(of([wish]));

    const creator = fixture.debugElement.query(By.directive(WishCreate))
      .componentInstance as WishCreate;

    creator.wishCreated.emit();

    fixture.detectChanges();
    await fixture.whenStable();

    expect(serviceMock.listForHost).toHaveBeenCalledTimes(2);

    expect(fixture.componentInstance.state()).toEqual({
      status: 'ready',
      wishes: [wish],
    });
  });

  it('should allow retry after server error', async () => {
    serviceMock.listForHost.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );

    const fixture = await createComponent();

    expect(fixture.componentInstance.state()).toEqual({
      status: 'error',
    });

    serviceMock.listForHost.mockReturnValue(of([wish]));

    fixture.componentInstance.retry();
    fixture.detectChanges();

    expect(fixture.componentInstance.state()).toEqual({
      status: 'ready',
      wishes: [wish],
    });
  });

  it('should notify expired access', async () => {
    const fixture = await createComponent();

    const expired = vi.fn();

    fixture.componentInstance.accessExpired.subscribe(expired);

    serviceMock.listForHost.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 401 })),
    );

    fixture.componentInstance.retry();

    expect(expired).toHaveBeenCalledOnce();

    expect(fixture.componentInstance.state()).toEqual({
      status: 'unauthorized',
    });
  });

  it('should reload when context changes', async () => {
    const fixture = await createComponent();

    fixture.componentRef.setInput('contextId', 'event-456');

    fixture.detectChanges();
    await fixture.whenStable();

    expect(serviceMock.listForHost).toHaveBeenLastCalledWith('event-456');
  });
  it('should reload after wish update', async () => {
    serviceMock.listForHost.mockReturnValue(of([wish]));

    const fixture = await createComponent();

    const updatedWish = {
      ...wish,
      name: 'Teclado',
      description: 'Mecânico',
    };

    serviceMock.listForHost.mockReturnValue(of([updatedWish]));

    const creator = fixture.debugElement.query(By.directive(WishCreate))
      .componentInstance as WishCreate;

    creator.wishUpdated.emit();

    fixture.detectChanges();
    await fixture.whenStable();

    expect(serviceMock.listForHost).toHaveBeenCalledTimes(2);

    expect(fixture.componentInstance.state()).toEqual({
      status: 'ready',
      wishes: [updatedWish],
    });

    expect(fixture.nativeElement.textContent).toContain('Teclado');
  });

  it('should hide edit button in closed events', async () => {
    serviceMock.listForHost.mockReturnValue(of([wish]));

    const fixture = await createComponent();

    fixture.componentRef.setInput('eventStatus', 'CLOSED');

    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.edit-wish-button')).toBeNull();
  });
  it.each(['host', 'guest'] as const)('should remove wish as %s', async (mode) => {
    const listMethod = mode === 'host' ? serviceMock.listForHost : serviceMock.listForGuest;

    const deleteMethod = mode === 'host' ? serviceMock.deleteForHost : serviceMock.deleteForGuest;

    listMethod.mockReturnValue(of([wish]));

    const fixture = await createComponent(mode);
    const component = fixture.componentInstance;

    const dialog = {
      showModal: vi.fn(),
      close: vi.fn(),
    } as unknown as HTMLDialogElement;

    component.openRemove(wish, dialog);

    expect(dialog.showModal).toHaveBeenCalledOnce();

    expect(component.wishToRemove()).toEqual(wish);
    expect(deleteMethod).not.toHaveBeenCalled();

    deleteMethod.mockReturnValue(of(undefined));
    listMethod.mockReturnValue(of([]));

    component.removeWish(dialog);

    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(deleteMethod).toHaveBeenCalledWith('event-123', wish.id);

    expect(dialog.close).toHaveBeenCalledOnce();

    expect(component.removing()).toBe(false);

    expect(component.removeSuccess()).toBe('Desejo removido com sucesso!');

    expect(component.state()).toEqual({
      status: 'ready',
      wishes: [],
    });

    expect(fixture.nativeElement.textContent).toContain('Nenhum desejo adicionado');
  });

  it('should preserve wish when deletion fails', async () => {
    serviceMock.listForHost.mockReturnValue(of([wish]));

    serviceMock.deleteForHost.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );

    const fixture = await createComponent();
    const component = fixture.componentInstance;

    const dialog = {
      showModal: vi.fn(),
      close: vi.fn(),
    } as unknown as HTMLDialogElement;

    component.openRemove(wish, dialog);
    component.removeWish(dialog);

    expect(component.removing()).toBe(false);

    expect(component.removeError()).not.toBe('');

    expect(dialog.close).not.toHaveBeenCalled();

    expect(component.state()).toEqual({
      status: 'ready',
      wishes: [wish],
    });
  });

  it('should prevent deletion in closed events', async () => {
    serviceMock.listForHost.mockReturnValue(of([wish]));

    const fixture = await createComponent();
    const component = fixture.componentInstance;

    fixture.componentRef.setInput('eventStatus', 'CLOSED');

    fixture.detectChanges();

    const dialog = {
      showModal: vi.fn(),
      close: vi.fn(),
    } as unknown as HTMLDialogElement;

    component.openRemove(wish, dialog);
    component.removeWish(dialog);

    expect(component.canRemove()).toBe(false);

    expect(dialog.showModal).not.toHaveBeenCalled();

    expect(serviceMock.deleteForHost).not.toHaveBeenCalled();

    expect(fixture.nativeElement.querySelector('.remove-wish-button')).toBeNull();
  });
});
