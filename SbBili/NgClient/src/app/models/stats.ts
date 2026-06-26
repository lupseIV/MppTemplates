import { ChoiceDto, PositionDto } from './game';

export interface GameSummary {
    gameId: number;
    winner: string;
    totalPoints: number;
    duration: number;
    won: boolean;
    choices: ChoiceDto[];
    config: PositionDto[];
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
