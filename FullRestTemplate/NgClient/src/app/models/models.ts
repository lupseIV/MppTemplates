// ============================================================
// Exam DTOs — define interfaces here matching your server JSON
// ============================================================
//
// Rules:
//  - Field names must match JSON keys returned by @RestController
//  - Use number for Long/Integer, string for String, boolean for Boolean
//
// Example:
// export interface Player { id: number; username: string; score: number; }
// export interface GameState { round: number; status: string; players: Player[]; }

// ============================================================
// WebSocket message types — match what server broadcasts
// ============================================================
//
// Standard message wrapper (optional — define if server uses a consistent shape):
// export interface WsMessage<T = unknown> { type: string; data: T; }
//
// Example topic payloads:
// export interface ClassamentEntry { username: string; score: number; rank: number; }
// export interface RoundResult { round: number; submissions: Record<string, string>; winner?: string; }

// ============================================================
// Spring RFC 7807 ProblemDetail — matches GlobalExceptionHandler
// ============================================================
export interface ProblemDetail {
  type: string;
  title: string;
  status: number;
  detail: string;
  instance?: string;
  [key: string]: unknown;
}
