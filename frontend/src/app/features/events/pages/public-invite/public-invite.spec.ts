import { ComponentFixture, TestBed } from '@angular/core/testing';
import { PublicInvite } from './public-invite';

describe('PublicInvite', () => {
  let component: PublicInvite;
  let fixture: ComponentFixture<PublicInvite>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PublicInvite],
    }).compileComponents();

    fixture = TestBed.createComponent(PublicInvite);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
