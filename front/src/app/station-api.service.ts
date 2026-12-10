import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export type CourseType = 'INDIVIDUAL' | 'COLLECTIVE_CHILDREN' | 'COLLECTIVE_ADULT';
export type SupportType = 'SKI' | 'SNOWBOARD';
export type PisteDifficulty = 'GREEN' | 'BLUE' | 'RED' | 'BLACK';

export interface Course {
  courseId: string;
  name: string;
  level: number;
  type: CourseType;
  support: SupportType;
  price: number;
  instructorId: number;
  pisteId: number | null;
  archived: boolean;
}

export interface Piste {
  id: number;
  name: string;
  difficulty: PisteDifficulty;
  lengthKm: number;
  slopePercent: number;
  open: boolean;
}

export interface Instructor {
  id: number;
  fullName: string;
  active: boolean;
}

export interface CreateCourseRequest {
  name: string;
  level: number;
  type: CourseType;
  support: SupportType;
  price: number;
  instructorId: number;
  pisteId: number;
}

export interface PisteRequest {
  name: string;
  difficulty: PisteDifficulty;
  lengthKm: number;
  slopePercent: number;
  open: boolean;
}

@Injectable({ providedIn: 'root' })
export class StationApiService {
  private readonly http = inject(HttpClient);

  courses(): Observable<Course[]> {
    return this.http.get<Course[]>('/api/courses');
  }

  pistes(): Observable<Piste[]> {
    return this.http.get<Piste[]>('/api/pistes');
  }

  instructors(): Observable<Instructor[]> {
    return this.http.get<Instructor[]>('/api/instructors');
  }

  instructor(id: number): Observable<Instructor> {
    return this.http.get<Instructor>(`/api/instructors/${id}`);
  }

  createInstructor(fullName: string): Observable<Instructor> {
    return this.http.post<Instructor>('/api/instructors', { fullName });
  }

  updateInstructorStatus(id: number, active: boolean): Observable<Instructor> {
    return this.http.put<Instructor>(`/api/instructors/${id}/status`, { active });
  }

  createCourse(course: CreateCourseRequest): Observable<{ courseId: string }> {
    return this.http.post<{ courseId: string }>('/api/courses', course);
  }

  updateCourse(id: string, course: CreateCourseRequest): Observable<{ courseId: string; status: string }> {
    return this.http.put<{ courseId: string; status: string }>(`/api/courses/${id}`, course);
  }

  archiveCourse(id: string): Observable<{ courseId: string; status: string }> {
    return this.http.delete<{ courseId: string; status: string }>(`/api/courses/${id}`);
  }

  createPiste(piste: PisteRequest): Observable<Piste> {
    return this.http.post<Piste>('/api/pistes', piste);
  }

  deletePiste(id: number): Observable<void> {
    return this.http.delete<void>(`/api/pistes/${id}`);
  }

  updatePiste(piste: Piste, open: boolean): Observable<Piste> {
    return this.http.put<Piste>(`/api/pistes/${piste.id}`, {
      name: piste.name,
      difficulty: piste.difficulty,
      lengthKm: piste.lengthKm,
      slopePercent: piste.slopePercent,
      open,
    });
  }
}

export function apiErrorMessage(error: unknown): string {
  if (typeof error === 'object' && error !== null && 'error' in error) {
    const body = error.error;
    if (typeof body === 'object' && body !== null && 'message' in body
      && typeof body.message === 'string') {
      return body.message;
    }
  }

  if (typeof error === 'object' && error !== null && 'status' in error
    && typeof error.status === 'number') {
    const messages: Record<number, string> = {
      0: 'Le serveur est injoignable. Vérifiez que l’interface, la Gateway et les services sont démarrés.',
      400: 'La demande contient des données invalides. Vérifiez les champs saisis.',
      401: 'La Gateway a refusé la clé API. Vérifiez la configuration locale.',
      404: 'La ressource demandée est introuvable.',
      409: 'La règle métier refuse cette opération. Vérifiez l’état du moniteur ou de la piste.',
      429: 'Trop de demandes ont été envoyées. Patientez quelques instants puis réessayez.',
      500: 'Le service a rencontré une erreur interne. Consultez ses journaux.',
      502: 'La Gateway ne reçoit pas de réponse valide du service demandé.',
      503: 'Le service ou sa base de données est temporairement indisponible. Réessayez après son rétablissement.',
      504: 'Le service met trop de temps à répondre. Réessayez dans quelques instants.',
    };
    if (messages[error.status]) {
      return messages[error.status];
    }
    return `La requête a échoué (HTTP ${error.status}). Vérifiez que les microservices sont démarrés.`;
  }

  return 'Une erreur inattendue empêche de communiquer avec les microservices.';
}
