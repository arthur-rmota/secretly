import { ComponentFixture, TestBed } from '@angular/core/testing';
import { EventInvite } from './event-invite';

describe('EventInvite', () => {
  let component: EventInvite;
  let fixture: ComponentFixture<EventInvite>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [EventInvite],
    }).compileComponents();

    fixture = TestBed.createComponent(EventInvite);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
