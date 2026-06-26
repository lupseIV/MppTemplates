package mpp.fxclient.controller;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import mpp.network.proto.ActionRequest;
import mpp.network.proto.ServerResponse;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Game window controller.
 * Receives responses via the AtomicReference handed over from LoginController.
 *
 * Server message types handled:
 *   WAITING      → show "Waiting for opponent..."
 *   GAME_START   → reveal boards, mark own airplane, set turn label
 *   GUESS_RESULT → update boards with hit/miss markers
 *   GAME_END     → show winner banner, disable buttons
 */
public class GameController extends BaseController {

    @FXML private Label statusLabel;
    @FXML private Label opponentLabel;
    @FXML private HBox  setupPanel;
    @FXML private HBox  boardsPanel;
    @FXML private TextField rowField;
    @FXML private TextField colField;
    @FXML private GridPane myBoardGrid;
    @FXML private GridPane opponentBoardGrid;

    private String myUsername;
    private String opponentUsername;
    private boolean myTurn = false;

    // 3×3 cell arrays
    private final Label[][]  myBoard       = new Label[3][3];
    private final Button[][] opponentBoard = new Button[3][3];

    // ════════════════════════════════════════════════════════════════════════
    // Init — called from LoginController after scene switch
    // ════════════════════════════════════════════════════════════════════════

    public void init(String username, AtomicReference<Consumer<ServerResponse>> handler) {
        this.myUsername = username;
        handler.set(this::handleServerResponse);
    }

    @FXML
    public void initialize() {
        buildMyBoard();
        buildOpponentBoard();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Board construction
    // ════════════════════════════════════════════════════════════════════════

    private void buildMyBoard() {
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                Label cell = new Label("  ");
                cell.setMinSize(64, 64);
                cell.setAlignment(Pos.CENTER);
                cell.setStyle("-fx-border-color: #90A4AE; -fx-border-width: 1; "
                        + "-fx-background-color: #E3F2FD; -fx-font-size: 20px;");
                myBoardGrid.add(cell, c, r);
                myBoard[r][c] = cell;
            }
        }
    }

    private void buildOpponentBoard() {
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                Button btn = new Button("  ");
                btn.setMinSize(64, 64);
                btn.setStyle("-fx-border-color: #90A4AE; -fx-border-width: 1; "
                        + "-fx-background-color: #E8F5E9; -fx-font-size: 20px;");
                btn.setDisable(true); // enabled when it's our turn
                int finalR = r, finalC = c;
                btn.setOnAction(e -> onGuess(finalR, finalC));
                opponentBoardGrid.add(btn, c, r);
                opponentBoard[r][c] = btn;
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════════
    // Player actions
    // ════════════════════════════════════════════════════════════════════════

    @FXML
    public void onStart() {
        String rowText = rowField.getText().trim();
        String colText = colField.getText().trim();
        try {
            int row = Integer.parseInt(rowText);
            int col = Integer.parseInt(colText);
            if (row < 0 || row > 2 || col < 0 || col > 2) {
                statusLabel.setText("Row and col must be 0, 1 or 2.");
                return;
            }
            statusLabel.setText("Waiting for opponent…");
            // Mark my airplane immediately on my board
            myBoard[row][col].setText("✈");
            myBoard[row][col].setStyle("-fx-border-color: #90A4AE; -fx-border-width:1; "
                    + "-fx-background-color: #BBDEFB; -fx-font-size:20px;");

            ActionRequest req = ActionRequest.newBuilder()
                    .setType("SET_POSITION")
                    .addParams(myUsername)
                    .addParams(String.valueOf(row))
                    .addParams(String.valueOf(col))
                    .build();
            getStub().sendAction(req, new io.grpc.stub.StreamObserver<>() {
                @Override public void onNext(mpp.network.proto.Ack a) {}
                @Override public void onError(Throwable t) { showError(t.getMessage()); }
                @Override public void onCompleted() {}
            });
        } catch (NumberFormatException ex) {
            statusLabel.setText("Enter valid numbers (0–2).");
        }
    }

    private void onGuess(int row, int col) {
        if (!myTurn) return;
        // Disable all buttons while waiting for response
        setOpponentBoardEnabled(false);

        ActionRequest req = ActionRequest.newBuilder()
                .setType("GUESS")
                .addParams(myUsername)
                .addParams(String.valueOf(row))
                .addParams(String.valueOf(col))
                .build();
        getStub().sendAction(req, new io.grpc.stub.StreamObserver<>() {
            @Override public void onNext(mpp.network.proto.Ack a) {}
            @Override public void onError(Throwable t) { showError(t.getMessage()); }
            @Override public void onCompleted() {}
        });
    }

    // ════════════════════════════════════════════════════════════════════════
    // Server response handler (runs on FX thread via BaseStreamObserver)
    // ════════════════════════════════════════════════════════════════════════

    public void handleServerResponse(ServerResponse response) {
        if (response.getError()) {
            statusLabel.setText("⚠ " + response.getErrorMessage());
            return;
        }
        switch (response.getType()) {

            case "WAITING" ->
                statusLabel.setText("Waiting for another player to join…");

            case "GAME_START" -> {
                opponentUsername = response.getPayload(0);
                // payload[1] = "myRow,myCol"  (airplane already shown in onStart)
                // payload[2] = firstTurnUsername
                String firstTurn = response.getPayload(2);
                myTurn = myUsername.equals(firstTurn);

                setupPanel.setVisible(false);
                setupPanel.setManaged(false);
                boardsPanel.setVisible(true);
                boardsPanel.setManaged(true);

                opponentLabel.setText("Opponent: " + opponentUsername);
                updateTurnLabel();
                if (myTurn) setOpponentBoardEnabled(true);
            }

            case "GUESS_RESULT" -> {
                String guesser = response.getPayload(0);
                String[] pos   = response.getPayload(1).split(",");
                int row = Integer.parseInt(pos[0]);
                int col = Integer.parseInt(pos[1]);
                boolean hit    = "HIT".equals(response.getPayload(2));
                String nextTurn = response.getPayload(3);

                if (myUsername.equals(guesser)) {
                    // I guessed — update opponent board
                    markOpponentBoard(row, col, hit);
                } else {
                    // Opponent guessed — update my board
                    markMyBoard(row, col, hit);
                }

                if (!hit) {
                    myTurn = myUsername.equals(nextTurn);
                    updateTurnLabel();
                    setOpponentBoardEnabled(myTurn);
                }
            }

            case "GAME_END" -> {
                String winner = response.getPayload(0);
                boolean iWon = myUsername.equals(winner);
                statusLabel.setText(iWon ? "🏆 You WIN!" : "💀 You LOSE. Winner: " + winner);
                statusLabel.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; "
                        + "-fx-text-fill: " + (iWon ? "#2e7d32" : "#c62828") + ";");
                setOpponentBoardEnabled(false);
            }
        }
    }

    // ════════════════════════════════════════════════════════════════════════
    // Board helpers
    // ════════════════════════════════════════════════════════════════════════

    private void markOpponentBoard(int row, int col, boolean hit) {
        Button btn = opponentBoard[row][col];
        btn.setText(hit ? "✓" : "•");
        btn.setStyle("-fx-border-color: #90A4AE; -fx-border-width:1; -fx-font-size:20px; "
                + "-fx-background-color: " + (hit ? "#ffcdd2" : "#E8F5E9") + ";");
        btn.setDisable(true);
    }

    private void markMyBoard(int row, int col, boolean hit) {
        Label cell = myBoard[row][col];
        // If opponent hit my airplane, show ✓ over it; otherwise just mark the miss
        String existing = cell.getText().trim();
        cell.setText(hit ? "✓" : (existing.isEmpty() ? "•" : existing));
        cell.setStyle("-fx-border-color: #90A4AE; -fx-border-width:1; -fx-font-size:20px; "
                + "-fx-background-color: " + (hit ? "#ffcdd2" : "#E3F2FD") + ";");
    }

    private void setOpponentBoardEnabled(boolean enabled) {
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++)
                opponentBoard[r][c].setDisable(!enabled
                        || !opponentBoard[r][c].getText().trim().isEmpty());
    }

    private void updateTurnLabel() {
        statusLabel.setText(myTurn ? "Your turn — click a cell to guess!" : opponentUsername + "'s turn…");
    }
}
