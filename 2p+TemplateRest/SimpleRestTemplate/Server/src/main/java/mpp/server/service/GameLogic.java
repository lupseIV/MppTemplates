package mpp.server.service;

import mpp.model.Game;

import java.util.Map;

/**
 * Interface for game-specific logic. Implement one per exam subject.
 *
 * The MainService delegates to this interface for all subject-specific behavior.
 * All common infrastructure (join, turn validation, persistence, WebSocket) is
 * handled by MainService + core services.
 *
 * Implement this and annotate with @Service to activate for a specific subject.
 */
public interface GameLogic {

    /**
     * Called after all required players have joined and the game transitions to IN_PROGRESS.
     * Use this to deal cards, generate letters, create initial config, etc.
     *
     * @param game the game entity (already IN_PROGRESS with players set)
     */
    void setupGame(Game game);

    /**
     * Process a player's move/action. This is the core game logic.
     *
     * @param game     the current game entity
     * @param alias    the player making the move
     * @param moveData subject-specific data (e.g. {"value": "K"} for card pick,
     *                 {"value": "car"} for word submission, {"value": "A"} for letter guess)
     * @return a result map broadcast to all clients via WebSocket
     */
    Map<String, Object> processMove(Game game, String alias, Map<String, Object> moveData);

    /**
     * Check if the game should end after the latest move.
     */
    boolean isGameOver(Game game);

    /**
     * Determine the winner. Called when isGameOver() returns true.
     *
     * @return winner alias, or null for a draw
     */
    String determineWinner(Game game);

    /**
     * Build the game state visible to a specific player.
     * Hide opponent-private data (e.g. don't show other players' cards).
     *
     * @param game  the game entity
     * @param alias the player requesting the view
     * @return a map sent as JSON to the requesting client
     */
    Map<String, Object> getPlayerView(Game game, String alias);

    /**
     * Build REST endpoint data for a finished game.
     * This is the data returned by the exam's REST service requirement (point 4).
     *
     * @param gameId the finished game's ID
     * @return a map sent as JSON response
     */
    Map<String, Object> getRestData(Long gameId);
}
