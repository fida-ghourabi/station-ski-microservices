import { CommonModule } from '@angular/common';
import { ChangeDetectorRef, Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { apiErrorMessage, Course, Piste, StationApiService } from '../station-api.service';

@Component({
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './dashboard.component.html',
})
export class DashboardComponent implements OnInit {
  private readonly api = inject(StationApiService);
  private readonly changeDetector = inject(ChangeDetectorRef);

  courses: Course[] | null = null;
  pistes: Piste[] | null = null;
  coursesError = '';
  pistesError = '';
  loadingCourses = false;
  loadingPistes = false;

  ngOnInit(): void {
    this.refresh();
  }

  get openPistes(): number | null {
    return this.pistes?.filter(piste => piste.open).length ?? null;
  }

  refresh(): void {
    this.loadCourses();
    this.loadPistes();
  }

  loadCourses(): void {
    this.loadingCourses = true;
    this.coursesError = '';
    this.api.courses().subscribe({
      next: courses => {
        this.courses = courses;
        this.loadingCourses = false;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.courses = null;
        this.coursesError = apiErrorMessage(error);
        this.loadingCourses = false;
        this.changeDetector.markForCheck();
      },
    });
  }

  loadPistes(): void {
    this.loadingPistes = true;
    this.pistesError = '';
    this.api.pistes().subscribe({
      next: pistes => {
        this.pistes = pistes;
        this.loadingPistes = false;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.pistes = null;
        this.pistesError = apiErrorMessage(error);
        this.loadingPistes = false;
        this.changeDetector.markForCheck();
      },
    });
  }
}
