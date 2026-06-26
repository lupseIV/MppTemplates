/**
 * Unified event type — covers both CRUD and game broadcasts.
 * One interface, one type union. Use this everywhere.
 */
export type EventType =
    // CRUD
    | 'CREATED'
    | 'UPDATED'
    | 'DELETED'
    // Game lifecycle
    | 'PLAYER_JOINED'       // data: alias (string)
    | 'AWAITING_CONFIG'     // data: gameId (number) — Pattern C
    | 'CONFIG_SUBMITTED'    // data: alias (string)
    | 'GAME_STARTED'        // data: gameId (number)
    | 'MOVE_MADE'           // data: MoveResult
    | 'ROUND_REVEAL'        // data: ChoiceDto[] — Pattern B (simultaneous)
    | 'GAME_OVER'           // data: GameOver
    | 'HAND_DEALT';         // data: ConfigItem[] — Pattern D (private)

export interface Event<T = unknown> {
    type: EventType;
    id?: string;
    data?: T;
}
