import {Participant} from './participant';

export interface ParticipantUpdateEvent {
    type: string;
    participant: Participant;
}

export interface ErrorEvent {
    type: string;
    message: string;
}
