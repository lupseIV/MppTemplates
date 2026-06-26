import { ConfigItem } from './game';

export type EventType =
    | 'CREATED'
    | 'UPDATED'
    | 'DELETED'
    | 'PLAYER_JOINED'
    | 'AWAITING_CONFIG'
    | 'CONFIG_SUBMITTED'
    | 'GAME_SETUP'
    | 'CONFIG_SELECTED'
    | 'GAME_STARTED'
    | 'MOVE_MADE'
    | 'ROUND_REVEAL'
    | 'ROUND_ENDED'
    | 'GAME_OVER'
    | 'HAND_DEALT';

export interface Event<T = unknown> {
    type: EventType;
    id?: string;
    data?: T;
}
