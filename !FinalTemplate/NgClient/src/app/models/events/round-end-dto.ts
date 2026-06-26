import {PlayerScoreSnapshot} from './player-score-snapshot';

export interface RoundEndDto {
  roundNumber: number;
  roundContext: string;
  playerScores: PlayerScoreSnapshot[];
}
