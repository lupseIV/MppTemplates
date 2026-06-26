
export type GameEventType =
    | 'NEW_GRADE'
  |'FULLY_GRADED_JUMP'
    ;

export interface GameEvent<T = unknown> {
    type: GameEventType;
    data: T;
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
    category: string;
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
