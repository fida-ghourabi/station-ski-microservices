import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { PistesComponent } from './pistes.component';

describe('PistesComponent', () => {
  afterEach(() => vi.restoreAllMocks());

  it('keeps the persisted state and shows an error when the update fails', async () => {
    TestBed.configureTestingModule({
      imports: [PistesComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(PistesComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();

    const piste = {
      id: 8,
      name: 'Verte Nord',
      difficulty: 'GREEN' as const,
      lengthKm: 3.5,
      slopePercent: 12,
      open: true,
    };
    http.expectOne('/api/pistes').flush([piste]);
    await fixture.whenStable();

    fixture.componentInstance.toggle(piste);
    http.expectOne('/api/pistes/8').flush(
      { message: 'Base de données du service Piste indisponible' },
      { status: 503, statusText: 'Service Unavailable' },
    );
    await fixture.whenStable();
    fixture.detectChanges(false);

    expect(fixture.componentInstance.pistes[0].open).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Action sur la piste impossible');
    expect(fixture.nativeElement.textContent).toContain('Base de données du service Piste indisponible');
    http.verify();
  });

  it('creates a piste and adds the API response to the list', async () => {
    TestBed.configureTestingModule({
      imports: [PistesComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(PistesComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne('/api/pistes').flush([]);

    fixture.componentInstance.draft = {
      name: '  Verte Nord  ',
      difficulty: 'GREEN',
      lengthKm: 3.5,
      slopePercent: 12,
      open: true,
    };
    fixture.componentInstance.createPiste(true);
    const request = http.expectOne('/api/pistes');
    expect(request.request.method).toBe('POST');
    expect(request.request.body.name).toBe('Verte Nord');
    request.flush({
      id: 8,
      name: 'Verte Nord',
      difficulty: 'GREEN',
      lengthKm: 3.5,
      slopePercent: 12,
      open: true,
    });
    await fixture.whenStable();

    expect(fixture.componentInstance.pistes.map(piste => piste.id)).toEqual([8]);
    http.verify();
  });

  it('deletes a piste only after confirmation', async () => {
    TestBed.configureTestingModule({
      imports: [PistesComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(PistesComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    const piste = {
      id: 8,
      name: 'Verte Nord',
      difficulty: 'GREEN' as const,
      lengthKm: 3.5,
      slopePercent: 12,
      open: true,
    };
    http.expectOne('/api/pistes').flush([piste]);
    vi.spyOn(window, 'confirm').mockReturnValue(true);

    fixture.componentInstance.deletePiste(piste);
    const request = http.expectOne('/api/pistes/8');
    expect(request.request.method).toBe('DELETE');
    request.flush(null);
    await fixture.whenStable();

    expect(fixture.componentInstance.pistes).toEqual([]);
    http.verify();
  });
});
