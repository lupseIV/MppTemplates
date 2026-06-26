import {Round} from '../domain/round';

export interface GameFinish {
  payloadFor: string;
  roundsWon: Round[];
  winner: string;
  winnerPoints: number;
}
