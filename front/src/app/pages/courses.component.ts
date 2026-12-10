import { CommonModule } from '@angular/common';
import { ChangeDetectorRef, Component, ElementRef, OnInit, ViewChild, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import {
  apiErrorMessage,
  Course,
  CreateCourseRequest,
  Instructor,
  Piste,
  StationApiService,
} from '../station-api.service';

@Component({
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './courses.component.html',
})
export class CoursesComponent implements OnInit {
  private readonly api = inject(StationApiService);
  private readonly changeDetector = inject(ChangeDetectorRef);
  @ViewChild('courseEditPanel') private courseEditPanel?: ElementRef<HTMLElement>;

  courses: Course[] = [];
  instructors: Instructor[] = [];
  pistes: Piste[] = [];
  loading = false;
  error = '';
  searchTerm = '';
  showArchived = false;
  referenceLoading = false;
  referenceError = '';
  editingCourse: Course | null = null;
  editDraft: {
    name: string;
    level: number | null;
    type: CreateCourseRequest['type'];
    support: CreateCourseRequest['support'];
    price: number | null;
    instructorId: number | null;
    pisteId: number | null;
  } | null = null;
  editSaving = false;
  editError = '';
  editSuccess = '';
  archivingId: string | null = null;
  actionError = '';
  actionSuccess = '';

  ngOnInit(): void {
    this.refresh();
    this.loadReferences();
  }

  get filteredCourses(): Course[] {
    const query = this.searchTerm.trim().toLocaleLowerCase();
    return this.courses.filter(course => {
      if (!this.showArchived && course.archived) {
        return false;
      }
      if (!query) {
        return true;
      }
      return course.name.toLocaleLowerCase().includes(query)
        || course.courseId.toLocaleLowerCase().includes(query)
        || String(course.instructorId).includes(query)
        || String(course.pisteId ?? '').includes(query);
    });
  }

  get activeInstructors(): Instructor[] {
    return this.instructors.filter(instructor => instructor.active);
  }

  get openPistes(): Piste[] {
    return this.pistes.filter(piste => piste.open);
  }

  loadReferences(): void {
    this.referenceLoading = true;
    this.referenceError = '';
    forkJoin({
      instructors: this.api.instructors(),
      pistes: this.api.pistes(),
    }).subscribe({
      next: references => {
        this.instructors = references.instructors;
        this.pistes = references.pistes;
        this.referenceLoading = false;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.referenceError = apiErrorMessage(error);
        this.referenceLoading = false;
        this.changeDetector.markForCheck();
      },
    });
  }

  refresh(): void {
    this.loading = true;
    this.error = '';
    this.api.courses().subscribe({
      next: courses => {
        this.courses = courses;
        this.loading = false;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.courses = [];
        this.error = apiErrorMessage(error);
        this.loading = false;
        this.changeDetector.markForCheck();
      },
    });
  }

  beginEdit(course: Course): void {
    if (course.archived || this.referenceLoading || this.referenceError) {
      return;
    }
    this.editingCourse = course;
    this.editDraft = {
      name: course.name,
      level: course.level,
      type: course.type,
      support: course.support,
      price: course.price,
      instructorId: course.instructorId,
      pisteId: course.pisteId,
    };
    this.editError = '';
    this.editSuccess = '';
    this.changeDetector.detectChanges();
    this.courseEditPanel?.nativeElement.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  cancelEdit(): void {
    this.editingCourse = null;
    this.editDraft = null;
    this.editError = '';
  }

  saveCourse(formValid: boolean): void {
    if (!formValid || !this.editingCourse || !this.editDraft || this.editSaving
      || this.editDraft.level === null || this.editDraft.price === null
      || this.editDraft.instructorId === null || this.editDraft.pisteId === null) {
      return;
    }

    const request: CreateCourseRequest = {
      name: this.editDraft.name.trim(),
      level: this.editDraft.level,
      type: this.editDraft.type,
      support: this.editDraft.support,
      price: this.editDraft.price,
      instructorId: this.editDraft.instructorId,
      pisteId: this.editDraft.pisteId,
    };
    if (!request.name) {
      return;
    }

    const courseId = this.editingCourse.courseId;
    this.editSaving = true;
    this.editError = '';
    this.editSuccess = '';
    this.api.updateCourse(courseId, request).subscribe({
      next: () => {
        this.courses = this.courses.map(course => course.courseId === courseId
          ? { ...course, ...request }
          : course);
        this.editSuccess = `La modification du cours « ${request.name} » a été acceptée. La projection CQRS peut nécessiter quelques secondes.`;
        this.editSaving = false;
        this.cancelEdit();
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.editError = apiErrorMessage(error);
        this.editSaving = false;
        this.changeDetector.markForCheck();
      },
    });
  }

  archiveCourse(course: Course): void {
    if (course.archived || this.archivingId !== null
      || !window.confirm(`Archiver le cours « ${course.name} » ? Il restera dans l’historique CQRS.`)) {
      return;
    }

    this.archivingId = course.courseId;
    this.actionError = '';
    this.actionSuccess = '';
    this.api.archiveCourse(course.courseId).subscribe({
      next: () => {
        this.courses = this.courses.map(item => item.courseId === course.courseId
          ? { ...item, archived: true }
          : item);
        this.actionSuccess = `Le cours « ${course.name} » a été archivé. Il reste consultable dans l’historique.`;
        this.archivingId = null;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.actionError = apiErrorMessage(error);
        this.archivingId = null;
        this.changeDetector.markForCheck();
      },
    });
  }
}
