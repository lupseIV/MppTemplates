import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError, tap } from 'rxjs/operators';
import { LoginRequest, LoginResponse } from '../models/models';

/**
 * Base HTTP service — JWT cookie auth.
 * All requests use { withCredentials: true } so the browser sends the cookie automatically.
 */
@Injectable({ providedIn: 'root' })
export class ApiService {

  protected readonly baseUrl = 'http://localhost:8080/api';
  protected readonly http = inject(HttpClient);

  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  loggedIn = signal<boolean>(!!localStorage.getItem('username'));
  username = signal<string | null>(localStorage.getItem('username'));
  // ── Auth ───────────────────────────────────────────────────────────────

  login(req: LoginRequest): Observable<LoginResponse> {
    this.loading.set(true); this.error.set(null);
    return this.http.post<LoginResponse>(
      `${this.baseUrl}/auth/login`, req, { withCredentials: true }
    ).pipe(
      tap(res => {
        this.loading.set(false);
        localStorage.setItem('username', res.username);
        localStorage.setItem('category', res.category);
        this.loggedIn.set(true);
        this.username.set(res.username);
      }),
      catchError(e => this.handleError(e))
    );
  }

  logout(): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(
      `${this.baseUrl}/auth/logout`, {}, { withCredentials: true }
    ).pipe(
      tap(() => {
        localStorage.removeItem('username');
        localStorage.removeItem('category');

        this.loggedIn.set(false);
        this.username.set(null); }),
      catchError(e => this.handleError(e))
    );
  }

  // ── CRUD helpers ───────────────────────────────────────────────────────

  get<T>(path: string): Observable<T> {
    this.loading.set(true); this.error.set(null);
    return this.http.get<T>(`${this.baseUrl}${path}`, { withCredentials: true }).pipe(
      tap(() => this.loading.set(false)),
      catchError(e => this.handleError(e))
    );
  }

  post<T>(path: string, body: unknown): Observable<T> {
    this.loading.set(true); this.error.set(null);
    return this.http.post<T>(`${this.baseUrl}${path}`, body, { withCredentials: true }).pipe(
      tap(() => this.loading.set(false)),
      catchError(e => this.handleError(e))
    );
  }

  put<T>(path: string, body: unknown): Observable<T> {
    this.loading.set(true); this.error.set(null);
    return this.http.put<T>(`${this.baseUrl}${path}`, body, { withCredentials: true }).pipe(
      tap(() => this.loading.set(false)),
      catchError(e => this.handleError(e))
    );
  }

  delete<T>(path: string): Observable<T> {
    this.loading.set(true); this.error.set(null);
    return this.http.delete<T>(`${this.baseUrl}${path}`, { withCredentials: true }).pipe(
      tap(() => this.loading.set(false)),
      catchError(e => this.handleError(e))
    );
  }

  private handleError(err: HttpErrorResponse): Observable<never> {
    this.loading.set(false);
    const message = err.error?.detail ?? err.error?.message ?? err.error?.error ?? err.message ?? 'Unknown error';
    this.error.set(message);
    return throwError(() => new Error(message));
  }
}
