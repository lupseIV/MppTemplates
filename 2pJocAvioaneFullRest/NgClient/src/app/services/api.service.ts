import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError, tap } from 'rxjs/operators';

/**
 * Base HTTP service for REST calls. Extend this for each resource in your exam.
 *
 *   @Injectable({ providedIn: 'root' })
 *   export class GameService extends ApiService {
 *     getPlayers(): Observable<Player[]> { return this.get<Player[]>('/players'); }
 *     addConfig(cfg: ConfigDto): Observable<ConfigDto> { return this.post('/configurations', cfg); }
 *   }
 */
@Injectable({ providedIn: 'root' })
export class ApiService {

  protected readonly baseUrl = 'http://localhost:8080/api';
  protected readonly http = inject(HttpClient);

  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  protected get<T>(path: string): Observable<T> {
    this.loading.set(true); this.error.set(null);
    return this.http.get<T>(`${this.baseUrl}${path}`).pipe(
      tap(() => this.loading.set(false)),
      catchError(e => this.handleError(e))
    );
  }

  protected post<T>(path: string, body: unknown): Observable<T> {
    this.loading.set(true); this.error.set(null);
    return this.http.post<T>(`${this.baseUrl}${path}`, body).pipe(
      tap(() => this.loading.set(false)),
      catchError(e => this.handleError(e))
    );
  }

  protected put<T>(path: string, body: unknown): Observable<T> {
    this.loading.set(true); this.error.set(null);
    return this.http.put<T>(`${this.baseUrl}${path}`, body).pipe(
      tap(() => this.loading.set(false)),
      catchError(e => this.handleError(e))
    );
  }

  protected delete<T>(path: string): Observable<T> {
    this.loading.set(true); this.error.set(null);
    return this.http.delete<T>(`${this.baseUrl}${path}`).pipe(
      tap(() => this.loading.set(false)),
      catchError(e => this.handleError(e))
    );
  }

  private handleError(err: HttpErrorResponse): Observable<never> {
    this.loading.set(false);
    const message: string = err.error?.detail ?? err.error?.message ?? err.message ?? 'Unknown error';
    this.error.set(message);
    console.error(`[ApiService] HTTP ${err.status}: ${message}`, err);
    return throwError(() => new Error(message));
  }
}
