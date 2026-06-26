// ══════════════════════════════════════════════════════════════════════════════
// GENERIC EVENT TYPES — for basic CRUD broadcasts (non-game subjects)
// ══════════════════════════════════════════════════════════════════════════════

export type CrudEventType = 'CREATED' | 'UPDATED' | 'DELETED';

export interface CrudEvent<T = unknown> {
    type: CrudEventType;
    id?: string;
    data?: T;
}

// ══════════════════════════════════════════════════════════════════════════════
// GAME EVENT TYPES — matching MainService.broadcast() calls
// ══════════════════════════════════════════════════════════════════════════════

export type GameEventType =
    | 'PLAYER_JOINED'       // data: alias (string)
    | 'AWAITING_CONFIG'     // data: gameId (number) — Pattern C
    | 'CONFIG_SUBMITTED'    // data: alias (string)
    | 'GAME_STARTED'        // data: gameId (number)
    | 'MOVE_MADE'           // data: MoveResult
    | 'ROUND_REVEAL'        // data: Choice[] — Pattern B (simultaneous)
    | 'GAME_OVER'           // data: GameOver
    | 'HAND_DEALT'
  |'BOAT_POSITIONS';         // data: ConfigItem[] — Pattern D (private, via /topic/updates/{alias})

export interface GameEvent<T = unknown> {
    type: GameEventType;
    data: T;
}

// ══════════════════════════════════════════════════════════════════════════════
// UNIFIED EVENT — use this as the WS signal type
// ══════════════════════════════════════════════════════════════════════════════

export type EventType = CrudEventType | GameEventType;

export interface Event<T = unknown> {
    type: EventType;
    id?: string;
    data?: T;
}

// ══════════════════════════════════════════════════════════════════════════════
// AUTH
// ══════════════════════════════════════════════════════════════════════════════

export interface LoginRequest {
    username: string;
    password: string;
}

export interface LoginResponse {
    username: string;
    message: string;
}

// ══════════════════════════════════════════════════════════════════════════════
// SPRING RFC 7807 ProblemDetail
// ══════════════════════════════════════════════════════════════════════════════

export interface ProblemDetail {
    type: string;
    title: string;
    status: number;
    detail: string;
    instance?: string;
    [key: string]: unknown;
}

// ══════════════════════════════════════════════════════════════════════════════
// GAME DTOs — matching backend MainService + StatsService records
// ══════════════════════════════════════════════════════════════════════════════

// ── MainService.MoveResultDto ───────────────────────────────────────────────
export interface MoveResult {
    gameId: number;
    alias: string;
    row: number | null;
    col: number | null;
    value: string | null;
    result: string;
    points: number;
    message: string;
    nextTurn: string;
    currentRound: number;
}

// ── MainService.GameOverDto ─────────────────────────────────────────────────
export interface GameOver {
    gameId: number;
    winner: string;
    totalPoints: number;
}

// ── MainService.JoinResultDto ───────────────────────────────────────────────
export interface JoinResult {
    gameId: number;
    started: boolean;
    playersJoined: number;
    playersRequired: number;
}

// ── StatsService.GameSummaryDto ─────────────────────────────────────────────
export interface GameSummary {
    gameId: number;
    winner: string;
    totalPoints: number;
    duration: number;
    won: boolean;
    choices: ChoiceDto[];
    config: PositionDto[];
}

// ── StatsService.ChoiceDto ──────────────────────────────────────────────────
export interface ChoiceDto {
    row: number;
    col: number;
    value: string | null;
    extraValue: string | null;
    result: string;
    points: number;
}

// ── StatsService.PositionDto ────────────────────────────────────────────────
export interface PositionDto {
    row: number;
    col: number;
    owner: string;
    label: string | null;
}

// ── StatsService.RoundDto ───────────────────────────────────────────────────
export interface RoundDto {
    roundNumber: number;
    roundData: string | null;
    points: number;
    completed: boolean;
    choices: ChoiceDto[];
}

// ── StatsService.LeaderboardEntryDto ────────────────────────────────────────
export interface LeaderboardEntryDto {
    alias: string;
    totalPoints: number;
    duration: number;
    attempts: number;
}

// ── ConfigItem (from ConfigService.dealToPlayer) ────────────────────────────
export interface ConfigItem {
    id: number;
    value: string;
    numericValue: number | null;
    owner: string;
    used: boolean;
    order: number;
}

// ── Game status matching GameStatus enum ────────────────────────────────────
export type GameStatus = 'WAITING' | 'CONFIGURING' | 'IN_PROGRESS' | 'FINISHED' | 'CANCELLED';

// ── Game entity (returned by createGame / joinGame) ─────────────────────────
export interface Game {
    id: number;
    status: GameStatus;
    boardSize: number;
    player1: number;
    player2: number;
    totalRounds: number;
    currentRound: number;
    currentTurn: string | null;
    maxAttempts: number | null;
    winner: string | null;
}
