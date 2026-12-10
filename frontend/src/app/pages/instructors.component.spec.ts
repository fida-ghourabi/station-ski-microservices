import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, describe, expect, it } from 'vitest';
import { InstructorsComponent } from './instructors.component';

describe('InstructorsComponent', () => {
  let http: HttpTestingController;

  afterEach(() => http.verify());

  function createComponent() {
    TestBed.configureTestingModule({
      imports: [InstructorsComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(InstructorsComponent);
    fixture.detectChanges();
    return fixture;
  }

  it('loads the instructor list and reports a service error', async () => {
    const fixture = createComponent();
    http.expectOne('/api/instructors').flush([
      { id: 2, fullName: 'Karim Exemple', active: true },
      { id: 1, fullName: 'Nadia Exemple', active: false },
    ]);
    await fixture.whenStable();

    expect(fixture.componentInstance.instructors).toHaveLength(2);
    fixture.componentInstance.refreshInstructors();
    http.expectOne('/api/instructors').flush(
      { message: 'Service indisponible' },
      { status: 503, statusText: 'Service Unavailable' },
    );
    await fixture.whenStable();

    expect(fixture.componentInstance.instructors).toEqual([]);
    expect(fixture.componentInstance.listError).toContain('Service indisponible');
  });

  it('creates an instructor, trims the name and updates the list', async () => {
    const fixture = createComponent();
    http.expectOne('/api/instructors').flush([
      { id: 3, fullName: 'Sam Exemple', active: true },
    ]);
    await fixture.whenStable();

    fixture.componentInstance.fullName = '  Nadia Exemple  ';
    fixture.componentInstance.createInstructor(true);
    const request = http.expectOne('/api/instructors');
    expect(request.request.body).toEqual({ fullName: 'Nadia Exemple' });
    request.flush({ id: 2, fullName: 'Nadia Exemple', active: true });
    await fixture.whenStable();

    expect(fixture.componentInstance.fullName).toBe('');
    expect(fixture.componentInstance.lookupId).toBe(2);
    expect(fixture.componentInstance.instructors.map(instructor => instructor.id)).toEqual([2, 3]);
    expect(fixture.componentInstance.createSuccess).toContain('#2');
  });

  it('looks up an instructor and updates their status', async () => {
    const fixture = createComponent();
    http.expectOne('/api/instructors').flush([
      { id: 7, fullName: 'Nadia Exemple', active: true },
    ]);
    await fixture.whenStable();

    fixture.componentInstance.lookupId = 7;
    fixture.componentInstance.findInstructor(true);
    http.expectOne('/api/instructors/7').flush({ id: 7, fullName: 'Nadia Exemple', active: true });
    await fixture.whenStable();

    fixture.componentInstance.toggleStatus();
    const request = http.expectOne('/api/instructors/7/status');
    expect(request.request.body).toEqual({ active: false });
    request.flush({ id: 7, fullName: 'Nadia Exemple', active: false });
    await fixture.whenStable();

    expect(fixture.componentInstance.instructor?.active).toBe(false);
    expect(fixture.componentInstance.instructors[0].active).toBe(false);
  });

  it('ignores invalid create and lookup submissions', () => {
    const fixture = createComponent();
    http.expectOne('/api/instructors').flush([]);

    fixture.componentInstance.fullName = '   ';
    fixture.componentInstance.createInstructor(true);
    fixture.componentInstance.createInstructor(false);
    fixture.componentInstance.findInstructor(true);

    http.expectNone(request => request.method === 'POST');
    http.expectNone('/api/instructors/undefined');
  });
});
