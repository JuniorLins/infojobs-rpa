export interface LoginRequest {
  email: string;
  password: string;
}

/** Resposta de POST /api/auth/login (expiresIn em segundos). */
export interface AuthResponse {
  token: string;
  tokenType: string;
  id: string;
  email: string;
  name: string | null;
  role: string;
  expiresIn: number;
}

/** Dados do usuário mantidos no cliente (nunca inclui senha). */
export interface SessionUser {
  id: string;
  email: string;
  name: string | null;
  role: string;
}
