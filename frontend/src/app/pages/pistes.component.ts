import { CommonModule } from '@angular/common';
import { ChangeDetectorRef, Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { apiErrorMessage, Piste, PisteDifficulty, PisteRequest, StationApiService } from '../station-api.service';

@Component({
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './pistes.component.html',
})
export class PistesComponent implements OnInit {
  private readonly api = inject(StationApiService);
  private readonly changeDetector = inject(ChangeDetectorRef);

  pistes: Piste[] = [];
  loading = false;
  error = '';
  actionError = '';
  success = '';
  savingId: number | null = null;
  deletingId: number | null = null;
  creating = false;
  createError = '';
  draft: PisteRequest = {
    name: '',
    difficulty: 'GREEN',
    lengthKm: 1,
    slopePercent: 10,
    open: true,
  };

  readonly difficulties: PisteDifficulty[] = ['GREEN', 'BLUE', 'RED', 'BLACK'];

  ngOnInit(): void {
    this.refresh();
  }

  get openCount(): number {
    return this.pistes.filter(piste => piste.open).length;
  }

  refresh(): void {
    this.loading = true;
    this.error = '';
    this.api.pistes().subscribe({
      next: pistes => {
        this.pistes = pistes;
        this.loading = false;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.pistes = [];
        this.error = apiErrorMessage(error);
        this.loading = false;
        this.changeDetector.markForCheck();
      },
    });
  }

  toggle(piste: Piste): void {
    if (this.savingId !== null || this.deletingId !== null) {
      return;
    }

    this.savingId = piste.id;
    this.actionError = '';
    this.success = '';
    this.api.updatePiste(piste, !piste.open).subscribe({
      next: updated => {
        this.pistes = this.pistes.map(item => item.id === updated.id ? updated : item);
        this.success = `${updated.name} est maintenant ${updated.open ? 'ouverte' : 'fermée'}.`;
        this.savingId = null;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.actionError = apiErrorMessage(error);
        this.savingId = null;
        this.changeDetector.markForCheck();
      },
    });
  }

  createPiste(formValid: boolean): void {
    const request = { ...this.draft, name: this.draft.name.trim() };
    if (!formValid || !request.name || this.creating) {
      return;
    }

    this.creating = true;
    this.createError = '';
    this.actionError = '';
    this.success = '';
    this.api.createPiste(request).subscribe({
      next: piste => {
        this.pistes = [...this.pistes, piste];
        this.draft = {
          name: '',
          difficulty: 'GREEN',
          lengthKm: 1,
          slopePercent: 10,
          open: true,
        };
        this.success = `${piste.name} a été créée.`;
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

  deletePiste(piste: Piste): void {
    if (this.deletingId !== null || this.savingId !== null
      || !window.confirm(`Supprimer définitivement la piste « ${piste.name} » (#${piste.id}) ? Les cours existants peuvent conserver son identifiant.`)) {
      return;
    }

    this.deletingId = piste.id;
    this.actionError = '';
    this.success = '';
    this.api.deletePiste(piste.id).subscribe({
      next: () => {
        this.pistes = this.pistes.filter(item => item.id !== piste.id);
        this.success = `${piste.name} a été supprimée.`;
        this.deletingId = null;
        this.changeDetector.markForCheck();
      },
      error: error => {
        this.actionError = apiErrorMessage(error);
        this.deletingId = null;
        this.changeDetector.markForCheck();
      },
    });
  }
}
