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
    playersJoined?: number;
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
    diceValue: number;
    positionValue: number;
    occupiedBy: string | null;
    bonus: number;
}

export interface GameOver {
    gameId: number;
    winners: string[];
    totalPoints: number;
    playerScores: { [alias: string]: number };
    roundsWon: { [alias: string]: number[] };
}

export interface GameSetup {
    gameId: number;
    configurations: ConfigValue[][];
    chooserAlias: string;
    players: string[];
}

export interface ConfigValue {
    value: string;
    numericValue: number;
    order: number;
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

export interface PositionDto {
    row: number;
    col: number;
    owner: string;
    label: string | null;
}

export interface ChoiceDto {
    row: number;
    col: number;
    value: string | null;
    extraValue: string | null;
    result: string;
    points: number;
}
