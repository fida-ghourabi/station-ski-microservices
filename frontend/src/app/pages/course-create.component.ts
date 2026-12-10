import { CommonModule } from '@angular/common';
import { ChangeDetectorRef, Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { apiErrorMessage, CreateCourseRequest, Piste, StationApiService } from '../station-api.service';

@Component({
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './course-create.component.html',
})
export class CourseCreateComponent implements OnInit {
  private readonly api = inject(StationApiService);
  private readonly changeDetector = inject(ChangeDetectorRef);

  pistes: Piste[] = [];
  pistesLoading = false;
  pistesError = '';
  saving = false;
  error = '';
  acceptedCourseId = '';
  draft: {
    name: string;
    level: number | null;
    type: CreateCourseRequest['type'];
    support: CreateCourseRequest['support'];
    price: number | null;
    instructorId: number | null;
    pisteId: number | null;
  } = {
    name: '',
    level: 1,
    type: 'INDIVIDUAL',
    support: 'SKI',
    price: 45,
    instructorId: null,
    pisteId: null,
  };

  ngOnInit(): void {
    this.loadPistes();
  }

  get openPistes(): Piste[] {
    return this.pistes.filter(piste => piste.open);
  }

  loadPistes(): void {
    this.pistesLoading = true;
    this.pistesError = '';
    this.api.pistes().subscribe({
      next: pistes => {
        this.pistes = pistes;
        this.pistesLoading = false;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.pistes = [];
        this.pistesError = apiErrorMessage(error);
        this.pistesLoading = false;
        this.changeDetector.markForCheck();
      },
    });
  }

  createCourse(formValid: boolean): void {
    if (!formValid || this.saving || this.draft.level === null || this.draft.price === null
      || this.draft.instructorId === null || this.draft.pisteId === null) {
      return;
    }

    const request: CreateCourseRequest = {
      name: this.draft.name.trim(),
      level: this.draft.level,
      type: this.draft.type,
      support: this.draft.support,
      price: this.draft.price,
      instructorId: this.draft.instructorId,
      pisteId: this.draft.pisteId,
    };
    if (!request.name) {
      return;
    }

    this.saving = true;
    this.error = '';
    this.acceptedCourseId = '';
    this.api.createCourse(request).subscribe({
      next: response => {
        this.acceptedCourseId = response.courseId;
        this.saving = false;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.error = apiErrorMessage(error);
        this.saving = false;
        this.changeDetector.markForCheck();
      },
    });
  }
}
