// ── Event types matching server EventType enum ──────────────────────────────
export type EventType = 'SCORE_SUBMITTED';

// ── Generic event received from /topic/updates ──────────────────────────────
export interface Event<T = unknown> {
    type: EventType;
    id?: string;
    data?: T;
}

// ── Auth ─────────────────────────────────────────────────────────────────────
export interface LoginRequest {
    username: string;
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
