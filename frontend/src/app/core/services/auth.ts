import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { AuthResponse, LoginRequest, SessionUser } from '../models/auth.model';
import { storage } from '../utils/storage';

const TOKEN_KEY = 'infojobs_token';
const USER_KEY = 'infojobs_user';
const EXPIRES_AT_KEY = 'infojobs_expires_at';

/**
 * Autenticação no cliente.
 *
 * O estado vive em signals: os componentes leem `currentUser()` e reagem
 * automaticamente. O token é considerado válido apenas enquanto não passa
 * do `expiresIn` informado pelo backend — antes, `isLoggedIn()` só checava
 * se a string existia, mantendo o usuário "logado" com token expirado.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);

  private readonly session = signal<SessionUser | null>(this.restoreSession());

  readonly currentUser = this.session.asReadonly();
  readonly isAuthenticated = computed(() => this.session() !== null);

  login(credentials: LoginRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/auth/login', credentials)
      .pipe(tap((response) => this.persistSession(response)));
  }

  logout(): void {
    storage.remove(TOKEN_KEY);
    storage.remove(USER_KEY);
    storage.remove(EXPIRES_AT_KEY);
    this.session.set(null);
  }

  getToken(): string | null {
    if (!this.isAuthenticated()) {
      return null;
    }
    return storage.get(TOKEN_KEY);
  }

  hasRole(role: string): boolean {
    return this.session()?.role === role;
  }

  private persistSession(response: AuthResponse): void {
    const expiresInSeconds = response.expiresIn > 0 ? response.expiresIn : 3600;
    const expiresAt = Date.now() + expiresInSeconds * 1000;

    storage.set(TOKEN_KEY, response.token);
    storage.set(EXPIRES_AT_KEY, String(expiresAt));
    storage.set(
      USER_KEY,
      JSON.stringify({
        id: response.id,
        email: response.email,
        name: response.name,
        role: response.role,
      } satisfies SessionUser),
    );

    this.session.set({
      id: response.id,
      email: response.email,
      name: response.name,
      role: response.role,
    });
  }

  private restoreSession(): SessionUser | null {
    const token = storage.get(TOKEN_KEY);
    const rawUser = storage.get(USER_KEY);
    const expiresAt = Number(storage.get(EXPIRES_AT_KEY) ?? 0);

    if (!token || !rawUser) {
      return null;
    }

    if (expiresAt > 0 && Date.now() >= expiresAt) {
      this.logout();
      return null;
    }

    try {
      return JSON.parse(rawUser) as SessionUser;
    } catch {
      this.logout();
      return null;
    }
  }
}
