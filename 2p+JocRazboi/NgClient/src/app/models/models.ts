// ── Event types matching server EventType enum ──────────────────────────────
export type EventType = 'GAME_START' | 'GAME_OVER'| 'ROUND_COMPLETE' | 'UPDATED';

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
  playerCards: Record<string, string[]>; // username -> cards dealt
}
export interface RoundResultPayload {
  roundChoices: Record<string, string>;
  roundWinner: string;
  currentScores: Record<string, number>;
  isGameOver: boolean;
  finalWinner: string | null;
}
