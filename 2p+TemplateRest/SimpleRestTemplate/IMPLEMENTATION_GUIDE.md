# Template Implementation Guide

## When to Use This Template

This template covers **2+ player multiplayer games** where:

- Players authenticate with username/password
- After login, players see a "Start Game" button
- When one player starts, all authenticated players see the participants
- Late joiners wait until the current game finishes
- Players take actions (pick cards, submit words, guess letters)
- Server validates actions and broadcasts results via WebSocket
- A REST service exposes game data (exam point 4)

All 3 exam subjects (Anagrame, Razboi, Ghiceste Cuvantul) fit this pattern.

---

## What the Template Provides (Ready to Use)

**You don't touch these files:**

- Auth: `AuthController`, `SecurityConfig`, `JwtUtil`, `JwtCookieFilter`, `AppUserDetails`, `AppUserDetailsService`
- WebSocket: `WebSocketConfig`, `WebSocketEventListener`, `EventService`
- Persistence: `HibernateUtils`, `AbstractHibernateCrudRepo`, all repository interfaces + implementations
- Config: `HibernateConfig` (entities already registered), `ServerApp`
- Models: `Player`, `Game`, `GameStatus`, `Choice`, `ConfigItem`, `Round`, `Identifiable`
- Orchestrator: `MainService` (delegates to `GameLogic`)
- Controller: `GameController` (endpoints already wired)
- Data: `DataInitializer` (4 test players + sample game)
- Frontend: `login`, `app`, `api.service`, `websocket.service`, reusable components

**You only write:**

1. One `GameLogic` implementation (annotated `@Service`)
2. Adapt `main.ts` template for your subject's specific UI

---

## What the Template Does NOT Provide

### 1. Private events per player (`sendToPlayer`)

The current `EventService` only has `broadcast()` which sends to ALL clients. If your subject requires the server to **secretly send different data to each player** (e.g., deal different cards to each player), you must add:

```java
// Add to EventService.java
public void sendToPlayer(String alias, Event<?> event) {
    log.debug("Sending to player {}: type={}", alias, event.getType());
    messagingTemplate.convertAndSend("/topic/updates/" + alias, event);
}
```

**Subjects that need this:** Razboi (deal 4 different cards to each player), Anagrame (server sends letters — though these are the same for all, so broadcast works), Ghiceste Cuvantul (each player proposes a word privately).

### 2. Grid/position-based games

Position entity and grid logic were removed. If your subject uses a grid (avioane, barcute, X-O, cauta obiecte), use the original template with Position intact.

### 3. Jury/scoring pattern

ParticipantTable, JuryScoringController, and related services were removed. If your subject is jury-based (patinaj, sarituri, corector), use the reusable JuryScoringController from the reusable folder.

---

## Implementation Order (Step by Step)

### Step 1: Read the Exam Subject (2 min)

Identify:

- **How many players?** (usually 2+, set `requiredPlayers` in join call)
- **Turn mode?** Sequential (one at a time) or Simultaneous (all submit, then reveal)
- **What does the server deal/generate?** Cards, letters, words
- **What does each player submit?** Card pick, word, letter guess
- **Win condition?** Most points, most cards, most letters guessed
- **How many rounds?** 1 or multiple
- **Does each player get PRIVATE data?** If yes, you need `sendToPlayer`
- **What does the REST endpoint return?** Games played, words chosen, points, etc.

### Step 2: Add `sendToPlayer` if Needed (1 min)

If players receive private data, add to `EventService.java`:

```java
public void sendToPlayer(String alias, Event<?> event) {
    messagingTemplate.convertAndSend("/topic/updates/" + alias, event);
}
```

### Step 3: Create Your GameLogic Implementation (15-20 min)

Create `Server/src/main/java/mpp/server/service/YourGameLogic.java`:

```java
@Service
public class AnagrameLogic implements GameLogic {

    private final ConfigService configService;
    private final MoveService moveService;
    private final RoundService roundService;
    private final GameService gameService;
    private final EventService eventService; // only if you need sendToPlayer

    // Constructor injection...

    @Override
    public void setupGame(Game game) {
        // 1. Generate server data (letters, cards, words)
        // 2. Save via configService.addItems() or dealToPlayer()
        // 3. If private: eventService.sendToPlayer(alias, handEvent)
        // 4. If shared: data will be visible via getPlayerView()
        // 5. Init first round if multi-round: roundService.initFirstRound(game)
    }

    @Override
    public Map<String, Object> processMove(Game game, String alias, Map<String, Object> moveData) {
        // 1. Extract value from moveData: moveData.get("value")
        // 2. Validate the move (turn check, legal move, etc.)
        // 3. Apply game rules, compute result and points
        // 4. Persist: moveService.recordValueMove(game, player, round, value, result, points)
        // 5. Advance turn or round if needed
        // 6. Return result map (broadcast to all clients)
    }

    @Override
    public boolean isGameOver(Game game) {
        // Check: all rounds done? all cards played? all letters guessed?
    }

    @Override
    public String determineWinner(Game game) {
        // Compare points across players, return winner alias
    }

    @Override
    public Map<String, Object> getPlayerView(Game game, String alias) {
        // Return what THIS player can see:
        // - Their own hand/items
        // - Public game state (round, turn, revealed items)
        // - NOT other players' private data
    }

    @Override
    public Map<String, Object> getRestData(Long gameId) {
        // Build the response for exam point 4
        // Use configService, moveService, statsService to query
    }
}
```

### Step 4: Adapt the Frontend `main.ts` (10 min)

The template provides:

- `PlayerHandComponent` for displaying/selecting cards, letters, words
- `RoundTrackerComponent` for round progress
- `LeaderboardComponent` for final scores
- `GameStateComponent` for phase management
- Text input + submit button for value-based moves

Adapt:

- Change labels ("Your Cards" vs "Your Letters" vs "Your Words")
- Show/hide the text input vs card selection based on your subject
- Add subject-specific display (e.g., C/V pattern for Ghiceste Cuvantul)
- Handle `ROUND_REVEAL` to show all players' simultaneous choices

### Step 5: Test (5 min)

1. Start backend: `./gradlew Server:bootRun`
2. Start frontend: `cd NgClient && ng serve`
3. Open two browser tabs, login as alice/alice123 and bob/bob123
4. Create game in tab 1, join in tab 2
5. Play through a game
6. Test REST endpoint: `GET http://localhost:8080/api/game/{gameId}/stats`

---

## Subject-Specific Quick Reference

### Anagrame

| Aspect | Value |
|---|---|
| Turn mode | Simultaneous |
| Server deals | Letters to ALL (shared, use broadcast) |
| Player submits | A word formed from the letters |
| Rounds | Multiple (repeat with new letters) |
| Win condition | Most correct words / points |
| Private data? | No — letters are shared |
| REST returns | Games played by participant, words chosen, points |

### Razboi (War)

| Aspect | Value |
|---|---|
| Turn mode | Simultaneous |
| Server deals | 4 cards EACH from {6,7,8,9,J,Q,K,A} (PRIVATE — need `sendToPlayer`) |
| Player submits | Pick one card from hand |
| Rounds | Repeat until all cards played (4 rounds) |
| Win condition | Most cards won total |
| Private data? | Yes — each player's hand is secret until played |
| REST returns | Participants, cards per player, winner, cards won |

### Ghiceste Cuvantul

| Aspect | Value |
|---|---|
| Turn mode | Sequential (players take turns guessing) |
| Server deals | Nothing — players propose words |
| Player submits | Phase 1: a 3-letter word. Phase 2: guess a letter in someone's word |
| Rounds | Continues until all letters guessed |
| Win condition | Most letters guessed (most points) |
| Private data? | Yes — each word is private, others see C/V pattern |
| REST returns | All letters proposed by player in a game, points obtained |

---

## File Structure Reference

```
SimpleRestTemplate/
├── Model/src/main/java/mpp/model/
│   ├── Player.java          # username + password
│   ├── Game.java             # game state, players, rounds, config items
│   ├── GameStatus.java       # WAITING → IN_PROGRESS → FINISHED
│   ├── Choice.java           # player action: value, result, points
│   ├── ConfigItem.java       # dealt data: cards, letters, words (per owner)
│   ├── Round.java            # round tracking with roundData
│   └── Identifiable.java     # generic ID interface
│
├── Repository/src/main/java/mpp/repository/
│   ├── CrudRepository.java           # base interface
│   ├── AbstractHibernateCrudRepo.java # base implementation
│   ├── PlayerRepository.java + impl/
│   ├── GameRepository.java + impl/
│   ├── ChoiceRepository.java + impl/
│   ├── ConfigItemRepository.java + impl/
│   ├── RoundRepository.java + impl/
│   └── HibernateUtils.java
│
├── Server/src/main/java/mpp/server/
│   ├── ServerApp.java
│   ├── DataInitializer.java          # test players + sample game
│   ├── config/                       # Hibernate, Security, WebSocket configs
│   ├── security/                     # JWT auth (don't touch)
│   ├── exception/                    # global error handler
│   ├── rest/
│   │   ├── AuthController.java       # login/logout (don't touch)
│   │   └── GameController.java       # create/join/move/state/stats
│   └── service/
│       ├── GameLogic.java            # ★ INTERFACE — implement this ★
│       ├── MainService.java          # orchestrator (don't touch)
│       ├── EventService.java         # WebSocket broadcast (add sendToPlayer if needed)
│       ├── dto/Event.java + EventType.java
│       └── core/                     # reusable services (don't touch)
│           ├── GameService.java      # create, join, finish
│           ├── MoveService.java      # validate turn, record move, advance turn
│           ├── RoundService.java     # init round, advance round
│           ├── ConfigService.java    # deal items, mark used, query
│           └── StatsService.java     # game history queries
│
└── NgClient/src/app/
    ├── models/models.ts              # DTOs matching backend
    ├── services/
    │   ├── api.service.ts            # HTTP + auth (don't touch)
    │   ├── game.service.ts           # game API calls
    │   └── websocket.service.ts      # WS subscription (don't touch)
    └── components/
        ├── login/login.ts            # login form (don't touch)
        ├── main/main.ts              # ★ ADAPT THIS for your subject ★
        ├── game-state/               # phase display (reusable)
        ├── player-hand/              # card/letter/word display (reusable)
        ├── round-tracker/            # round progress (reusable)
        └── leaderboard/              # final scores (reusable)
```

---

## Common Patterns Cheat Sheet

**Deal items to a player (in setupGame):**
```java
List<String> cards = List.of("A", "K", "7", "9");
configService.dealToPlayer(game, cards, alias);
// Then send privately:
eventService.sendToPlayer(alias, new Event<>(EventType.HAND_DEALT, cards));
```

**Simultaneous mode (all submit before reveal):**
```java
// In processMove:
moveService.validateTurn(game, alias, true, round.getId()); // simultaneous=true
moveService.recordValueMove(game, player, round, value, "PENDING", 0);

if (moveService.haveAllPlayersMoved(game, round.getId())) {
    // All submitted — reveal results, compute winner, broadcast ROUND_REVEAL
    List<Choice> moves = moveService.getRoundMoves(game.getId(), round.getId());
    // ... compute results ...
    eventService.broadcast(new Event<>(EventType.ROUND_REVEAL, revealData));
}
```

**Sequential turns:**
```java
// In processMove:
moveService.validateTurn(game, alias); // checks game.currentTurn == alias
moveService.recordValueMove(game, player, round, value, result, points);
moveService.advanceTurn(game); // moves to next player
```

**Advance round:**
```java
boolean wasLast = roundService.advanceRound(game, nextRoundData);
if (wasLast) {
    // Game should end — isGameOver() will return true
}
```

**Query player's total points:**
```java
Player p = gameService.getPlayer(alias);
int total = moveService.getPlayerTotalPoints(game.getId(), p.getId());
```
