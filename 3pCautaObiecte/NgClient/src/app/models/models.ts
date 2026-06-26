// ── Event types matching server EventType enum ──────────────────────────────
export type EventType = 'JOINED' | 'GAME_START' | 'ROUND_RESULT' | 'GAME_FINISHED';

// ── Generic event received from /topic/updates ──────────────────────────────
export interface Event<T = unknown> {
    type: EventType;
    id?: string;
    data?: T;
}

// ── Auth ─────────────────────────────────────────────────────────────────────
export interface LoginRequest {
    username: string;
    password: string;
}

export interface LoginResponse {
    username: string;
    message: string;
}

// ── Spring RFC 7807 ProblemDetail ────────────────────────────────────────────
export interface ProblemDetail {
    type: string;
    title: string;
    status: number;
    detail: string;
    instance?: string;
    [key: string]: unknown;
}

// ── Config (join game) ──────────────────────────────────────────────────────
export interface NewConfigRequest {
  username: string;
  positions: number[];
}

export interface GameDto {
  gameId: number;
  status: string;
  players: string[];
}

// ── Game start ──────────────────────────────────────────────────────────────
export interface GameStartDto {
  gameId: number;
  players: string[];
  boards: { [username: string]: string };
  currentRound: number;
}

// ── Guess ───────────────────────────────────────────────────────────────────
export interface GuessRequest {
  gameId: number;
  guesserUsername: string;
  targetUsername: string;
  position: number;
}

export interface GuessResultDto {
  guesser: string;
  target: string;
  position: number;
  mark: string;   // "O", "N", "C"
  points: number;
}

export interface ScoreDto {
  username: string;
  totalPoints: number;
}

export interface RoundResultDto {
  gameId: number;
  round: number;
  boards: { [username: string]: string };
  guesses: GuessResultDto[];
  finished: boolean;
  finalScores: ScoreDto[] | null;
}
