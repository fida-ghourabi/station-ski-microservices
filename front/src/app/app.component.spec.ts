import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { describe, expect, it } from 'vitest';
import { AppComponent } from './app.component';

describe('AppComponent', () => {
  it('shows navigation links for the separate management pages', () => {
    TestBed.configureTestingModule({
      imports: [AppComponent],
      providers: [provideRouter([])],
    });
    const fixture = TestBed.createComponent(AppComponent);
    fixture.detectChanges();

    const links = Array.from(fixture.nativeElement.querySelectorAll('nav a')) as HTMLAnchorElement[];
    expect(links.map(link => link.textContent?.trim())).toEqual([
      "⌂Vue d'ensemble",
      '▤Cours',
      '⌁Pistes',
      '♙Moniteurs',
    ]);
    expect(links.map(link => link.getAttribute('href'))).toEqual([
      '/dashboard',
      '/courses',
      '/pistes',
      '/instructors',
    ]);
  });
});
