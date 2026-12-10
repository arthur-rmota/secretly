import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';

import { WishCreate } from './wish-create';
import { WishService } from '../../services/wish.service';

describe('WishCreate', () => {
  const serviceMock = {
    createForHost: vi.fn(),
    createForGuest: vi.fn(),
    updateForHost: vi.fn(),
    updateForGuest: vi.fn(),
  };

  beforeEach(async () => {
    serviceMock.createForHost.mockReset();
    serviceMock.createForGuest.mockReset();
    serviceMock.updateForHost.mockReset();
    serviceMock.updateForGuest.mockReset();

    await TestBed.configureTestingModule({
      imports: [WishCreate],
      providers: [
        {
          provide: WishService,
          useValue: serviceMock,
        },
      ],
    }).compileComponents();
  });

  function createComponent(mode: 'host' | 'guest' = 'host') {
    const fixture = TestBed.createComponent(WishCreate);

    fixture.componentRef.setInput('mode', mode);
    fixture.componentRef.setInput('contextId', 'event-123');
    fixture.componentRef.setInput('eventStatus', 'OPEN');

    fixture.detectChanges();

    return fixture;
  }

  it.each(['host', 'guest'] as const)('should create a wish as %s', (mode) => {
    const fixture = createComponent(mode);
    const component = fixture.componentInstance;

    const response = {
      id: 'wish-123',
      name: 'Livro',
      description: null,
      hasImage: false,
    };

    serviceMock.createForHost.mockReturnValue(of(response));
    serviceMock.createForGuest.mockReturnValue(of(response));

    component.openForm();

    component.form.controls.name.setValue('  Livro  ');

    component.submit();

    const method = mode === 'host' ? serviceMock.createForHost : serviceMock.createForGuest;

    expect(method).toHaveBeenCalledWith(
      'event-123',
      {
        name: 'Livro',
        description: null,
      },
      null,
    );

    expect(component.showForm()).toBe(false);

    expect(component.success()).toBe('Desejo adicionado com sucesso!');

    expect(component.saving()).toBe(false);
  });

  it('should reject a blank wish name', () => {
    const fixture = createComponent();

    const component = fixture.componentInstance;

    component.openForm();
    component.form.controls.name.setValue('   ');
    component.submit();

    expect(serviceMock.createForHost).not.toHaveBeenCalled();
  });

  it('should prevent creation in closed events', () => {
    const fixture = createComponent();

    fixture.componentRef.setInput('eventStatus', 'CLOSED');

    fixture.detectChanges();

    const component = fixture.componentInstance;

    component.openForm();
    component.submit();

    expect(component.canCreate()).toBe(false);
    expect(component.showForm()).toBe(false);

    expect(serviceMock.createForHost).not.toHaveBeenCalled();
  });
  it.each(['host', 'guest'] as const)('should update wish as %s', (mode) => {
    const fixture = createComponent(mode);
    const component = fixture.componentInstance;

    const wish = {
      id: 'wish-123',
      name: 'Livro',
      description: null,
      hasImage: true,
      createdAt: '2026-12-09T12:00:00Z',
      updatedAt: '2026-12-09T12:00:00Z',
    };

    const updated = vi.fn();

    component.wishUpdated.subscribe(updated);

    serviceMock.updateForHost.mockReturnValue(of(wish));
    serviceMock.updateForGuest.mockReturnValue(of(wish));

    component.openEdit(wish);

    expect(component.isEditing()).toBe(true);
    expect(component.form.controls.name.value).toBe('Livro');

    component.form.controls.name.setValue('Teclado');

    component.toggleExistingImage();

    component.submit();

    const method = mode === 'host' ? serviceMock.updateForHost : serviceMock.updateForGuest;

    expect(method).toHaveBeenCalledWith(
      'event-123',
      'wish-123',
      {
        name: 'Teclado',
        description: null,
      },
      'REMOVE',
      null,
    );

    expect(updated).toHaveBeenCalledOnce();
    expect(component.showForm()).toBe(false);
    expect(component.isEditing()).toBe(false);

    expect(component.success()).toBe('Desejo atualizado com sucesso!');
  });
});
