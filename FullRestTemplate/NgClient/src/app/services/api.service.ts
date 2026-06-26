import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError, tap } from 'rxjs/operators';

/**
 * Base HTTP service for REST calls with JWT cookie authentication.
 *
 * ── JWT COOKIE AUTH ──────────────────────────────────────────────────────────
 *   All requests use { withCredentials: true } so the browser sends the
 *   HTTP-only "jwt" cookie automatically. No Authorization header needed.
 *
 *   Login flow:
 *     1. Call apiService.login(username, password)
 *     2. Server responds with Set-Cookie: jwt=...; HttpOnly
 *     3. All subsequent requests include the cookie automatically
 *     4. Call apiService.logout() to clear the cookie
 *
 * ── EXTENDING ────────────────────────────────────────────────────────────────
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

  /** True after a successful login (cookie is set by the browser). */
  readonly loggedIn = signal(false);

  /** The username of the logged-in user. */
  readonly username = signal<string | null>(null);

  // ── Authentication ─────────────────────────────────────────────────────

  /**
   * POST /api/auth/login — authenticates and sets the JWT HTTP-only cookie.
   * The browser stores and sends the cookie automatically after this.
   */
  login(username: string, password: string): Observable<{ username: string; message: string }> {
    this.loading.set(true);
    this.error.set(null);
    return this.http.post<{ username: string; message: string }>(
      `${this.baseUrl}/auth/login`,
      { username, password },
      { withCredentials: true }
    ).pipe(
      tap(res => {
        this.loading.set(false);
        this.loggedIn.set(true);
        this.username.set(res.username);
      }),
      catchError(e => this.handleError(e))
    );
  }

  /**
   * POST /api/auth/logout — clears the JWT cookie.
   */
  logout(): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(
      `${this.baseUrl}/auth/logout`,
      {},
      { withCredentials: true }
    ).pipe(
      tap(() => {
        this.loggedIn.set(false);
        this.username.set(null);
      }),
      catchError(e => this.handleError(e))
    );
  }

  // ── CRUD helpers — all include withCredentials for cookie auth ─────────

  protected get<T>(path: string): Observable<T> {
    this.loading.set(true); this.error.set(null);
    return this.http.get<T>(`${this.baseUrl}${path}`, { withCredentials: true }).pipe(
      tap(() => this.loading.set(false)),
      catchError(e => this.handleError(e))
    );
  }

  protected post<T>(path: string, body: unknown): Observable<T> {
    this.loading.set(true); this.error.set(null);
    return this.http.post<T>(`${this.baseUrl}${path}`, body, { withCredentials: true }).pipe(
      tap(() => this.loading.set(false)),
      catchError(e => this.handleError(e))
    );
  }

  protected put<T>(path: string, body: unknown): Observable<T> {
    this.loading.set(true); this.error.set(null);
    return this.http.put<T>(`${this.baseUrl}${path}`, body, { withCredentials: true }).pipe(
      tap(() => this.loading.set(false)),
      catchError(e => this.handleError(e))
    );
  }

  protected delete<T>(path: string): Observable<T> {
    this.loading.set(true); this.error.set(null);
    return this.http.delete<T>(`${this.baseUrl}${path}`, { withCredentials: true }).pipe(
      tap(() => this.loading.set(false)),
      catchError(e => this.handleError(e))
    );
  }

  private handleError(err: HttpErrorResponse): Observable<never> {
    this.loading.set(false);
    const message: string = err.error?.detail ?? err.error?.message ?? err.error?.error ?? err.message ?? 'Unknown error';
    this.error.set(message);
    console.error(`[ApiService] HTTP ${err.status}: ${message}`, err);
    return throwError(() => new Error(message));
  }
}
