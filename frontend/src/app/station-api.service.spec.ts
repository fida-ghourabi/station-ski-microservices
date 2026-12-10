import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import {
  apiErrorMessage,
  CreateCourseRequest,
  Piste,
  PisteRequest,
  StationApiService,
} from './station-api.service';

describe('StationApiService', () => {
  let api: StationApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(StationApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('loads the courses through the gateway API route', () => {
    let result: unknown;
    api.courses().subscribe(value => result = value);
    const request = http.expectOne('/api/courses');
    expect(request.request.method).toBe('GET');
    request.flush([]);
    expect(result).toEqual([]);
  });

  it('loads pistes through the gateway API route', () => {
    let result: unknown;
    api.pistes().subscribe(value => result = value);
    const request = http.expectOne('/api/pistes');
    expect(request.request.method).toBe('GET');
    request.flush([]);
    expect(result).toEqual([]);
  });

  it('loads all instructors through the gateway API route', () => {
    let result: unknown;
    api.instructors().subscribe(value => result = value);
    const request = http.expectOne('/api/instructors');
    expect(request.request.method).toBe('GET');
    request.flush([]);
    expect(result).toEqual([]);
  });

  it('creates a course with the selected active instructor and piste ids', () => {
    const command: CreateCourseRequest = {
      name: 'Ski debutant',
      level: 1,
      type: 'INDIVIDUAL',
      support: 'SKI',
      price: 45,
      instructorId: 7,
      pisteId: 12,
    };
    let result: { courseId: string } | undefined;
    api.createCourse(command).subscribe(value => result = value);
    const request = http.expectOne('/api/courses');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(command);
    request.flush({ courseId: 'course-1' });
    expect(result).toEqual({ courseId: 'course-1' });
  });

  it('creates a piste-service instructor', () => {
    let result: unknown;
    api.createInstructor('Nadia Exemple').subscribe(value => result = value);
    const request = http.expectOne('/api/instructors');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ fullName: 'Nadia Exemple' });
    request.flush({ id: 7, fullName: 'Nadia Exemple', active: true });
    expect(result).toEqual({ id: 7, fullName: 'Nadia Exemple', active: true });
  });

  it('looks up an instructor by id through the gateway', () => {
    let result: unknown;
    api.instructor(7).subscribe(value => result = value);
    const request = http.expectOne('/api/instructors/7');
    expect(request.request.method).toBe('GET');
    request.flush({ id: 7, fullName: 'Nadia Exemple', active: true });
    expect(result).toEqual({ id: 7, fullName: 'Nadia Exemple', active: true });
  });

  it('changes the instructor status through the owning service', () => {
    api.updateInstructorStatus(7, false).subscribe();
    const request = http.expectOne('/api/instructors/7/status');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ active: false });
    request.flush({ id: 7, fullName: 'Nadia Exemple', active: false });
  });

  it('updates piste availability while preserving the other piste fields', () => {
    const piste: Piste = {
      id: 12,
      name: 'Verte Nord',
      difficulty: 'GREEN',
      lengthKm: 3.5,
      slopePercent: 12,
      open: true,
    };
    api.updatePiste(piste, false).subscribe();
    const request = http.expectOne('/api/pistes/12');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({
      name: piste.name,
      difficulty: piste.difficulty,
      lengthKm: piste.lengthKm,
      slopePercent: piste.slopePercent,
      open: false,
    });
    request.flush({ ...piste, open: false });
  });

  it('creates a piste through the gateway API route', () => {
    const piste: PisteRequest = {
      name: 'Verte Nord',
      difficulty: 'GREEN',
      lengthKm: 3.5,
      slopePercent: 12,
      open: true,
    };
    api.createPiste(piste).subscribe();
    const request = http.expectOne('/api/pistes');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(piste);
    request.flush({ id: 12, ...piste });
  });

  it('deletes a piste through the gateway API route', () => {
    api.deletePiste(12).subscribe();
    const request = http.expectOne('/api/pistes/12');
    expect(request.request.method).toBe('DELETE');
    request.flush(null);
  });

  it('updates every editable course field through the gateway API route', () => {
    const course: CreateCourseRequest = {
      name: 'Ski avancé',
      level: 3,
      type: 'COLLECTIVE_ADULT',
      support: 'SNOWBOARD',
      price: 55,
      instructorId: 14,
      pisteId: 5,
    };
    api.updateCourse('course-1', course).subscribe();
    const request = http.expectOne('/api/courses/course-1');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual(course);
    request.flush({ courseId: 'course-1', status: 'ACCEPTED' });
  });

  it('archives a course through the CQRS delete route', () => {
    api.archiveCourse('course-1').subscribe();
    const request = http.expectOne('/api/courses/course-1');
    expect(request.request.method).toBe('DELETE');
    request.flush({ courseId: 'course-1', status: 'ACCEPTED' });
  });
});

describe('apiErrorMessage', () => {
  it('explains database/service outages and connection failures', () => {
    expect(apiErrorMessage({ status: 503 })).toContain('base de données');
    expect(apiErrorMessage({ status: 0 })).toContain('injoignable');
  });

  it('keeps the business error returned by the backend', () => {
    expect(apiErrorMessage({
      status: 409,
      error: { message: 'La piste est fermée' },
    })).toBe('La piste est fermée');
  });
});
