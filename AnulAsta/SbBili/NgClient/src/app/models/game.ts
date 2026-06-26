export type GameStatus = 'WAITING' | 'CONFIGURING' | 'IN_PROGRESS' | 'FINISHED' | 'CANCELLED';

export interface Game {
    id: number;
    status: GameStatus;
    boardSize: number;
    totalRounds: number;
    currentRound: number;
    currentTurn: string | null;
    maxAttempts: number | null;
    winner: string | null;
}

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

export interface GameOver {
    gameId: number;
    winner: string;
    totalPoints: number;
}

export interface JoinResult {
    gameId: number;
    started: boolean;
    playersJoined: number;
    playersRequired: number;
}

export interface ConfigItem {
    id: number;
    value: string;
    numericValue: number | null;
    owner: string;
    used: boolean;
    order: number;
}
