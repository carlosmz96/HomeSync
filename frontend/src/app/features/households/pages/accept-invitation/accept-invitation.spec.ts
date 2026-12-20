import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, convertToParamMap, Router } from '@angular/router';
import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';

import { HouseholdService } from '../../data-access/services/household.service';
import { InvitationPreview } from '../../data-access/models/invitation-preview.model';
import { Household } from '../../data-access/models/household.model';
import { AcceptInvitationComponent } from './accept-invitation';

describe('AcceptInvitationComponent', () => {
  let householdService: {
    previewInvitation: ReturnType<typeof vi.fn>;
    acceptInvitation: ReturnType<typeof vi.fn>;
  };

  let router: {
    navigate: ReturnType<typeof vi.fn>;
  };

  const invitationPreview: InvitationPreview = {
    householdName: 'Casa de Luis',
    expiresAt: '2026-12-27T11:54:00+01:00',
  };

  const acceptedHousehold: Household = {
    id: 'household-1',
    name: 'Casa de Luis',
    timezone: 'Europe/Madrid',
    createdBy: 'user-1',
    createdAt: '2026-12-20T10:00:00Z',
  };

  function configureTestingModule(token: string | null = 'valid-token'): void {
    householdService = {
      previewInvitation: vi.fn().mockReturnValue(of(invitationPreview)),
      acceptInvitation: vi.fn().mockReturnValue(of(acceptedHousehold)),
    };

    router = {
      navigate: vi.fn(),
    };

    TestBed.configureTestingModule({
      imports: [AcceptInvitationComponent],
      providers: [
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              queryParamMap: convertToParamMap(token ? { token } : {}),
            },
          },
        },
        {
          provide: Router,
          useValue: router,
        },
        {
          provide: HouseholdService,
          useValue: householdService,
        },
      ],
    });
  }

  beforeEach(() => {
    configureTestingModule();
  });

  it('should create the component', () => {
    const fixture = TestBed.createComponent(AcceptInvitationComponent);

    expect(fixture.componentInstance).toBeTruthy();
  });

  it('should mark the invitation as invalid when the token is missing', () => {
    TestBed.resetTestingModule();
    configureTestingModule(null);

    const fixture = TestBed.createComponent(AcceptInvitationComponent);
    const component = fixture.componentInstance;

    expect(component.invalidToken()).toBe(true);
    expect(householdService.previewInvitation).not.toHaveBeenCalled();
  });

  it('should load the invitation preview when a token is available', () => {
    const fixture = TestBed.createComponent(AcceptInvitationComponent);
    const component = fixture.componentInstance;

    expect(householdService.previewInvitation).toHaveBeenCalledWith('valid-token');
    expect(component.preview()).toEqual(invitationPreview);
    expect(component.previewLoading()).toBe(false);
    expect(component.previewError()).toBeNull();
  });

  it('should expose an error when the invitation preview fails', () => {
    householdService.previewInvitation.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 400 })),
    );

    const fixture = TestBed.createComponent(AcceptInvitationComponent);
    const component = fixture.componentInstance;

    expect(component.preview()).toBeNull();
    expect(component.previewError()).toBe(
      'Esta invitación no es válida, ha caducado o ya se ha utilizado.',
    );
    expect(component.previewLoading()).toBe(false);
  });

  it('should navigate to the dashboard after accepting the invitation', () => {
    const fixture = TestBed.createComponent(AcceptInvitationComponent);
    const component = fixture.componentInstance;

    component.acceptInvitation();

    expect(householdService.acceptInvitation).toHaveBeenCalledWith('valid-token');
    expect(router.navigate).toHaveBeenCalledWith(['/inicio']);
    expect(component.loading()).toBe(false);
  });

  it('should show an error when the invitation is expired, revoked or already consumed', () => {
    householdService.acceptInvitation.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 400 })),
    );

    const fixture = TestBed.createComponent(AcceptInvitationComponent);
    const component = fixture.componentInstance;

    component.acceptInvitation();

    expect(component.error()).toBe(
      'Esta invitación ya no está disponible. Puede haber caducado, haber sido revocada o ya se ha utilizado.',
    );
    expect(component.loading()).toBe(false);
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('should show an error when the user already belongs to the household', () => {
    householdService.acceptInvitation.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 409 })),
    );

    const fixture = TestBed.createComponent(AcceptInvitationComponent);
    const component = fixture.componentInstance;

    component.acceptInvitation();

    expect(component.error()).toBe('Ya perteneces a este hogar.');
    expect(component.loading()).toBe(false);
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('should show a generic error when an unexpected error occurs', () => {
    householdService.acceptInvitation.mockReturnValue(
      throwError(() => new HttpErrorResponse({ status: 500 })),
    );

    const fixture = TestBed.createComponent(AcceptInvitationComponent);
    const component = fixture.componentInstance;

    component.acceptInvitation();

    expect(component.error()).toBe(
      'No se ha podido aceptar la invitación. Inténtalo de nuevo más tarde.',
    );
    expect(component.loading()).toBe(false);
  });

  it('should prevent accepting the invitation while another request is in progress', () => {
    const acceptanceSubject = new Subject<Household>();

    householdService.acceptInvitation.mockReturnValue(acceptanceSubject);

    const fixture = TestBed.createComponent(AcceptInvitationComponent);
    const component = fixture.componentInstance;

    component.acceptInvitation();

    expect(component.loading()).toBe(true);

    component.acceptInvitation();

    expect(householdService.acceptInvitation).toHaveBeenCalledTimes(1);

    acceptanceSubject.next(acceptedHousehold);
    acceptanceSubject.complete();

    expect(component.loading()).toBe(false);
    expect(router.navigate).toHaveBeenCalledWith(['/inicio']);
  });

  it('should not accept the invitation when the token is missing', () => {
    TestBed.resetTestingModule();
    configureTestingModule(null);

    const fixture = TestBed.createComponent(AcceptInvitationComponent);

    fixture.componentInstance.acceptInvitation();

    expect(householdService.acceptInvitation).not.toHaveBeenCalled();
  });
});
