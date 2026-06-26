// --- HTTP Response from POST /api/game/join ---
export interface JoinRequestDto {
 username: string;
 age: number;
}
export interface ConfigSelectionDto {
  gameId: number;
  selectedConfigValue: string;
}
export interface MoveSubmissionDto {
  gameId: number;
  playerId: number;
  movePayload: string;
  currentRoundNum: number;
}
export interface ConfigAdditionDto {
  categoryOrType: string;
  contentValue: string;
  points: number;
}
export interface LoginRequest{
  username: string;
  password: string;
}
export interface LoginResponse{
  username: string;
  message: string;
}
