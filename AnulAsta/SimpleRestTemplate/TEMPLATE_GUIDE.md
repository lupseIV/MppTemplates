# SimpleRestTemplate — Exam Guide

## Quick Start

1. Copy this entire `SimpleRestTemplate/` folder
2. Rename it to your exam subject name
3. Follow the **Per-Subject Checklist** below
4. The only file you **rewrite** is `MainService.java`
5. You **add** 2 controller files (already provided as templates)
6. Everything else stays untouched

---

## Architecture Overview

```
┌─────────────┐    STOMP/WebSocket     ┌──────────────────┐
│  Angular     │ ◄──────────────────── │  GameController   │ ← @MessageMapping
│  Client      │ ────────────────────► │  (WebSocket)      │
│              │                       └────────┬─────────┘
│              │    HTTP REST                    │
│              │ ◄──────────────────── ┌────────▼─────────┐
│              │ ────────────────────► │ GameRestController│ ← @RestController
└─────────────┘                       │ (REST 1 + REST 2) │
                                      └────────┬─────────┘
                                               │
                                      ┌────────▼─────────┐
                                      │   MainService     │ ← ★ YOUR LOGIC
                                      └────────┬─────────┘
                                               │ delegates to
                    ┌──────────┬───────────┬───┴────┬──────────┐
                    ▼          ▼           ▼        ▼          ▼
              GameService  MoveService  RoundService ConfigService StatsService
                    │          │           │        │          │
                    ▼          ▼           ▼        ▼          ▼
              GameRepo    ChoiceRepo   RoundRepo  ConfigItemRepo  PositionRepo
                    │          │           │        │          │
                    └──────────┴───────────┴────────┴──────────┘
                                      │
                                 SQLite DB
```

---

## Per-Subject Checklist

### Step 1: Configuration Files

| File | What to change |
|------|---------------|
| `Repository/src/main/resources/hibernate.properties` | Change `hibernate.connection.url=jdbc:sqlite:YOUR_SUBJECT_NAME.db` |
| `Server/src/main/resources/application.properties` | Add `game.max-players=M` (the M or N from the exam) |
| `Repository/src/main/resources/log4j2.properties` | Change log filename to `SubjectName_MPP_DD.MM.YYYY.log` |

### Step 2: DataInitializer.java

4 seed variants are pre-built. Uncomment ONE in the `run()` method:

```java
@Override
@Transactional
public void run(String... args) {
    createPlayers(4);           // always — creates player1/pass1 .. player4/pass4

    seedForCategories();        // A: TOM, quiz — categories + answers per letter
    // seedForValues();         // B: Mutari, cards — numbered configs (2*N values)
    // seedForGrid();           // C: Battleship, find objects — preset grid layouts
    // seedForLetters();        // D: Anagrams, word games — letter pool + valid words
}
```

All seed data is stored on a "seed" Game (winner="SEED", status=FINISHED, always id=1 since it's created first). Query it at runtime:
```java
// In MainService.setupGame():
Long seedId = 1L;
List<ConfigItem> categories = configService.getItems(seedId, "categories");
List<ConfigItem> answers = configService.getItems(seedId, "Tari");
```

**Static helpers** (use in setupGame() for runtime randomness):
- `DataInitializer.randomSubset(list, count)` — pick N random elements
- `DataInitializer.randomValues(count, min, max)` — generate N random ints
- `DataInitializer.randomPositions(gridSize, count)` — random non-overlapping grid coords
- `DataInitializer.randomLetter()` — random A-Z
- `DataInitializer.randomLetterFrom("ABCMRST")` — random from restricted set

### Step 3: HibernateConfig.java

Already configured with all 6 entities. If you add new entities, register them here:

```java
HibernateUtils.configure(
    Player.class,
    Game.class,
    Round.class,
    Choice.class,
    ConfigItem.class,
    Position.class
    // Add new entities here if needed
);
```

### Step 4: MainService.java — ★ THE ONLY FILE YOU REWRITE

See detailed guide in the **MainService Deep Dive** section below.

### Step 5: GameController.java

Adapt the `@MessageMapping` methods:
- Change `makeMove()` payload fields to match your subject
- Change `submitConfig()` if your subject has a config phase
- Add new `@MessageMapping` methods if needed

### Step 6: GameRestController.java

Adapt the REST endpoints:
- **REST 1**: Change query parameters, add filtering logic
- **REST 2**: Change request body fields, add validation

### Step 7: Delete ExampleController.java

It's already emptied. Remove the file from your project.

---

## Entity Reference

### Player
```java
Long id;
String username;     // unique, used as alias everywhere
String password;     // BCrypt encoded
```
**When to use:** Every subject. Player joins with username. The `username` field is used as the "nickname/porecla" throughout the system.

### Game
```java
Long id;
GameStatus status;        // WAITING → CONFIGURING → IN_PROGRESS → FINISHED
Player player1, player2;  // shortcuts for 2-player games
List<Player> players;     // for M/N player games (use this one)
Integer boardSize;        // grid NxN, or null if no grid
Integer currentRound;     // 1-indexed
Integer totalRounds;      // M or N from the exam
String currentTurn;       // username of whose turn it is
Integer maxAttempts;      // null = unlimited
String winner;            // username of winner
LocalDateTime startedAt, finishedAt;
Integer duration;         // seconds
List<Position> positions;     // grid positions (ships, traps, objects)
List<ConfigItem> configItems; // non-positional config (cards, letters, values)
List<Round> rounds;
List<Choice> choices;
```
**Key methods:**
- `finish()` — sets finishedAt, status=FINISHED, computes duration
- `isPlayerTurn(alias)` — checks if it's this player's turn
- `getPositionsFor(owner)` — get all positions owned by someone
- `hasPositionAt(row, col, owner)` — check if a position exists at (r,c)
- `getItemsFor(owner)` — get config items for an owner
- `getUnusedItemsFor(owner)` — get unused items for an owner
- `addPosition(row, col, owner)` — shorthand to add a position
- `addItem(value, owner)` — shorthand to add a config item

### GameStatus
```java
WAITING        // waiting for players to join
CONFIGURING    // players submitting config before gameplay (boat placement, etc.)
IN_PROGRESS    // game is actively being played
FINISHED       // game ended
CANCELLED      // game was abandoned
```

### Round
```java
Long id;
Game game;
Integer roundNumber;   // 1-indexed
String roundData;      // per-round data: the chosen letter, the configuration, etc.
Integer points;        // points earned this round (can be per-player via Choice)
String description;    // what happened (for display)
Boolean completed;
List<Choice> choices;  // all moves made in this round
```
**When to use:** Any multi-round game (M rounds, N rounds). Store round-specific data in `roundData` (e.g. the letter chosen for TOM, the configuration index for Mutari).

### Choice
```java
Long id;
Game game;
Round round;           // nullable — some games have no rounds
Player player;
Integer row, col;      // for grid games
String value;          // text input: "Romania", "A", "7", answer text
String extraValue;     // second input if needed: city, extra answer
String result;         // "CORRECT", "WRONG", "HIT", "MISS", etc.
Integer points;        // points earned from this specific choice
LocalDateTime createdAt;
Integer order;         // for ordering/replay
```
**When to use:** Every player action. This is the most flexible entity:
- Grid game: use `row` + `col` + `result`
- Text answer: use `value` + `result` + `points`
- Multiple answers per category: use `value` (answer) + `extraValue` (category name)

### ConfigItem
```java
Long id;
Game game;
String value;          // "A", "7", "Romania", card name
Integer numericValue;  // point value, card strength, position value
String owner;          // "server", "alice", "bob", null
Integer order;         // position in sequence
Boolean used;          // whether played/consumed
```
**When to use:** Server-dealt data that players receive or share:
- Categories for TOM: value="Tari", owner="server"
- Cards dealt: value="K", numericValue=13, owner="alice"
- Position values on circular list: value="pos_0", numericValue=20, owner="server"
- Letters available: value="A", owner="server"

### Position
```java
Long id;
Game game;
Integer row, col;      // grid coordinates
String owner;          // who owns this: "player1", "trap", "ship", "target"
String label;          // extra info: clue text, object name
```
**When to use:** Grid-based subjects:
- Ships in Battleship: owner="alice", label="ship"
- Traps/pits: owner="trap"
- Objects to find: owner="target", label="treasure"
- Any 2D grid position that needs to be stored

---

## Service Deep Dive

### GameService — Game Lifecycle

**You never modify this service.** It handles create/join/start/finish.

#### `createGame(boardSize, totalRounds)`
Creates a new Game with status=WAITING. Returns the persisted entity.
```java
Game game = gameService.createGame(0, 3);  // no grid, 3 rounds
Game game = gameService.createGame(10, 1); // 10x10 grid, 1 round
```

#### `createGame(boardSize, totalRounds, maxAttempts)`
Same but with attempt limit. Use for guess-limited games.
```java
Game game = gameService.createGame(10, 1, 4); // 10x10, 1 round, max 4 guesses
```

#### `joinGame(gameId, alias, requiredPlayers, needsConfig)`
Player joins. When `requiredPlayers` reached:
- `needsConfig=false` → status goes to IN_PROGRESS, first player gets turn
- `needsConfig=true` → status goes to CONFIGURING, waits for player configs

Validates: player exists in DB, not already joined, game is WAITING.
```java
Game game = gameService.joinGame(1L, "alice", 3, false); // 3 players needed, no config phase
```

#### `startAfterConfig(gameId)`
Transitions CONFIGURING → IN_PROGRESS. Call after all players submitted their config.

#### `finishGame(gameId, winner)`
Sets winner, calls `game.finish()` (sets finishedAt, duration, status=FINISHED).

#### `getPlayer(alias)`
Finds Player entity by username. Use when building Choice entities.

---

### MoveService — Turn Validation & Choice Recording

**You never modify this service.** It handles turn logic and persists moves.

#### `validateTurn(game, alias, simultaneousMode, roundId)`
**This is critical.** Two modes:

**Sequential mode** (`simultaneousMode=false`):
Checks `game.currentTurn == alias`. If not their turn, throws exception.
Use for: strict turn-order games where players act one at a time.

**Simultaneous mode** (`simultaneousMode=true`):
Only checks the player hasn't already moved this round. Any player can submit in any order.
Use for: games where all players submit independently each round (TOM, Razboi).

```java
// Sequential — only current player can act
moveService.validateTurn(game, alias, false, roundId);

// Simultaneous — anyone who hasn't moved yet can act
moveService.validateTurn(game, alias, true, roundId);
```

#### `recordMove(game, player, round, row, col, value, extraValue, result, points)`
Persists a Choice to the database. Pass null for fields you don't need.

**Shorthands:**
```java
// Grid move (battleship hit/miss)
moveService.recordGridMove(game, player, round, row, col, "HIT", 10);

// Value move (text answer, card play)
moveService.recordValueMove(game, player, round, "Romania", "Tari", "CORRECT", 5);
```

#### `advanceTurn(game)`
Moves `game.currentTurn` to the next player in the `players` list (circular).
Single-player: no-op.
```java
// After processing a move in sequential mode:
moveService.advanceTurn(game);
// Now game.currentTurn points to the next player
```

#### `haveAllPlayersMoved(game, roundId)`
Returns true if every player in the game has at least one Choice for this round.
**Use in simultaneous mode:** after each move, check if all players have submitted → then reveal results.
```java
if (moveService.haveAllPlayersMoved(game, roundId)) {
    // All submitted — compute round results, broadcast reveal
}
```

#### `hasReachedMaxAttempts(game, playerId)`
Returns true if `game.maxAttempts` is set and the player has made that many choices.

#### `getPlayerTotalPoints(gameId, playerId)`
Sums all `choice.points` for a player in a game. Use for leaderboard/winner computation.

---

### RoundService — Round Progression

**You never modify this service.** It handles round lifecycle.

#### `initFirstRound(game)` / `initFirstRound(game, roundData)`
Creates Round #1 for the game. Call once in `setupGame()`.
```java
// Simple
roundService.initFirstRound(game);

// With data (e.g. the letter for round 1)
roundService.initFirstRound(game, "A");
```

#### `advanceRound(game)` / `advanceRound(game, nextRoundData)`
Marks current round as completed. Creates next round.
**Returns `true` if that was the last round** (game should end).
```java
boolean isLast = roundService.advanceRound(game, "B"); // next round's letter is "B"
if (isLast) {
    // Compute final winner, call gameService.finishGame()
}
```

#### `getCurrentRound(game)`
Returns the current Round entity. Use to get `round.getId()` for Choice/MoveService calls.

#### `getRoundPoints(gameId, playerId, roundId)`
Sums choice points for a player in a specific round. Use for round-winner computation.

---

### ConfigService — Game Configuration CRUD

**You never modify this service.** It handles storing positions and config items.

#### Positions (grid-based)

```java
// Add multiple positions (e.g. ship cells)
configService.addPositions(game, List.of(new int[]{0,0}, new int[]{0,1}, new int[]{0,2}), "ship", null);

// Add single position (e.g. clue location)
configService.addPosition(game, 3, 5, "clue", "Go to door 4!");

// Query
List<Position> ships = configService.getPositions(gameId, "ship");
List<Position> all = configService.getAllPositions(gameId);
```

#### Config Items (value-based)

```java
// Add simple items (categories, letters)
configService.addItems(game, List.of("Tari", "Orase", "Ape", "Munti"), "server");

// Add items with numeric values (cards with strength, positions with point values)
configService.addItemsWithValues(game, 
    List.of("pos_0", "pos_1", "pos_2", "pos_3"),    // names
    List.of(10, 20, 5, 15),                           // values
    "server");

// Deal to a specific player (they "own" these items)
configService.dealToPlayer(game, List.of("K", "7", "3"), "alice");
configService.dealToPlayerWithValues(game, List.of("K", "7"), List.of(13, 7), "alice");

// Mark an item as used (card played, letter consumed)
configService.markUsed(item);

// Query
List<ConfigItem> serverItems = configService.getItems(gameId, "server");
List<ConfigItem> aliceHand = configService.getUnusedItems(gameId, "alice");
```

---

### StatsService — REST 1 Queries

**You never modify this service** (unless you need extra DTOs).

#### DTOs it provides:

```java
GameSummaryDto {
    Long gameId;
    String winner;
    int totalPoints;
    int duration;
    boolean won;
    List<ChoiceDto> choices;    // all moves by the queried player
    List<PositionDto> config;   // all positions in the game
}

RoundDto {
    int roundNumber;
    String roundData;
    int points;
    boolean completed;
    List<ChoiceDto> choices;
}
```

#### Methods:

```java
// All finished games where player participated
List<GameSummaryDto> games = statsService.getPlayerGames("alice");

// Only won games
List<GameSummaryDto> won = statsService.getWonGames("alice");

// Rounds with choices for a specific game + player
List<RoundDto> rounds = statsService.getGameRounds(gameId, playerId);
```

**For REST 1, you typically call these and then filter further** in MainService or GameRestController based on subject-specific criteria (minRoundsWon, minPoints, etc.).

---

## MainService Deep Dive — ★ THE FILE YOU REWRITE

### Constants (top of file)

```java
private static final int REQUIRED_PLAYERS = 3;        // M or N from exam
private static final int BOARD_SIZE = 0;               // 0 if no grid, NxN otherwise
private static final int TOTAL_ROUNDS = 3;             // number of rounds
private static final Integer MAX_ATTEMPTS = null;      // null or a number
private static final boolean SIMULTANEOUS_MODE = true; // true: all act per round
private static final boolean NEEDS_CONFIG = false;     // true: config phase before play
```

### `setupGame(Game game)` — Called Once When Game Starts

This is where you prepare the game. Depending on subject:

**Pattern: Server deals random data**
```java
private void setupGame(Game game) {
    roundService.initFirstRound(game);

    // Example: pick M+1 random categories from a predefined list
    List<String> allCategories = List.of("Tari", "Orase", "Ape", "Munti", "Animale", "Flori");
    Collections.shuffle(allCategories);
    List<String> selected = allCategories.subList(0, REQUIRED_PLAYERS + 1);
    configService.addItems(game, selected, "server");

    // Broadcast categories to all players
    broadcast("CATEGORIES", selected);
}
```

**Pattern: Server generates position values for circular list**
```java
private void setupGame(Game game) {
    roundService.initFirstRound(game);

    // Generate 3 configurations of 2*N values
    Random rng = new Random();
    for (int cfg = 0; cfg < 3; cfg++) {
        List<Integer> values = new ArrayList<>();
        for (int i = 0; i < 2 * REQUIRED_PLAYERS; i++) {
            values.add(rng.nextInt(30) + 1);
        }
        configService.addItemsWithValues(game,
            values.stream().map(v -> "cfg" + cfg + "_pos" + values.indexOf(v)).toList(),
            values, "config_" + cfg);
    }
    
    // The N/2-th player will choose which config to use
    broadcast("CHOOSE_CONFIG", Map.of(
        "configs", List.of(/* send config data */),
        "chooser", game.getPlayers().get(REQUIRED_PLAYERS / 2).getUsername()
    ));
}
```

### `processMove(...)` — ★ YOUR GAME LOGIC

This is the heart. It receives a player's action and processes it.

**Flow:**
1. Get game, player, round from DB
2. Validate turn (sequential or simultaneous)
3. **Your logic** — compute result + points
4. Persist the move via moveService
5. Handle turn advancement / round end / game end
6. Broadcast the result

**Example: TOM-style answer submission**
```java
@Transactional
public MoveResultDto processMove(Long gameId, String alias,
                                  Integer row, Integer col, String value) {
    Game game = gameService.getGame(gameId);
    Player player = gameService.getPlayer(alias);
    Round round = roundService.getCurrentRound(game);

    // Simultaneous mode: check player hasn't answered this round yet
    moveService.validateTurn(game, alias, true, round.getId());

    // value = "Romania", extraValue could be category name
    // Check answer against DB of correct answers
    String category = /* extract from payload */;
    boolean correct = checkAnswerInDb(category, value, round.getRoundData());
    int points = correct ? lookupPoints(category, value) : 0;
    String result = correct ? "CORRECT" : "WRONG";

    // Persist
    moveService.recordValueMove(game, player, round, value, category, result, points);

    // Check if all players submitted
    if (moveService.haveAllPlayersMoved(game, round.getId())) {
        // Compute round scores, broadcast reveal
        broadcastRoundResults(game, round);
        
        // Advance round
        boolean isLast = roundService.advanceRound(game);
        if (isLast) {
            String winner = computeOverallWinner(game);
            gameService.finishGame(gameId, winner);
            broadcast("GAME_OVER", new GameOverDto(gameId, winner, 0));
        } else {
            // Next round: pick new letter
            String nextLetter = pickRandomLetter();
            roundService.getCurrentRound(game); // already created by advanceRound
            broadcast("NEW_ROUND", Map.of("round", game.getCurrentRound(), "letter", nextLetter));
        }
    }

    return new MoveResultDto(gameId, alias, row, col, value, result, points,
            "", game.getCurrentTurn(), game.getCurrentRound());
}
```

**Example: Grid-based guess**
```java
// In processMove():
boolean isTarget = game.hasPositionAt(row, col, "target");
String result = isTarget ? "HIT" : "MISS";
int points = isTarget ? 10 : 0;

moveService.recordGridMove(game, player, round, row, col, result, points);

if (!SIMULTANEOUS_MODE) {
    moveService.advanceTurn(game);
}

broadcast("MOVE_MADE", new MoveResultDto(...));
```

### Broadcast Helpers (already in MainService)

```java
// Send to everyone on /topic/updates
broadcast("EVENT_TYPE", dataObject);

// Send to a specific player on /topic/updates/{alias}
sendToPlayer("alice", "PRIVATE_DATA", dataObject);
```

---

## GameController.java — REST Endpoints for Game Flow

Client sends HTTP requests, gets direct responses. MainService broadcasts state changes to all clients via WebSocket.

**Pattern:** Player POSTs action → gets result back immediately → MainService broadcasts to other players via WS.

| Method | URL | Request Body | Response |
|--------|-----|-------------|----------|
| POST | `/api/game/create` | (none) | `{ gameId, status }` |
| POST | `/api/game/join` | `{ gameId }` | `{ gameId, status, playersJoined }` |
| GET | `/api/game/waiting` | (none) | `[{ gameId, playersJoined }]` |
| GET | `/api/game/{gameId}` | (none) | `{ gameId, status, currentRound, currentTurn, players }` |
| POST | `/api/game/move` | `{ gameId, row?, col?, value? }` | MoveResultDto |
| POST | `/api/game/config` | `{ gameId, positions }` | `{ message }` |

All endpoints require JWT cookie (authenticated). Errors return `{ error: "message" }` with 400 status.

**Adapt per subject:** change body fields in `/move`. Add new endpoints if needed.

---

## GameRestController.java — REST Endpoints

| Method | URL | Purpose |
|--------|-----|---------|
| GET | `/api/stats/players/{alias}/games` | REST 1: query player's game history |
| GET | `/api/stats/games/{gameId}/players/{alias}/rounds` | REST 1: rounds detail |
| POST | `/api/config/items` | REST 2: add new data with validation |

**REST 1 — adapt the filtering:**
```java
// Example: only games where player won at least M/2 rounds
@GetMapping("/stats/players/{alias}/games")
public ResponseEntity<?> getPlayerGames(@PathVariable String alias,
                                         @RequestParam int minRoundsWon) {
    List<GameSummaryDto> all = mainService.getPlayerGames(alias);
    var filtered = all.stream()
        .filter(g -> countRoundsWon(g, alias) >= minRoundsWon)
        .toList();
    return ResponseEntity.ok(filtered);
}
```

**REST 2 — adapt the validation:**
```java
// Example: add a correct answer for a category
@PostMapping("/config/items")
public ResponseEntity<?> addAnswer(@RequestBody Map<String, Object> body) {
    String category = (String) body.get("category");
    String answer = (String) body.get("answer");
    Integer points = ((Number) body.get("points")).intValue();

    // Validate category exists
    if (!validCategories.contains(category)) {
        return ResponseEntity.badRequest().body(Map.of("error", "Invalid category: " + category));
    }
    // Validate answer starts with correct letter? (depends on subject)
    // Validate points > 0
    if (points <= 0) {
        return ResponseEntity.badRequest().body(Map.of("error", "Points must be positive"));
    }

    // Save
    var result = mainService.addItemConfig(gameId, List.of(answer), List.of(points), category);
    return ResponseEntity.status(201).body(result);
}
```

---

## Observer Pattern

The exam requires the Observer pattern. It's already implemented:

**Subject (Observable):** `MainService` — holds the `SimpMessagingTemplate` and calls `broadcast()` / `sendToPlayer()` on every state change.

**Observer:** Every connected Angular client — subscribes to `/topic/updates` via STOMP WebSocket. When MainService broadcasts, all clients receive the event and update their UI reactively.

**To make it explicit for the exam** (if the professor wants a named interface):
```java
// Add to service/observer/
public interface GameObserver {
    void onPlayerJoined(String alias, Game game);
    void onRoundStarted(int roundNumber, Game game);
    void onMoveMade(Choice choice, Game game);
    void onRoundEnded(Round round, Game game);
    void onGameEnded(Game game);
}

// WebSocketObserver implements GameObserver
// MainService holds List<GameObserver> and calls them
```

But in practice, `SimpMessagingTemplate.convertAndSend()` IS the observer notification — each connected WebSocket client is an observer.

---

## Security & Auth

### Mode A: Username + Password (default)
Players have `username` + `password` in DB. Login via `POST /api/auth/login` returns an HTTP-only JWT cookie. All subsequent requests (REST + WebSocket) are authenticated via that cookie.

### Mode B: Nickname Only
If the exam says "player enters nickname" with no registration, switch to Mode B:
1. In `AuthController.java`: comment out Mode A, uncomment Mode B
2. In `SecurityConfig.java`: comment out Mode A constructor + DaoAuthenticationProvider, uncomment Mode B constructor
3. Delete `AppUserDetails.java` + `AppUserDetailsService.java` + `PlayerUserDetailsService.java`
4. Remove `DataInitializer.java` (no passwords to seed)

---

## Logging

Log4j2 is configured via `Repository/src/main/resources/log4j2.properties`.

Change the filename per subject:
```properties
appender.file.fileName=TOM_MPP_19.06.2026.log
```

All services already use SLF4J logging. Every important action is logged:
- Player joins/disconnects
- Game created/started/finished
- Moves recorded
- Round advances
- Config items added

---

## Database

SQLite via Hibernate. Change the DB name in `hibernate.properties`:
```properties
hibernate.connection.url=jdbc:sqlite:TariOraseMPP.db
```

Schema is auto-generated by `hibernate.hbm2ddl.auto=update`.

Tables created: `players`, `games`, `game_players`, `rounds`, `choices`, `config_items`, `positions`.

---

## Subject Examples

### Example A: Tari, Orase, Ape, Munti (TOM)

| Setting | Value |
|---------|-------|
| REQUIRED_PLAYERS | M (configurable) |
| BOARD_SIZE | 0 (no grid) |
| TOTAL_ROUNDS | M |
| SIMULTANEOUS_MODE | true (all answer each round) |
| NEEDS_CONFIG | false |

**setupGame():** Pick M+1 random categories from DB, store as ConfigItems, broadcast to all.

**processMove():** Player submits answers for each category. Validate each answer starts with the round's letter and exists in DB. Points = DB lookup.

**Round flow:** Each round, a player (by age order) picks a letter → stored in `round.roundData`. All players submit answers simultaneously. When all submitted → score, broadcast results, advance round.

**REST 1:** GET games where player won ≥ M/2 rounds. Response includes answers + points per round.

**REST 2:** POST new correct answer: `{ category, answer, points }`. Validate category exists.

### Example B: Mutari (Circular positions)

| Setting | Value |
|---------|-------|
| REQUIRED_PLAYERS | N (configurable) |
| BOARD_SIZE | 0 |
| TOTAL_ROUNDS | N |
| SIMULTANEOUS_MODE | false (strict order) |
| NEEDS_CONFIG | false (but has config selection) |

**setupGame():** Generate 3 configs of 2*N values. Store as ConfigItems. The N/2-th player chooses one. Broadcast choice.

**processMove():** Player generates random number Y (1 to 2*N). Move forward Y positions on circular list. If occupied → give half value to occupant. If free → get value. If wrap-around → +10 bonus.

**REST 1:** GET games where player scored ≥ 5 points. Show rounds, positions, points per round.

**REST 2:** POST new configuration: `{ playerCount, values[] }`. Validate `values.length == 2 * playerCount`, all values > 0.

### Example C: Grid-based game (predicted pattern)

| Setting | Value |
|---------|-------|
| REQUIRED_PLAYERS | N |
| BOARD_SIZE | depends on subject |
| TOTAL_ROUNDS | depends |
| SIMULTANEOUS_MODE | depends |
| NEEDS_CONFIG | possibly true (place objects on grid) |

**setupGame():** Possibly generate grid positions (traps, targets, objects) via `configService.addPositions()`.

**processMove():** Player clicks (row, col). Check against positions. Use `game.hasPositionAt(row, col, owner)`.

---

## File Summary — What to Touch per Exam

```
★ REWRITE (1 file):
  Server/service/MainService.java

★ ADAPT (2 files):
  Server/rest/GameController.java      — payload fields
  Server/rest/GameRestController.java   — REST 1 filters + REST 2 validation

★ CONFIGURE (3 files):
  hibernate.properties                  — DB name
  application.properties                — player count
  log4j2.properties                     — log file name

★ SEED DATA (1 file):
  Server/DataInitializer.java           — test players + reference data

★ DELETE (1 file):
  Server/rest/ExampleController.java    — already emptied

EVERYTHING ELSE: DO NOT TOUCH
```
