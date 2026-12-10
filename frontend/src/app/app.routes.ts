import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    redirectTo: 'dashboard',
  },
  {
    path: 'dashboard',
    title: 'Vue d’ensemble · Station Ski',
    loadComponent: () => import('./pages/dashboard.component').then(module => module.DashboardComponent),
  },
  {
    path: 'courses/new',
    title: 'Créer un cours · Station Ski',
    loadComponent: () => import('./pages/course-create.component').then(module => module.CourseCreateComponent),
  },
  {
    path: 'courses',
    title: 'Cours · Station Ski',
    loadComponent: () => import('./pages/courses.component').then(module => module.CoursesComponent),
  },
  {
    path: 'pistes',
    title: 'Pistes · Station Ski',
    loadComponent: () => import('./pages/pistes.component').then(module => module.PistesComponent),
  },
  {
    path: 'instructors',
    title: 'Moniteurs · Station Ski',
    loadComponent: () => import('./pages/instructors.component').then(module => module.InstructorsComponent),
  },
  {
    path: '**',
    title: 'Page introuvable · Station Ski',
    loadComponent: () => import('./pages/not-found.component').then(module => module.NotFoundComponent),
  },
];
