import {Player} from './player';
import {Round} from './round';

export interface Game {
  id: number;
  totalRounds: number;
  isFinished: boolean;
  players: Player[];
  rounds: Round[];
  activeConfigValue: string;
}
