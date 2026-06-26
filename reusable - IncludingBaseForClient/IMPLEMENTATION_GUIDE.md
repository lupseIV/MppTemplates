# MPP Game Templates — Implementation Guide

Quick reference for building any exam subject using the reusable templates.

---

## 1. Architecture Overview

```
┌─────────────────────────────────────────────────────┐
│                  YOUR GAME SERVICE                   │
│            (copy TurnBasedGameService)                │
│                                                      │
│  processMove()  ← YOUR GAME LOGIC GOES HERE          │
│  join()         ← setup after lobby ready             │
│  createGame()   ← set requiredPlayers                 │
├──────────────────────────────────────────────────────┤
│  Composes these reusable services:                    │
│                                                      │
│  LobbyService ─── join/ready detection                │
│  TurnService ──── sequential or simultaneous turns    │
│  RoundService ─── round progression, scoring          │
│  GameSessionService ── lifecycle, in-memory state     │
│  ConfigurationService ── REST 2 config CRUD           │
│  PlayerStatsService ── REST 1 query history           │
│  EventService ──── WebSocket broadcast                │
└──────────────────────────────────────────────────────┘
```

**Dependency rule**: your game service injects the reusable services + repos it needs via constructor. Services inject interfaces, never implementations.

---

## 2. Backend Services — What Each Does

### 2.1 LobbyService

**Purpose**: Player join flow. Creates a lobby, validates alias against DB, detects when enough players joined.

**Key methods**:
- `createLobby(gameId, requiredPlayers)` — call once at game creation
- `joinLobby(gameId, alias)` — validates alias via `PlayerRepository`, broadcasts `PLAYER_JOINED`, sets `lobby.ready = true` when full
- `getPlayerOrder(gameId)` — returns join order (used for turn init)

**What to change**: `requiredPlayers` — set to 1 for single-player, 2 for two-player.

**No `@Transactional`** — only reads from DB.

---

### 2.2 GameSessionService

**Purpose**: Game lifecycle (WAITING → IN_PROGRESS → FINISHED) + generic in-memory data store.

**Key methods**:
- `createGame()` — persists `Game` entity, returns `gameId`. **@Transactional**
- `startGame(gameId, players)` — sets IN_PROGRESS, links players. **@Transactional**
- `endGame(gameId, winner, finalScores, roundsWon)` — calls `game.finish()`, persists. **@Transactional**
- `getSession(gameId).put(key, value)` / `.get(key)` — store arbitrary game state

**What to change**: in `join()`, after lobby ready, call `session.put("boardValues", ...)` to store subject-specific state.

---

### 2.3 TurnService

**Purpose**: Turn order enforcement. Two modes:

| Mode | Flag | Use for |
|------|------|---------|
| Sequential (default) | `simultaneousMode = false` | X-O, Barcute, Groapa — one player at a time |
| Simultaneous | `simultaneousMode = true` | Razboi, TOM — all submit, reveal together |

**Key methods**:
- `initTurns(gameId, players)` — sequential mode
- `initTurns(gameId, players, true)` — simultaneous mode
- `validateTurn(gameId, alias)` — throws if not your turn (sequential) or already moved (simultaneous)
- `recordMoveAndAdvance(gameId, alias)` — returns `true` when round complete

**For single-player games**: still use this with `players = [alias]`. Every move is "your turn" and `recordMoveAndAdvance` returns `true` immediately, so you handle the logic after each move.

**No `@Transactional`** — purely in-memory.

---

### 2.4 RoundService

**Purpose**: Round progression, per-round + total scoring.

**Key methods**:
- `initRounds(gameId, totalRounds, players)` — creates first `Round` entity. **@Transactional**
- `addPoints(gameId, alias, points)` — updates in-memory scores. **No @Transactional**
- `endRound(gameId)` — persists round result, creates next round, returns `true` if last round. **@Transactional**
- `getCurrentRound(gameId)`, `getTotalScores(gameId)`, `getOverallWinner(gameId)` — queries

**For no-round games** (X-O, Groapa, Indiciu): skip this service entirely. Track points in `GameSession.data` instead.

---

### 2.5 ConfigurationService

**Purpose**: REST 2 pattern — add/modify game configuration with validation.

**Key methods**:
- `addConfiguration(gameId, values, owner)` — saves string configs (letters, words). **@Transactional**
- `addNumericConfiguration(gameId, values, owner)` — saves numeric configs (positions, scores). **@Transactional**
- `getByGame(gameId)`, `getByGameAndOwner(gameId, owner)`, `getUnused(gameId, owner)` — queries

**What to change per subject**:
- Add validation in your controller before calling (e.g. "3 positions must be adjacent" for Barcute REST 2)
- The owner field differentiates: `"server"`, `"player1"`, player alias, etc.

---

### 2.6 PlayerStatsService

**Purpose**: REST 1 pattern — filtered game history queries.

**Key methods**:
- `getPlayerGames(alias)` — all finished games with round/choice breakdown
- `getWonGamesWithMinPoints(alias, minPoints)` — filtered won games
- `getCareerStats(alias)` — total games, wins, avg points

**What to change per subject**:
- Add new query methods for subject-specific filters (e.g. "games where player hit at least 1 boat position")
- Modify `toGameSummary()` to include subject-specific fields

---

### 2.7 EventService

**Purpose**: Broadcasts `Event<T>` to all WebSocket clients on `/topic/updates`.

**Usage**: `eventService.broadcast(new Event<>(EventType.MOVE_MADE, moveEvent))`

**Never change this.** All services already use it.

---

## 3. The Flow — How Services Compose

### Single-player game (Groapa, Indiciu, Memory, etc.)

```
1. createGame()
   → sessionService.createGame()           // persists Game
   → lobbyService.createLobby(gameId, 1)   // single player

2. join(gameId, alias)
   → lobbyService.joinLobby(gameId, alias) // validates, lobby.ready = true
   → sessionService.startGame(gameId, [alias])
   → turnService.initTurns(gameId, [alias])
   → [optional] roundService.initRounds(gameId, N, [alias])
   → [setup] load config into session.put(...)

3. processMove(gameId, alias, moveData)     // ★ YOUR LOGIC ★
   → turnService.validateTurn(gameId, alias)
   → compute result, points
   → persist Choice to DB
   → roundService.addPoints(gameId, alias, points)  // if using rounds
   → turnService.recordMoveAndAdvance(gameId, alias) → always true (1 player)
   → check game-over condition
   → if over: sessionService.endGame(...)
   → return MoveEvent for broadcast

4. REST endpoints
   → REST 1: playerStatsService.getPlayerGames(alias) + custom filter
   → REST 2: configurationService.addConfiguration(...) + validation
```

### Two-player game (X-O, Barcute)

Same flow but `requiredPlayers = 2` and `turnService.initTurns(gameId, [p1, p2])`. The `processMove` loop alternates turns automatically via `recordMoveAndAdvance`.

---

## 4. Model Entities — Quick Reference

| Entity | Fields for games | Use for |
|--------|-----------------|---------|
| **Game** | status, boardSize, currentRound, totalRounds, winner, startedAt, duration | Central entity |
| **Player** | username, password | Auth + join |
| **Position** | row, col, owner, label | Grid cells: boats, pits, clue positions, X/O marks |
| **ConfigItem** | value, numericValue, owner, order, used | Letters+values, words, card decks |
| **Choice** | row, col, value, extraValue, result, points, order | Player guesses/moves |
| **Round** | roundNumber, description, completed, points | Multi-round tracking |

---

## 5. Frontend Components — Signal API

All components use Angular 21 signal-based inputs/outputs. In your `main.ts`, pass signals directly.

### 5.1 GameGridComponent

```typescript
import { GameGridComponent, GridCell, CellClickEvent } from '../game-grid/game-grid.component';

// In your component:
board = signal<GridCell[][]>(this.initBoard(4));  // 4x4

// Template:
<app-game-grid
  [size]="4"
  [cells]="board()"
  [clickable]="phase() === 'playing'"
  [label]="'Game Board'"
  (cellClick)="onCellClick($event)">
</app-game-grid>
```

**Inputs** (all signal-based):
- `size: input(3)` — square grid NxN
- `rows: input(0)`, `cols: input(0)` — override for rectangular grids
- `cells: input<GridCell[][]>([])` — 2D array of `{display, style}`
- `clickable: input(false)` — enables click events
- `cellSize: input(52)` — pixel size per cell
- `label: input('')` — header text

**Output**: `cellClick: output<CellClickEvent>()` — emits `{row, col}`

**Cell styles**: `'default' | 'hit' | 'miss' | 'ship' | 'selected' | 'highlight' | 'empty'`

**Helper — init empty board**:
```typescript
initBoard(size: number): GridCell[][] {
  return Array.from({length: size}, () =>
    Array.from({length: size}, () => ({display: '', style: 'default'}))
  );
}
```

---

### 5.2 GameStateComponent

```typescript
import { GameStateComponent, GamePhase } from '../game-state/game-state.component';

phase = signal<GamePhase>('not-started');
statusMsg = signal('');
scores = signal(new Map<string, number>());

<app-game-state
  [phase]="phase()"
  [statusMsg]="statusMsg()"
  [scores]="scores()"
  [winner]="winner()"
  (playAgain)="resetGame()">

  <div slot="setup">
    <!-- your setup UI: alias input, join button -->
  </div>

  <div slot="playing">
    <!-- your game UI: grid, hand, tracker -->
  </div>

  <div slot="finished">
    <!-- your end UI: leaderboard -->
  </div>
</app-game-state>
```

**Inputs**: `phase`, `statusMsg`, `players` (string[]), `scores` (Map), `winner`
**Output**: `playAgain: output<void>()`
**Phases**: `'not-started' | 'waiting' | 'playing' | 'finished'`

---

### 5.3 LeaderboardComponent

```typescript
import { LeaderboardComponent, LeaderboardEntry } from '../leaderboard/leaderboard.component';

leaderboard = signal<LeaderboardEntry[]>([]);

<app-leaderboard
  [entries]="leaderboard()"
  [columns]="['alias', 'score', 'duration']"
  [title]="'Clasament'"
  [highlightAlias]="myAlias()">
</app-leaderboard>
```

**Inputs**: `entries`, `columns` (string[]), `title`, `sortBy`, `sortDir` ('asc'|'desc'), `highlightAlias`
Auto-sorts by `sortBy`. Duration column auto-formats as mm:ss.

---

### 5.4 PlayerHandComponent

```typescript
import { PlayerHandComponent, HandItem, HandSelectEvent } from '../player-hand/player-hand.component';

letters = signal<HandItem[]>([
  {id: 1, display: 'A', style: 'default'},
  {id: 2, display: 'B', style: 'default'},
]);

<app-player-hand
  [items]="letters()"
  [label]="'Your Letters'"
  [selectable]="phase() === 'playing'"
  (itemSelect)="onLetterPick($event)">
</app-player-hand>
```

**Inputs**: `items` (HandItem[]), `label`, `selectable`, `multiSelect`, `emptyMsg`
**Output**: `itemSelect: output<HandSelectEvent>()` — emits `{item, index}`
**Item styles**: `'default' | 'selected' | 'used' | 'correct' | 'wrong' | 'hidden'`

---

### 5.5 RoundTrackerComponent

```typescript
import { RoundTrackerComponent, RoundResult } from '../round-tracker/round-tracker.component';

currentRound = signal(1);
roundResults = signal<RoundResult[]>([]);

<app-round-tracker
  [currentRound]="currentRound()"
  [totalRounds]="3"
  [roundResults]="roundResults()"
  [showResults]="true">
</app-round-tracker>
```

**Inputs**: `currentRound`, `totalRounds`, `roundResults` (RoundResult[]), `showResults`
Each `RoundResult`: `{round: number, description: string, points: number}`

---

### 5.6 ParticipantTableComponent

Only for jury-type subjects (talent show, corector). Not used in the grid/card games.

---

## 6. Main Component Pattern

Your `main.ts` composes everything:

```typescript
import { Component, effect, inject, OnDestroy, OnInit, signal, computed } from '@angular/core';
import { ApiService } from '../../services/api.service';
import { WebSocketService } from '../../services/websocket.service';
import { GameStateComponent, GamePhase } from '../game-state/game-state.component';
import { GameGridComponent, GridCell, CellClickEvent } from '../game-grid/game-grid.component';
import { LeaderboardComponent, LeaderboardEntry } from '../leaderboard/leaderboard.component';
import { RoundTrackerComponent, RoundResult } from '../round-tracker/round-tracker.component';

@Component({
  selector: 'app-main',
  standalone: true,
  imports: [GameStateComponent, GameGridComponent, LeaderboardComponent, RoundTrackerComponent],
  template: `
    <app-game-state [phase]="phase()" [statusMsg]="statusMsg()"
                    [scores]="scores()" [winner]="winner()"
                    (playAgain)="resetGame()">

      <div slot="setup">
        <input #aliasInput placeholder="Enter alias" />
        <button (click)="joinGame(aliasInput.value)">Join</button>
      </div>

      <div slot="playing">
        <app-round-tracker [currentRound]="currentRound()"
                           [totalRounds]="totalRounds()"
                           [roundResults]="roundResults()">
        </app-round-tracker>

        <app-game-grid [size]="boardSize()"
                       [cells]="board()"
                       [clickable]="true"
                       (cellClick)="onCellClick($event)">
        </app-game-grid>
      </div>

      <div slot="finished">
        <app-leaderboard [entries]="leaderboard()"
                         [columns]="['alias', 'score', 'duration']">
        </app-leaderboard>
      </div>
    </app-game-state>
  `
})
export class MainComponent implements OnInit, OnDestroy {
  private api = inject(ApiService);
  private ws  = inject(WebSocketService);

  // ── State signals ──
  phase        = signal<GamePhase>('not-started');
  statusMsg    = signal('');
  board        = signal<GridCell[][]>([]);
  currentRound = signal(1);
  totalRounds  = signal(3);
  roundResults = signal<RoundResult[]>([]);
  scores       = signal(new Map<string, number>());
  winner       = signal('');
  leaderboard  = signal<LeaderboardEntry[]>([]);
  boardSize    = signal(4);
  gameId       = signal<number | null>(null);
  alias        = signal('');

  constructor() {
    // ── Reactive WebSocket handler ──
    effect(() => {
      const event = this.ws.incomingEvent();
      if (!event) return;

      switch (event.type) {
        case 'GAME_STARTED':
          this.phase.set('playing');
          break;
        case 'MOVE_MADE':
          // update board, scores from event.data
          break;
        case 'ROUND_ENDED':
          // update currentRound, roundResults
          break;
        case 'GAME_OVER':
          this.phase.set('finished');
          // set winner, leaderboard from event.data
          break;
      }
    });
  }

  ngOnInit() {
    // Load leaderboard on init
    this.api.get<LeaderboardEntry[]>('/leaderboard').subscribe(data => {
      this.leaderboard.set(data);
    });
  }

  joinGame(alias: string) {
    this.alias.set(alias);
    this.phase.set('waiting');
    this.api.post('/game/join', { alias }).subscribe((res: any) => {
      this.gameId.set(res.gameId);
    });
  }

  onCellClick(e: CellClickEvent) {
    this.api.post(`/game/${this.gameId()}/move`, {
      alias: this.alias(), row: e.row, col: e.col
    }).subscribe();
  }

  resetGame() {
    this.phase.set('not-started');
    this.board.set(this.initBoard(this.boardSize()));
  }

  ngOnDestroy() { this.ws.disconnect(); }

  private initBoard(size: number): GridCell[][] {
    return Array.from({length: size}, () =>
      Array.from({length: size}, () => ({display: '', style: 'default'}))
    );
  }
}
```

---

## 7. Subject-Specific Recipes

### S5 — Barcute (5x5, boat guessing, 3 rounds)

**Backend**:
- `requiredPlayers = 1`, `boardSize = 5`, `totalRounds = 3`
- Setup: generate 3 adjacent `Position(owner="boat")` per round
- `processMove(row, col)`: check `game.hasPositionAt(row, col, "boat")` → hit=5pts, miss=-3pts + compute min euclidean distance to nearest boat cell
- Persist `Choice(row, col, result="HIT"/"MISS", points)`
- REST 1: `getPlayerGames(alias)` filtered to games where any choice has `result="HIT"`
- REST 2: `addConfiguration()` + validate 3 positions are adjacent on same row or column

**Frontend**: `GameGrid(5)` + `RoundTracker(3)` + `Leaderboard`

---

### S4 — Letter Numbers (4 letters, player vs server picks)

**Backend**:
- `requiredPlayers = 1`, `totalRounds = 4`
- Setup: load 4 `ConfigItem(value=letter, numericValue=N, owner="server")`
- `processMove(letter)`: player picks letter → server picks random letter → compare numericValues → higher wins sum of both, equal subtract player's value
- Persist `Choice(value=playerLetter, extraValue=serverLetter, points)`
- REST 1: games where any choice has `value == extraValue` (same letter)
- REST 2: `addConfiguration()` for new letter+value set, validate values 1-10

**Frontend**: `PlayerHand(4 letters)` + `RoundTracker(4)` + `Leaderboard`

---

### S4 — X-O Tic-tac-toe (3x3, vs computer)

**Backend**:
- `requiredPlayers = 1`, `boardSize = 3`, no rounds (skip RoundService)
- `processMove(row, col)`: place X → computer places O on random empty cell → check win/lose/draw
- Win=10pts, lose=-10pts, draw=5pts
- Persist `Choice(row, col, value="X", result="WIN"/"LOSE"/"DRAW")` for player move, separate choice for computer
- Keep board state in `session.put("boardState", int[][])` 
- REST 1: `getWonGamesWithMinPoints(alias, 1)` sorted by duration desc
- REST 2: mark a position for a game — create `Choice` via REST

**Frontend**: `GameGrid(3)` + `Leaderboard(['alias', 'score', 'duration'])`

---

### S3 — Memory (5 word pairs, 10 positions)

**Backend**:
- `requiredPlayers = 1`, no rounds (attempt-based)
- Setup: load 5 words from DB, create 10 `ConfigItem(value=word, numericValue=positionIndex, owner="server")` — each word appears at 2 positions, shuffle
- `processMove(pos1, pos2)`: reveal both → match=3pts (mark used), mismatch=-2pts → end if all 5 found or 10 attempts
- Persist `Choice(value=pos1, extraValue=pos2, result="MATCH"/"MISMATCH", points)`
- Track attempts in `session.put("attempts", count)`, matched pairs in `session.put("matched", Set)`
- REST 1: player alias, position pairs tried, config, total points
- REST 2: modify a saved config — update `ConfigItem` values

**Frontend**: `GameGrid(2, 5)` or `GameGrid(1, 10)` — cells show "?" when hidden, word when revealed. `Leaderboard(['alias', 'score', 'duration'])`

---

### S2 — Groapa (4x4, navigate rows avoiding pits)

**Backend**:
- `requiredPlayers = 1`, `boardSize = 4`, no rounds (row-by-row)
- Setup: create 5 `Position(row, col, owner="pit")`, at least 1 per row
- `processMove(col)`: current row from `session.get("currentRow")` → check `game.hasPositionAt(row, col, "pit")` → pit=game over, safe=points equal to row+1
- Persist `Choice(row, col, result="SAFE"/"PIT", points)`
- Advance row. If row==3 and safe → game complete
- REST 1: `getPlayerGames(alias)` — show config (pit positions), proposed positions, points, duration
- REST 2: add new pit position — create `Position` via ConfigurationService

**Frontend**: `GameGrid(4)` — reveal row by row, highlight current row. `Leaderboard(['alias', 'score', 'duration'])`

---

### S1 — Indiciu (4x4, find clue position, max 4 attempts)

**Backend**:
- `requiredPlayers = 1`, `boardSize = 4`, no rounds (attempt-based, max 4)
- Setup: create 1 `Position(row, col, owner="clue", label="Mergi la usa 4!")` 
- `processMove(row, col)`: check `game.hasPositionAt(row, col, "clue")` → correct=game ends, wrong=show euclidean distance
- Persist `Choice(row, col, result="CORRECT"/"WRONG", value=distanceString, points)`
- Track attempts in `session.put("attempts", count)`. Max 4.
- REST 1: `getPlayerGames(alias)` — show attempts, positions tried, clue text (empty if not found)
- REST 2: add new config — create `Position(clue)` + set label to clue text

**Frontend**: `GameGrid(4)` — clicked cells show distance. `Leaderboard(['alias', 'date', 'attempts', 'clueText'])`

**Distance formula**: `Math.sqrt(Math.pow(r1-r2, 2) + Math.pow(c1-c2, 2))`

---

## 8. Core Services (DB-Only, No In-Memory State)

Located in `server/service/core/`. These replace the original in-memory services.

### How they differ from the original services

| Original (server/service/) | Core (server/service/core/) | Change |
|---|---|---|
| LobbyService + GameSessionService | **GameService** | No lobby map, no session map. Uses Game entity directly |
| TurnService | **MoveService** | No turn map. Turn from `game.currentTurn`, "already moved" from Choice query |
| RoundService | **RoundService** | No round state map. Uses `game.currentRound` + Round entities |
| ConfigurationService | **ConfigService** | Same approach, adds Position CRUD too |
| PlayerStatsService | **StatsService** | Cleaner DTOs as records |
| TurnBasedGameService | **MainService** | Only file you rewrite per subject. Has `activeWebSockets` map |

### MainService — the only file you change

```
MainService
├── Constants: REQUIRED_PLAYERS, BOARD_SIZE, TOTAL_ROUNDS, MAX_ATTEMPTS,
│              SIMULTANEOUS_MODE, NEEDS_CONFIG
├── activeWebSockets: Map<sessionId, alias>    ← only in-memory map
├── createGame()         → delegates to GameService
├── joinGame()           → delegates to GameService + calls setupGame()
├── submitPlayerConfig() ← PATTERN C: config-before-start
├── setupGame()          ← CUSTOMIZE: load config / deal hands
├── processMove()        ← CUSTOMIZE: your game logic
├── shouldEndRound()     ← CUSTOMIZE: round-end condition
├── REST 1 methods       → delegates to StatsService
├── REST 2 methods       → delegates to ConfigService + your validation
├── broadcast()          → sends to /topic/updates via SimpMessagingTemplate
└── sendToPlayer()       → sends to /topic/updates/{alias} (private data)
```

### Supported patterns (set constants in MainService)

| Pattern | Constant | Used for |
|---|---|---|
| A. Sequential turns | `SIMULTANEOUS_MODE = false` | X-O, Groapa, Indiciu, Barcute |
| B. Simultaneous choices | `SIMULTANEOUS_MODE = true` | Razboi, TOM |
| C. Config before start | `NEEDS_CONFIG = true` | Barcute (boat placement), Avioane |
| D. Server deals hand | call `configService.dealToPlayer()` in `setupGame()` | Razboi (cards), Letter (tiles) |
| E. Max attempts | `MAX_ATTEMPTS = N` | Indiciu (4), Memory (10) |

### Flow with core services

```
1. createGame()
   → gameService.createGame(BOARD_SIZE, TOTAL_ROUNDS, MAX_ATTEMPTS)

2. joinGame(gameId, alias)
   → gameService.joinGame(gameId, alias, REQUIRED_PLAYERS, NEEDS_CONFIG)
   → if NEEDS_CONFIG && full: status → CONFIGURING, broadcast AWAITING_CONFIG
   → if !NEEDS_CONFIG && full: status → IN_PROGRESS, setupGame(), broadcast GAME_STARTED

2b. submitPlayerConfig(gameId, alias, positions)   [PATTERN C only]
   → configService.addPositions(game, positions, alias, null)
   → when all submitted: gameService.startAfterConfig(gameId), setupGame()

3. processMove(gameId, alias, row, col, value)
   → game = gameService.getGame(gameId)
   → moveService.validateTurn(game, alias, SIMULTANEOUS_MODE, roundId)
   → moveService.hasReachedMaxAttempts(game, playerId)     // PATTERN E
   → YOUR LOGIC: compute result + points
   → moveService.recordGridMove(game, player, round, ...)
   → if sequential: moveService.advanceTurn(game)           // PATTERN A
   → if simultaneous && allMoved: broadcast ROUND_REVEAL    // PATTERN B
   → if roundOver: roundService.advanceRound(game)
   → if gameOver: gameService.finishGame(gameId, winner)
   → broadcast result
```

---

## 9. REST Controller Pattern

```java
@RestController
@RequestMapping("/api/game")
public class GameController {

    private final YourGameService gameService;
    private final PlayerStatsService statsService;
    private final ConfigurationService configService;

    // constructor injection...

    @PostMapping("/create")
    public Long createGame() {
        return gameService.createGame(1); // requiredPlayers
    }

    @PostMapping("/{id}/join")
    public void join(@PathVariable Long id, @RequestBody JoinRequest req) {
        gameService.join(id, req.alias());
    }

    @PostMapping("/{id}/move")
    public MoveEvent move(@PathVariable Long id, @RequestBody MoveRequest req) {
        MoveEvent event = gameService.processMove(id, req.alias(), req.row(), req.col());
        return event; // also broadcast via WebSocket
    }

    // REST 1
    @GetMapping("/stats/{alias}")
    public List<PlayerStatsService.GameSummary> getStats(@PathVariable String alias) {
        return statsService.getPlayerGames(alias);
    }

    // REST 2
    @PostMapping("/{id}/config")
    public List<ConfigItem> addConfig(@PathVariable Long id, @RequestBody ConfigRequest req) {
        // validate here per subject
        return configService.addConfiguration(id, req.values(), req.owner());
    }
}
```

---

## 9. @Transactional Rules

| Where | @Transactional? | Why |
|-------|-----------------|-----|
| Repo implementations | NO | Repos don't own transactions |
| Service write methods (save, update, delete) | YES | Service owns the unit of work |
| Service read-only methods | NO | No writes to protect |
| `processMove()` | YES | Persists Choice + updates Game |
| `addPoints()` | NO | In-memory only |
| Controller methods | NO | Let service handle it |

---

## 10. Frontend Base Client (`base-client-angular/`)

### File structure

```
base-client-angular/
├── app/
│   ├── models/models.ts          ← all DTOs + event types (synced with backend records)
│   ├── services/
│   │   ├── api.service.ts        ← generic CRUD helpers (get/post/put/delete) + auth
│   │   ├── game.service.ts       ← game-specific API calls (wraps ApiService)
│   │   └── websocket.service.ts  ← STOMP + broadcast + player-private subscriptions
│   ├── components/
│   │   ├── login/login.ts        ← login form → ws.connect(alias) on success
│   │   └── main/main.ts          ← game flow template with event handlers
│   ├── app.ts                    ← root: reconnects WS on refresh if logged in
│   ├── app.routes.ts             ← /login → /main
│   └── app.config.ts             ← providers
```

### Services

**ApiService** — generic HTTP + auth. Keep untouched. Your game service wraps it.
- `get<T>(path)`, `post<T>(path, body)`, `put<T>(path, body)`, `delete<T>(path)`
- `login(req)`, `logout()` — set JWT cookie + localStorage username
- `loading`, `error`, `loggedIn`, `username` signals

**GameService** — game-specific API calls. Adapt endpoint paths per subject.
- `createGame()`, `joinGame(id, alias)`, `processMove(id, alias, row, col, value)`
- `submitConfig(id, alias, positions)` — Pattern C
- `getPlayerGames(alias)`, `getWonGames(alias)` — REST 1
- `addPositionConfig(...)`, `addItemConfig(...)` — REST 2

**WebSocketService** — STOMP with two subscriptions:
- `/topic/updates` → `incomingEvent` signal (broadcast: GAME_STARTED, MOVE_MADE, etc.)
- `/topic/updates/{alias}` → `playerEvent` signal (private: HAND_DEALT)
- `connect(alias)` — subscribes to both, called on login AND on page refresh
- `disconnect()` — unsubscribes both, cleans up

### Event type → signal mapping

| Server broadcast type | Frontend signal | Data type |
|---|---|---|
| `PLAYER_JOINED` | `incomingEvent` | `string` (alias) |
| `AWAITING_CONFIG` | `incomingEvent` | `number` (gameId) |
| `CONFIG_SUBMITTED` | `incomingEvent` | `string` (alias) |
| `GAME_STARTED` | `incomingEvent` | `number` (gameId) |
| `MOVE_MADE` | `incomingEvent` | `MoveResult` |
| `ROUND_REVEAL` | `incomingEvent` | `ChoiceDto[]` |
| `GAME_OVER` | `incomingEvent` | `GameOver` |
| `HAND_DEALT` | `playerEvent` | `ConfigItem[]` |

### MainComponent game state signals

```typescript
game = signal<Game | null>(null);             // current game entity
lastMove = signal<MoveResult | null>(null);   // last move result
gameOver = signal<GameOver | null>(null);      // game over info
hand = signal<ConfigItem[]>([]);              // Pattern D: dealt items
roundReveals = signal<ChoiceDto[]>([]);       // Pattern B: simultaneous reveals
```

### Reconnect flow

```
App.ngOnInit()
  → if api.loggedIn(): ws.connect(api.username())
    → STOMP connects, subscribes to /topic/updates + /topic/updates/{alias}
    → built-in reconnectDelay: 5000ms for dropped connections

Login.onLogin()
  → api.login() → ws.connect(username) → router.navigate('/main')

App.logout()
  → api.logout() → ws.disconnect() → router.navigate('/login')
```

---

## 11. Checklist — New Subject with Core Services

1. Copy `core/MainService.java` → rename to `YourSubjectService.java`
2. Set constants: `REQUIRED_PLAYERS`, `BOARD_SIZE`, `TOTAL_ROUNDS`, `MAX_ATTEMPTS`, `SIMULTANEOUS_MODE`, `NEEDS_CONFIG`
3. Fill in `setupGame()` — create config via `configService` / `dealToPlayer()`
4. Write `processMove()` — your game logic (the only real work)
5. Add REST 1 filter logic (or use `statsService` methods directly)
6. Add REST 2 validation before calling `configService`
7. Create controller that delegates to your service
8. Copy `main.ts` → compose the right reusable frontend components
9. Adapt `game.service.ts` endpoint paths if your controller routes differ
10. Wire WebSocket `effect()` to update signals from server events
11. Done — core services + base client services stay untouched
