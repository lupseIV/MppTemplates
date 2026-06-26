import {Player} from './player';
import {Game} from './game';

export interface Round {
  id: number;
  game: Game;
  player: Player;
  roundNumber: number;
  roundContextKey: string;
  playerSubmission: string;
  pointsEarned: number;
}
