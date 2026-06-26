export interface ProblemDetail {
  type: string;
  title: string;
  status: number;
  detail: string;
  instance?: string;
  [key: string]: unknown;
}

export interface LoginResponse {
  username: string;
  success: boolean;
}

export interface GameDto {
  gameId: string;
  player1Id: string;
  player1Username: string;
  player2Id: string;
  player2Username: string;
  player1PlanePosition: string | null;
  player2PlanePosition: string | null;
  winnerId: string | null;
  winnerUsername: string | null;
  state: string;
}

// ── WebSocket message payloads ─────────────────────────────────────────────

export interface WsNotify {
  type: string;
  msg: string;
}

export interface WsGameStart {
  type: string;
  opponent: string;
  myPlane: string;   // "row,col"
  firstTurn: string;
}

export interface WsGuessResult {
  type: string;
  guesser: string;
  row: number;
  col: number;
  hit: boolean;
  nextTurn: string;
}

export interface WsGameEnd {
  type: string;
  winner: string;
}
