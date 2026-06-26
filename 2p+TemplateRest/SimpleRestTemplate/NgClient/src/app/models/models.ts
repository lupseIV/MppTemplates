// ── Event types ─────────────────────────────────────────────────────────────

export type CrudEventType = 'CREATED' | 'UPDATED' | 'DELETED';

export type GameEventType =
    | 'PLAYER_JOINED'
    | 'GAME_STARTED'
    | 'MOVE_MADE'
    | 'ROUND_REVEAL'
    | 'GAME_OVER'
    | 'HAND_DEALT';

export type EventType = CrudEventType | GameEventType;

export interface Event<T = unknown> {
    type: EventType;
    id?: string;
    data?: T;
}

// ── Auth ────────────────────────────────────────────────────────────────────

export interface LoginRequest {
    username: string;
    password: string;
}

export interface LoginResponse {
    username: string;
    message: string;
}

// ── Game DTOs ───────────────────────────────────────────────────────────────

export interface MoveResult {
    gameId: number;
    alias: string;
    value: string | null;
    result: string;
    points: number;
    message: string;
    nextTurn: string;
    currentRound: number;
    [key: string]: unknown;  // subject-specific extra fields
}

export interface GameOver {
    gameId: number;
    winner: string;
    scores: Record<string, number>;
}

export interface ChoiceDto {
    value: string | null;
    extraValue: string | null;
    result: string;
    points: number;
}

export interface RoundDto {
    roundNumber: number;
    roundData: string | null;
    points: number;
    completed: boolean;
    choices: ChoiceDto[];
}

export interface GameSummary {
    gameId: number;
    winner: string;
    totalPoints: number;
    duration: number;
    won: boolean;
    choices: ChoiceDto[];
}

export interface ConfigItem {
    id: number;
    value: string;
    numericValue: number | null;
    owner: string;
    used: boolean;
    order: number;
}

// ── Game status ─────────────────────────────────────────────────────────────

export type GameStatus = 'WAITING' | 'IN_PROGRESS' | 'FINISHED' | 'CANCELLED';

export interface Game {
    id: number;
    status: GameStatus;
    totalRounds: number;
    currentRound: number;
    currentTurn: string | null;
    winner: string | null;
}
