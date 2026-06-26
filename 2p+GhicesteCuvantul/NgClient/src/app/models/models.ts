// ── Event types matching server EventType enum ──────────────────────────────
export type EventType = 'GAME_WORDS_REGISTERED' | 'GAME_START' | 'GAME_CORRECT_GUESS' | 'NEW_ROUND_EVENT' | 'NEXT_TURN_EVENT' | 'GAME_OVER';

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

// ── Example DTO — replace with your exam entities ────────────────────────────
// export interface ItemDto {
//     id: number;
//     name: string;
// }
export interface GameStatusDto {
  status: 'NOT_STARTED' | 'PLAYING' | 'FINISHED';
  activePlayers: string[];
  winner?: string;
  scores?: Record<string, number>;
}

export interface GameStartPayload {
  players: string[];
  words?: Record<string, string>;
}

export interface GameSetupPayload {
  username: string;
  word: string;
}
export interface WordSubmit {
  message: string;
}
export interface CorrectGuessEvent{
  guessed: string;
  word: string;
  guesser: string;
  scores: Record<string, number>;
}
export interface NextTurnEvent {
  username: string;
}
export interface GameOverEvent {
  winner: string;
  scores: Record<string, number>;
}
