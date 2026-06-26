export enum EventType {
  ALL_PLAYERS_JOINED = 'ALL_PLAYERS_JOINED',
  ALL_CONFIGS_PICKED = 'ALL_CONFIGS_PICKED',
  GENERATED = 'GENERATED',
  ROUND_END = 'ROUND_END',
  GAME_FINISH = 'GAME_FINISH'
}
export interface ServerEvent<T> {
  type: EventType;
  id?: string;
  data: T;
}
