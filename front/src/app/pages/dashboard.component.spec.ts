import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { describe, expect, it } from 'vitest';
import { DashboardComponent } from './dashboard.component';

describe('DashboardComponent', () => {
  it('keeps the pistes panel usable when the Courses service is unavailable', async () => {
    TestBed.configureTestingModule({
      imports: [DashboardComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    const fixture = TestBed.createComponent(DashboardComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();

    http.expectOne('/api/courses').flush(
      { message: 'Base de données du service Cours indisponible' },
      { status: 503, statusText: 'Service Unavailable' },
    );
    http.expectOne('/api/pistes').flush([{
      id: 8,
      name: 'Verte Nord',
      difficulty: 'GREEN',
      lengthKm: 3.5,
      slopePercent: 12,
      open: true,
    }]);
    await fixture.whenStable();
    fixture.detectChanges(false);

    expect(fixture.nativeElement.textContent).toContain('Service Cours indisponible');
    expect(fixture.nativeElement.textContent).toContain('Verte Nord');
    expect(fixture.nativeElement.textContent).toContain('Base de données du service Cours');
    http.verify();
  });
});
