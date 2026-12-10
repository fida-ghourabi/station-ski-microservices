import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { Course } from '../station-api.service';
import { CoursesComponent } from './courses.component';

describe('CoursesComponent', () => {
  afterEach(() => vi.restoreAllMocks());

  it('searches and updates a course through the CQRS API', async () => {
    TestBed.configureTestingModule({
      imports: [CoursesComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const fixture = TestBed.createComponent(CoursesComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();

    const course: Course = {
      courseId: 'course-1',
      name: 'Ski débutant',
      level: 1,
      type: 'INDIVIDUAL',
      support: 'SKI',
      price: 45,
      instructorId: 12,
      pisteId: 3,
      archived: false,
    };
    http.expectOne('/api/courses').flush([course]);
    http.expectOne('/api/instructors').flush([{
      id: 12,
      fullName: 'Nadia Exemple',
      active: true,
    }]);
    http.expectOne('/api/pistes').flush([{
      id: 3,
      name: 'Verte Nord',
      difficulty: 'GREEN',
      lengthKm: 3.5,
      slopePercent: 12,
      open: true,
    }]);
    await fixture.whenStable();

    fixture.componentInstance.searchTerm = 'débutant';
    expect(fixture.componentInstance.filteredCourses).toEqual([course]);
    const originalScrollIntoView = HTMLElement.prototype.scrollIntoView;
    const scrollIntoView = vi.fn();
    HTMLElement.prototype.scrollIntoView = scrollIntoView;
    try {
      fixture.nativeElement.querySelector('.course-actions button').click();
      expect(fixture.nativeElement.querySelector('.course-edit-panel')).not.toBeNull();
      expect(scrollIntoView).toHaveBeenCalledOnce();
    } finally {
      HTMLElement.prototype.scrollIntoView = originalScrollIntoView;
    }
    fixture.componentInstance.editDraft!.name = 'Ski avancé';
    fixture.componentInstance.editDraft!.level = 3;
    fixture.componentInstance.saveCourse(true);

    const request = http.expectOne('/api/courses/course-1');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({
      name: 'Ski avancé',
      level: 3,
      type: 'INDIVIDUAL',
      support: 'SKI',
      price: 45,
      instructorId: 12,
      pisteId: 3,
    });
    request.flush({ courseId: 'course-1', status: 'ACCEPTED' });
    await fixture.whenStable();

    expect(fixture.componentInstance.courses[0].name).toBe('Ski avancé');
    expect(fixture.componentInstance.courses[0].level).toBe(3);
    http.verify();
  });

  it('archives a course and hides it unless archived history is requested', async () => {
    TestBed.configureTestingModule({
      imports: [CoursesComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const fixture = TestBed.createComponent(CoursesComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();

    const course: Course = {
      courseId: 'course-1',
      name: 'Ski débutant',
      level: 1,
      type: 'INDIVIDUAL',
      support: 'SKI',
      price: 45,
      instructorId: 12,
      pisteId: 3,
      archived: false,
    };
    http.expectOne('/api/courses').flush([course]);
    http.expectOne('/api/instructors').flush([]);
    http.expectOne('/api/pistes').flush([]);
    await fixture.whenStable();
    vi.spyOn(window, 'confirm').mockReturnValue(true);

    fixture.componentInstance.archiveCourse(course);
    const request = http.expectOne('/api/courses/course-1');
    expect(request.request.method).toBe('DELETE');
    request.flush({ courseId: 'course-1', status: 'ACCEPTED' });
    await fixture.whenStable();

    expect(fixture.componentInstance.filteredCourses).toEqual([]);
    fixture.componentInstance.showArchived = true;
    expect(fixture.componentInstance.filteredCourses[0].archived).toBe(true);
    http.verify();
  });
});
