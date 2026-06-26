import {ConfigItem} from '../domain/config-item';

export interface AllPlayersJoinedDto {
  gameId: number;
  configItems: ConfigItem[];
  configPicker: string | null;
}
