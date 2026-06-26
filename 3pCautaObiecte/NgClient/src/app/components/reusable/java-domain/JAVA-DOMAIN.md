# Reusable Java Domain Classes — MPP Exam

Lombok + Jakarta Persistence (JPA) annotated domain classes covering all exam subject patterns.

## Files

```
java-domain/
├── Player.java            — authenticated user (every subject)
├── Game.java              — central game object with players, status, turns, config
├── GameStatus.java        — enum: WAITING → IN_PROGRESS → FINISHED
├── Position.java          — grid position (ships, traps, objects, targets)
├── ConfigItem.java        — non-positional config (cards, letters, words)
├── Round.java             — single round in multi-round games
├── Choice.java            — single player action (guess, pick, submit)
├── Participant.java       — person being judged (jury subjects, ORM)
├── JuryMember.java        — jury member (JDBC, NO ORM per requirement)
├── Score.java             — score given by jury member to participant
├── LeaderboardEntry.java  — finalized game result for clasament
└── JAVA-DOMAIN.md         — this file
```

---

## Relationships Diagram

```
Game (1) ──── (*) Position       grid coords: ships, traps, objects
  │   ──── (*) ConfigItem      non-grid data: cards, letters, words
  │   ──── (*) Round           multi-round tracking
  │   ──── (*) Choice          player actions / moves
  │   ──── (*) LeaderboardEntry
  │
  ├── (1) Player player1
  ├── (1) Player player2
  └── (*) Player players       (for 3+ player games)

JuryMember (JDBC) ──→ Score (*) ──→ Participant
```

---

## Class Descriptions

### Player
Authenticated user. Fields: username, password, alias. Used in every subject.

### Game
Central entity. Has players, status, boardSize, round tracking, timing, turn tracking. Config data lives in child entities via OneToMany:
- `List<Position> positions` — grid positions
- `List<ConfigItem> configItems` — cards, letters, words

Helper methods: `getPositionsFor("player1")`, `hasPositionAt(row, col, "trap")`, `getItemsFor("ana")`, `getUnusedItemsFor("player1")`, `addPosition(row, col, owner)`, `addItem(value, owner)`.

### Position
A single (row, col) on the grid. The `owner` field says who it belongs to ("player1", "trap", "target", etc.). The `label` field adds meaning ("ship", "Mergi la usa 4!").

### ConfigItem
A single non-positional item. The `value` field holds the text ("K", "aer", "cat"). `numericValue` for weights (card strength). `owner` for who has it. `used` flag for tracking played items. `order` for sequence.

### Round
For multi-round games. Stores round number, server data, points, and child choices.

### Choice
Player action. Position-based (`row`/`col`) for grid games, value-based (`value`) for card/letter/word games, or both.

### Participant + JuryMember + Score
For jury subjects. JuryMember is plain POJO (JDBC). Participant and Score use ORM.

### LeaderboardEntry
Finalized result per player per game for clasament display.

---

## Usage Examples

### Avioane (2-player, 3x3 grid, ships)
```java
Game game = Game.builder().boardSize(3).build();

// Player 1 places their plane at (0,0), (0,1), (0,2)
game.addPosition(0, 0, "player1");
game.addPosition(0, 1, "player1");
game.addPosition(0, 2, "player1");

// Player 2 places their plane
game.addPosition(2, 1, "player2");
game.addPosition(2, 2, "player2");
game.addPosition(2, 3, "player2");

// Player 1 guesses (2,1) — check if it's a hit
boolean hit = game.hasPositionAt(2, 1, "player2"); // true
```

### Card game (razboi)
```java
Game game = Game.builder().build();

// Deal 4 cards to each player
game.addItem("7", "player1");
game.addItem("K", "player1");
game.addItem("A", "player1");
game.addItem("9", "player1");

game.addItem("8", "player2");
game.addItem("Q", "player2");
game.addItem("J", "player2");
game.addItem("6", "player2");

// Get player1's unused cards
List<ConfigItem> hand = game.getUnusedItemsFor("player1");
```

### Cauta obiecte (3 players, positions)
```java
Game game = Game.builder().boardSize(9).totalRounds(3).build();

// Ana's 3 object positions
game.addPosition(1, 0, "ana");
game.addPosition(5, 0, "ana");
game.addPosition(9, 0, "ana");

// Ion's 3 object positions
game.addPosition(2, 0, "ion");
game.addPosition(4, 0, "ion");
game.addPosition(8, 0, "ion");

// Get Ana's positions
List<Position> anaPositions = game.getPositionsFor("ana");
```

### Groapa/capcane (traps on grid)
```java
Game game = Game.builder().boardSize(5).build();

// 6 trap positions
game.addPosition(0, 2, "trap");
game.addPosition(1, 1, "trap");
game.addPosition(2, 3, "trap");
game.addPosition(3, 0, "trap");
game.addPosition(3, 4, "trap");
game.addPosition(4, 2, "trap");

// Check if player stepped on a trap
boolean isTrap = game.hasPositionAt(2, 3, "trap"); // true
```

### Letters game (ghiceste cuvantul, TOM)
```java
Game game = Game.builder().totalRounds(3).build();

// Server picks letters
game.addItem("c", "server");
game.addItem("n", "server");
game.addItem("u", "server");

// Get letters to show to players
List<ConfigItem> letters = game.getItemsFor("server");
```

### Memory game
```java
Game game = Game.builder().boardSize(4).build();

// 5 pairs = 10 tiles, stored as config items with order = position index
String[] words = {"cat","dog","cat","dog","fish","fish","bird","bird","car","car"};
for (int i = 0; i < words.length; i++) {
    ConfigItem item = ConfigItem.builder()
        .game(game).value(words[i]).owner("board").order(i).build();
    game.getConfigItems().add(item);
}
```

---

## Subject → Entity Mapping

| Subject Type | Entities Used |
|---|---|
| **2-player grid** (avioane, barcute) | Player, Game, Position, Choice |
| **1-player grid** (X-O, groapa, capcane, indiciu) | Player, Game, Position, Choice, LeaderboardEntry |
| **Multi-round grid** (cauta obiecte) | Player, Game, Position, Round, Choice, LeaderboardEntry |
| **Card game** (razboi) | Player, Game, ConfigItem, Round, Choice |
| **Letter/word game** (ghiceste cuvantul, anagrame) | Player, Game, ConfigItem, Round, Choice, LeaderboardEntry |
| **TOM** (3 players, letters) | Player, Game, ConfigItem, Round, Choice, LeaderboardEntry |
| **Memory game** | Player, Game, ConfigItem, Choice, LeaderboardEntry |
| **Jury scoring** (talent show, ice-skating) | JuryMember, Participant, Score |
| **Exam correction** (corector) | JuryMember, Participant, Score |

---

## Dependencies

```xml
<dependency>
    <groupId>org.projectlombok</groupId>
    <artifactId>lombok</artifactId>
    <scope>provided</scope>
</dependency>
<dependency>
    <groupId>jakarta.persistence</groupId>
    <artifactId>jakarta.persistence-api</artifactId>
</dependency>
```
