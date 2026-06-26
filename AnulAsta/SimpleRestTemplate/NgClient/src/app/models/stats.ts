export interface GameSummary {
    gameId: number;
    winner: string;
    totalPoints: number;
    duration: number;
    won: boolean;
    choices: ChoiceDto[];
    config: PositionDto[];
}

export interface ChoiceDto {
    row: number;
    col: number;
    value: string | null;
    extraValue: string | null;
    result: string;
    points: number;
}

export interface PositionDto {
    row: number;
    col: number;
    owner: string;
    label: string | null;
}

export interface RoundDto {
    roundNumber: number;
    roundData: string | null;
    points: number;
    completed: boolean;
    choices: ChoiceDto[];
}

export interface LeaderboardEntryDto {
    alias: string;
    totalPoints: number;
    duration: number;
    attempts: number;
}
