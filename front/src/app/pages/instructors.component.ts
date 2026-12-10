import { CommonModule } from '@angular/common';
import { ChangeDetectorRef, Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { apiErrorMessage, Instructor, StationApiService } from '../station-api.service';

@Component({
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './instructors.component.html',
})
export class InstructorsComponent implements OnInit {
  private readonly api = inject(StationApiService);
  private readonly changeDetector = inject(ChangeDetectorRef);

  fullName = '';
  createdInstructor: Instructor | null = null;
  creating = false;
  createError = '';
  createSuccess = '';

  lookupId: number | null = null;
  instructor: Instructor | null = null;
  lookupLoading = false;
  lookupError = '';
  statusSaving = false;
  statusError = '';
  instructors: Instructor[] = [];
  listLoading = false;
  listError = '';

  ngOnInit(): void {
    this.refreshInstructors();
  }

  refreshInstructors(): void {
    this.listLoading = true;
    this.listError = '';
    this.api.instructors().subscribe({
      next: instructors => {
        this.instructors = instructors;
        this.listLoading = false;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.instructors = [];
        this.listError = apiErrorMessage(error);
        this.listLoading = false;
        this.changeDetector.markForCheck();
      },
    });
  }

  createInstructor(formValid: boolean): void {
    const fullName = this.fullName.trim();
    if (!formValid || !fullName || this.creating) {
      return;
    }

    this.creating = true;
    this.createError = '';
    this.createSuccess = '';
    this.api.createInstructor(fullName).subscribe({
      next: instructor => {
        this.createdInstructor = instructor;
        this.instructor = instructor;
        this.lookupId = instructor.id;
        this.instructors = [...this.instructors, instructor]
          .sort((left, right) => left.id - right.id);
        this.fullName = '';
        this.createSuccess = `Moniteur créé. Son identifiant est #${instructor.id}.`;
        this.creating = false;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.createError = apiErrorMessage(error);
        this.creating = false;
        this.changeDetector.markForCheck();
      },
    });
  }

  findInstructor(formValid: boolean): void {
    if (!formValid || this.lookupId === null || this.lookupLoading) {
      return;
    }

    this.lookupLoading = true;
    this.lookupError = '';
    this.statusError = '';
    this.api.instructor(this.lookupId).subscribe({
      next: instructor => {
        this.instructor = instructor;
        this.lookupLoading = false;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.instructor = null;
        this.lookupError = apiErrorMessage(error);
        this.lookupLoading = false;
        this.changeDetector.markForCheck();
      },
    });
  }

  toggleStatus(): void {
    if (!this.instructor || this.statusSaving) {
      return;
    }

    this.statusSaving = true;
    this.statusError = '';
    this.api.updateInstructorStatus(this.instructor.id, !this.instructor.active).subscribe({
      next: instructor => {
        this.instructor = instructor;
        this.instructors = this.instructors.map(item => item.id === instructor.id ? instructor : item);
        this.statusSaving = false;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.statusError = apiErrorMessage(error);
        this.statusSaving = false;
        this.changeDetector.markForCheck();
      },
    });
  }
}
