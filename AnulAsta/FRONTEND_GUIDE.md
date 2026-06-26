# Frontend Implementation Guide

## File Structure

```
base-client-angular/app/
├── app.ts                          ← App shell with nav bar + logout
├── app.routes.ts                   ← Routes: /login, /game, /rest1, /rest2
├── app.config.ts                   ← Providers (router, httpClient)
├── components/
│   ├── login/login.ts              ← Login form → JWT cookie + WS connect
│   └── main/main.ts                ← BOILERPLATE reference (raw patterns, no components)
├── pages/
│   ├── game-page/game-page.ts      ← ★ MAIN GAME PAGE (integrates all components)
│   ├── rest1-page/rest1-page.ts    ← REST 1: player game history
│   └── rest2-page/rest2-page.ts    ← REST 2: config CRUD form
├── services/
│   ├── api.service.ts              ← Base HTTP + auth (login/logout, get/post/put/delete)
│   ├── game.service.ts             ← Game API calls (create/join/move/config/stats)
│   └── websocket.service.ts        ← STOMP WS (broadcast + player-private signals)
└── models/models.ts                ← All TypeScript interfaces + event types

Reusable components (standalone files, import path relative):
├── game-grid/game-grid.component.ts
├── game-state/game-state.component.ts
├── player-hand/player-hand.component.ts
├── round-tracker/round-tracker.component.ts
├── leaderboard/leaderboard.component.ts
└── participant-table/participant-table.component.ts
```

---

## How the Architecture Works

1. **Login** → `api.login()` sets JWT cookie + `ws.connect(alias)` subscribes to WS
2. **Navigate to /game** → `game-page.ts` manages the full game lifecycle
3. **Player actions** → REST calls via `game.service.ts` → server processes → broadcasts via WS
4. **WS events** → `ws.incomingEvent()` signal fires → `effect()` in game-page handles it
5. **Component updates** → Signals/computed update → Angular re-renders components

---

## Services (DO NOT MODIFY)

### ApiService (`api.service.ts`)
Base HTTP service. All requests include `withCredentials: true` for JWT cookie.

| Method | Use |
|--------|-----|
| `login(req)` | POST /api/auth/login → sets `loggedIn()`, `username()` signals |
| `logout()` | POST /api/auth/logout → clears signals |
| `get<T>(path)` | GET with auto loading/error handling |
| `post<T>(path, body)` | POST with auto loading/error handling |
| `put<T>(path, body)` | PUT with auto loading/error handling |
| `delete<T>(path)` | DELETE with auto loading/error handling |
| `loading()` | Signal: true while request in flight |
| `error()` | Signal: last error message or null |

### GameService (`game.service.ts`)
Game-specific API wrapper. Delegates to ApiService.

| Method | Endpoint | Use |
|--------|----------|-----|
| `createGame()` | POST /api/game/create | Create new game |
| `joinGame(gameId, alias)` | POST /api/game/{id}/join | Join game |
| `getGame(gameId)` | GET /api/game/{id} | Get game state |
| `getWaitingGames()` | GET /api/game/waiting | List joinable games |
| `processMove(gameId, alias, row, col, value)` | POST /api/game/{id}/move | Send a move |
| `submitConfig(gameId, alias, positions)` | POST /api/game/{id}/config/submit | Pattern C: submit config |
| `addItemConfig(...)` | POST /api/game/{id}/config/items | REST 2: add items |
| `addPositionConfig(...)` | POST /api/game/{id}/config/positions | REST 2: add positions |
| `getPlayerGames(alias)` | GET /api/game/stats/{alias} | REST 1: player history |
| `getWonGames(alias)` | GET /api/game/stats/{alias}/won | REST 1: won games |

### WebSocketService (`websocket.service.ts`)
STOMP over SockJS. Two subscriptions:

| Signal | Topic | Events |
|--------|-------|--------|
| `incomingEvent()` | `/topic/updates` | PLAYER_JOINED, GAME_STARTED, MOVE_MADE, ROUND_REVEAL, GAME_OVER |
| `playerEvent()` | `/topic/updates/{alias}` | HAND_DEALT (private data) |
| `connected()` | — | Connection status |

**Usage pattern:**
```typescript
effect(() => {
  const event = this.ws.incomingEvent();
  if (!event) return;
  switch (event.type) {
    case 'MOVE_MADE': /* update state */ break;
    case 'GAME_OVER': /* show results */ break;
  }
});
```

---

## Reusable Components — Detailed Reference

### 1. `<app-game-state>` — Game Phase Display

**File:** `game-state/game-state.component.ts`

Shows different UI based on game phase. Uses `ng-content` slots for custom content in each phase.

| Input | Type | Default | Description |
|-------|------|---------|-------------|
| `phase` | `'not-started' \| 'waiting' \| 'playing' \| 'finished'` | `'not-started'` | Current game phase |
| `statusMsg` | `string` | `''` | Status message shown in waiting/playing phases |
| `players` | `string[]` | `[]` | Player names (shown in waiting phase) |
| `scores` | `Map<string, number>` | `new Map()` | Score map (shown in finished phase) |
| `winner` | `string` | `''` | Winner name (shown in finished phase) |

| Output | Type | When |
|--------|------|------|
| `playAgain` | `void` | User clicks "Play Again" button in finished phase |

**Slots (ng-content):**
- `[slot=setup]` — shown in `not-started` phase (put create/join buttons here)
- `[slot=playing]` — shown in `playing` phase (put your game UI here)
- `[slot=finished]` — shown in `finished` phase (put leaderboard here)

**Use case:** Always include. It handles the entire game lifecycle display.

```html
<app-game-state [phase]="phase()" [statusMsg]="msg()" [winner]="winner()" (playAgain)="onCreate()">
  <div slot="setup">
    <button (click)="onCreate()">Create Game</button>
  </div>
  <div slot="playing">
    <!-- your game grid, hand, etc. -->
  </div>
  <div slot="finished">
    <app-leaderboard [entries]="scores()"></app-leaderboard>
  </div>
</app-game-state>
```

**How to compute `phase`:**
```typescript
readonly phase = computed<GamePhase>(() => {
  const g = this.game();
  if (!g) return 'not-started';
  if (g.status === 'WAITING' || g.status === 'CONFIGURING') return 'waiting';
  if (g.status === 'IN_PROGRESS') return 'playing';
  if (g.status === 'FINISHED') return 'finished';
  return 'not-started';
});
```

---

### 2. `<app-game-grid>` — Interactive Grid

**File:** `game-grid/game-grid.component.ts`

Renders an NxN (or NxM) grid of cells. Each cell has display text and a style class.

| Input | Type | Default | Description |
|-------|------|---------|-------------|
| `size` | `number` | `3` | Square grid shorthand (size×size). Ignored if rows/cols set. |
| `rows` | `number` | `0` | Explicit row count (overrides size) |
| `cols` | `number` | `0` | Explicit column count (overrides size) |
| `cellSize` | `number` | `52` | Cell size in pixels |
| `cells` | `GridCell[][]` | `[]` | 2D array of `{ display: string, style: string }` |
| `clickable` | `boolean` | `false` | Whether cells respond to clicks |
| `label` | `string` | `''` | Title above the grid |

| Output | Type | When |
|--------|------|------|
| `cellClick` | `{ row: number, col: number }` | User clicks a cell (only if clickable=true) |

**GridCell interface:**
```typescript
interface GridCell {
  display: string;  // text/emoji in cell: '💣', 'X', '5', ''
  style: string;    // CSS class suffix: 'default', 'hit', 'miss', 'ship', 'selected', 'highlight', 'empty'
}
```

**Built-in styles:** `cell-default`, `cell-hit` (red), `cell-miss` (gray), `cell-ship` (blue), `cell-selected` (green), `cell-highlight` (yellow), `cell-empty`

**Use cases:**
- **Groapa/Barcute:** 4×4 grid, click to guess, mark hits/misses
- **Indiciu:** grid with distance hints
- **Config placement:** clickable grid during CONFIGURING phase

**Example — building cells from move history:**
```typescript
readonly revealedMoves = signal<MoveResult[]>([]);

readonly gridCells = computed<GridCell[][]>(() => {
  const size = this.boardSize();
  const cells: GridCell[][] = Array.from({ length: size }, () =>
    Array.from({ length: size }, () => ({ display: '', style: 'default' }))
  );
  for (const m of this.revealedMoves()) {
    if (m.row !== null && m.col !== null) {
      cells[m.row][m.col] = {
        display: m.result === 'PIT' ? '💀' : `${m.points}`,
        style: m.result === 'PIT' ? 'hit' : 'selected'
      };
    }
  }
  return cells;
});
```

**Wiring cellClick to a move:**
```typescript
onCellClick(event: CellClickEvent): void {
  this.gameApi.processMove(this.game()!.id, this.myAlias(), event.row, event.col, null).subscribe();
}
```

---

### 3. `<app-player-hand>` — Selectable Items (Cards/Letters/Words)

**File:** `player-hand/player-hand.component.ts`

Displays clickable item buttons. Handles single/multi selection internally.

| Input | Type | Default | Description |
|-------|------|---------|-------------|
| `items` | `HandItem[]` | `[]` | Items to display |
| `label` | `string` | `''` | Title above the hand |
| `selectable` | `boolean` | `true` | Whether items can be clicked |
| `multiSelect` | `boolean` | `false` | Allow multiple selections |
| `emptyMsg` | `string` | `'No items.'` | Message when items array is empty |

| Output | Type | When |
|--------|------|------|
| `itemSelect` | `{ item: HandItem, index: number }` | User clicks an item |

**HandItem interface:**
```typescript
interface HandItem {
  id: string | number;   // unique identifier
  display: string;       // text shown: 'A', '7♠', 'Romania'
  disabled?: boolean;    // grayed out if true
  style?: string;        // 'default', 'selected', 'used', 'correct', 'wrong', 'hidden'
  tooltip?: string;      // hover text
}
```

**Use cases:**
- **TOM:** letters dealt to player → select one per category
- **Razboi (War):** cards dealt → select card to play
- **Anagrame:** letter tiles → select to form words
- **Value-only games:** list of answers/options to pick from

**Example — converting ConfigItem[] to HandItem[]:**
```typescript
readonly handItems = computed<HandItem[]>(() =>
  this.hand().map(ci => ({
    id: ci.id,
    display: ci.value,
    disabled: ci.used,
    style: ci.used ? 'used' : 'default',
  }))
);
```

**Two usage patterns:**

**Pattern 1: Select then place on grid (grid+hand combo)**
```typescript
// Store selection
onHandSelect(event: HandSelectEvent) {
  this.selectedHandItem.set(event.item);
}
// Use selection when clicking grid
onCellClick(event: CellClickEvent) {
  const item = this.selectedHandItem();
  if (!item) return;
  this.gameApi.processMove(gameId, alias, event.row, event.col, item.display).subscribe();
}
```

**Pattern 2: Select = submit (value-only, no grid)**
```typescript
onHandSelect(event: HandSelectEvent) {
  this.gameApi.processMove(gameId, alias, null, null, event.item.display).subscribe();
}
```

**Clearing selection programmatically:** Use `@ViewChild` to call `clearSelection()`:
```typescript
@ViewChild(PlayerHandComponent) handComp!: PlayerHandComponent;
// After move confirmed:
this.handComp.clearSelection();
```

---

### 4. `<app-round-tracker>` — Round Progress

**File:** `round-tracker/round-tracker.component.ts`

Shows round dots (completed/current/pending) + optional results history with points.

| Input | Type | Default | Description |
|-------|------|---------|-------------|
| `currentRound` | `number` | `1` | Current round number |
| `totalRounds` | `number` | `3` | Total number of rounds |
| `roundResults` | `RoundResult[]` | `[]` | Results for completed rounds |
| `showResults` | `boolean` | `true` | Whether to show the results history panel |

No outputs — display only.

**RoundResult interface:**
```typescript
interface RoundResult {
  round: number;        // round number
  description: string;  // e.g. "Guessed (2,3) — correct!"
  points: number;       // points earned (can be negative)
}
```

**Use cases:** Any multi-round game (TOM has 3 rounds, Cauta Obiecte has 3 rounds, etc.)

**Example — building results from move history:**
```typescript
readonly roundResults = signal<RoundResult[]>([]);

// In MOVE_MADE handler, when round advances:
this.roundResults.update(results => [
  ...results,
  {
    round: move.currentRound - 1,  // the round that just ended
    description: `${move.result}: ${move.message}`,
    points: move.points
  }
]);
```

**Auto-computed total:** The component computes `totalPoints` internally from `roundResults`.

---

### 5. `<app-leaderboard>` — Sortable Rankings

**File:** `leaderboard/leaderboard.component.ts`

Displays a sorted table of player scores. Configurable columns.

| Input | Type | Default | Description |
|-------|------|---------|-------------|
| `entries` | `LeaderboardEntry[]` | `[]` | Player data rows |
| `columns` | `string[]` | `['alias', 'score']` | Which fields to show as columns |
| `title` | `string` | `'Leaderboard'` | Table title |
| `sortBy` | `string` | `'score'` | Field to sort by |
| `sortDir` | `'asc' \| 'desc'` | `'desc'` | Sort direction |
| `highlightAlias` | `string` | `''` | Highlight this player's row |

No outputs — display only.

**LeaderboardEntry interface:**
```typescript
interface LeaderboardEntry {
  alias: string;
  score: number;
  duration?: number;   // seconds → auto-formatted as mm:ss
  attempts?: number;
  date?: string;
  [key: string]: any;  // extra fields show if listed in columns
}
```

**Use cases:**
- **Game over:** show final scores
- **REST 1 page:** all-time top players
- **Mid-game:** live score tracker

**Example:**
```html
<app-leaderboard
  [entries]="[
    { alias: 'player1', score: 42, duration: 125 },
    { alias: 'player2', score: 38, duration: 98 }
  ]"
  [columns]="['alias', 'score', 'duration']"
  [title]="'Final Scores'"
  [highlightAlias]="myAlias()">
</app-leaderboard>
```

---

### 6. `<app-participant-table>` — Jury/Scoring Interface

**File:** `participant-table/participant-table.component.ts`

Shows participants with status badges + inline score input form. For judge/jury game patterns.

| Input | Type | Default | Description |
|-------|------|---------|-------------|
| `participants` | `Participant[]` | `[]` | List of participants |
| `juryLabel` | `string` | `''` | Label above the table |
| `showTotalScore` | `boolean` | `true` | Show total score column |
| `allowDuplicateScore` | `boolean` | `false` | Allow scoring same participant twice |
| `minScore` | `number` | `0` | Minimum allowed score |
| `maxScore` | `number` | `10` | Maximum allowed score |
| `finishedStatuses` | `string[]` | `['FINISHED']` | Which statuses mean "done" |
| `scorableStatuses` | `string[]` | `['NO RESULTS', 'PENDING']` | Which statuses allow scoring |

| Output | Type | When |
|--------|------|------|
| `addScore` | `{ participantId: number, score: number }` | User submits a score |

**Participant interface:**
```typescript
interface Participant {
  id: number;
  name: string;
  status: string;           // 'NO RESULTS', 'PENDING', 'FINISHED', custom
  score: number | null;     // this jury member's score
  totalScore: number | null; // total across all jury members
}
```

**Built-in status badge colors:** NORESULTS (yellow), PENDING (blue), FINISHED (green), PRESENTING (purple), NOJUMPS, FIRSTJUMP, OK, RECORECTARE, GRADED

**Use cases:**
- **Talent show:** judges score participants
- **Ski jumping:** judges score jumps
- **Corector:** grade papers with OK/RECORECTARE status

**Wiring to game move:**
```typescript
onAddScore(event: ScoreEvent): void {
  // Send as a move: participantId as row, score as value
  this.gameApi.processMove(
    this.game()!.id,
    this.myAlias(),
    event.participantId,  // row = participant id
    null,                 // no column
    String(event.score)   // value = score
  ).subscribe();
}
```

---

## Pages — What to Modify

### game-page.ts (`pages/game-page/game-page.ts`)

This is the main file you adapt per subject. It integrates all reusable components.

**Step-by-step customization:**

1. **Remove unused component imports.** If your game has no grid, remove GameGridComponent. If no hand, remove PlayerHandComponent. Etc.

2. **Update the template.** Keep only the components you need. The template has comments marking each section.

3. **Build computed signals for component inputs.** Each component needs specific data. The file has `★ CUSTOMIZE` comments with examples.

4. **Wire event handlers.** The `handleGameEvent` switch handles all WS events. Add your game-specific logic in `MOVE_MADE` and `GAME_STARTED`.

5. **Wire user actions to `onMove()`.** Decide what `row`, `col`, `value` mean for your subject:

| Subject Type | row | col | value |
|-------------|-----|-----|-------|
| Grid game (Groapa) | grid row | grid col | null |
| Grid+hand (Barcute) | grid row | grid col | hand item |
| Value game (TOM) | null | null | answer text |
| Jury/scoring | participant ID | null | score string |

### rest1-page.ts (`pages/rest1-page/rest1-page.ts`)

Player game history viewer. Search by alias, show game list with expandable detail rows.

**Customize:**
- Table columns: add/remove based on what `GameSummary` contains
- Detail view: adapt the choices table to show your subject's data
- Add filters: date range, won/lost, score range

### rest2-page.ts (`pages/rest2-page/rest2-page.ts`)

Config CRUD form. Two forms: items and positions.

**Customize:**
- Change form fields to match your backend's expected request body
- Add client-side validation specific to your subject
- Add a third form if your subject has a different config type

---

## Quick Adaptation Recipes

### Recipe A: Sequential Grid Game (Groapa, Indiciu)

**Components:** game-state + game-grid + round-tracker (optional) + leaderboard

```typescript
// In game-page.ts:
readonly revealedCells = signal<{row: number, col: number, result: string, points: number}[]>([]);

readonly gridCells = computed<GridCell[][]>(() => {
  const size = this.boardSize();
  const cells = Array.from({length: size}, () =>
    Array.from({length: size}, () => ({display: '', style: 'default'} as GridCell))
  );
  for (const c of this.revealedCells()) {
    cells[c.row][c.col] = {
      display: c.result === 'PIT' ? '💀' : `${c.points}`,
      style: c.result === 'PIT' ? 'hit' : 'selected'
    };
  }
  return cells;
});

// In handleGameEvent, case 'MOVE_MADE':
const move = event.data as MoveResult;
this.revealedCells.update(cells => [...cells, {
  row: move.row!, col: move.col!, result: move.result, points: move.points
}]);
```

### Recipe B: Simultaneous + Hand (TOM, Razboi)

**Components:** game-state + player-hand + round-tracker + leaderboard

```typescript
// Template: remove game-grid, keep player-hand
// In handlePlayerEvent, case 'HAND_DEALT':
this.hand.set(event.data as ConfigItem[]);

// onHandSelect = submit immediately (no grid):
onHandSelect(event: HandSelectEvent) {
  this.gameApi.processMove(this.game()!.id, this.myAlias(), null, null, event.item.display).subscribe();
}

// In handleGameEvent, case 'ROUND_REVEAL':
// Show all players' choices for this round
this.roundReveals.set(event.data as ChoiceDto[]);
```

### Recipe C: Config-Before-Start (Barcute, Avioane)

**Components:** game-state + game-grid (x2: one for config, one for play) + leaderboard

```typescript
// During CONFIGURING phase: show a clickable grid for boat/plane placement
readonly configCells = signal<GridCell[][]>([]);
readonly configPositions = signal<number[][]>([]);

onConfigCellClick(event: CellClickEvent) {
  this.configPositions.update(pos => [...pos, [event.row, event.col]]);
  // Update configCells to show placed items
}

submitConfig() {
  this.gameApi.submitConfig(this.game()!.id, this.myAlias(), this.configPositions()).subscribe();
}
```

### Recipe D: Server Deals Hand (Cards, Letters)

**Components:** game-state + player-hand + game-grid (optional) + leaderboard

```typescript
// The server sends HAND_DEALT via private WS topic
// handlePlayerEvent already captures this into this.hand signal
// handItems computed converts ConfigItem[] → HandItem[]

// If combined with grid: select from hand, then click grid cell
// If standalone: selecting item = submitting move
```

### Recipe E: Jury/Scoring (Talent Show, Ski Jump, Corector)

**Components:** game-state + participant-table + leaderboard

```typescript
// Template: remove game-grid and player-hand, use participant-table
readonly participants = signal<Participant[]>([]);

// Build participants from game state or a custom event
// Wire addScore output to processMove:
onAddScore(event: ScoreEvent) {
  this.gameApi.processMove(
    this.game()!.id, this.myAlias(),
    event.participantId, null, String(event.score)
  ).subscribe();
}
```

---

## Models Reference (`models/models.ts`)

### Event Types
| Type | data | Source |
|------|------|--------|
| `PLAYER_JOINED` | `string` (alias) | Broadcast |
| `AWAITING_CONFIG` | `number` (gameId) | Broadcast |
| `CONFIG_SUBMITTED` | `string` (alias) | Broadcast |
| `GAME_STARTED` | `number` (gameId) | Broadcast |
| `MOVE_MADE` | `MoveResult` | Broadcast |
| `ROUND_REVEAL` | `ChoiceDto[]` | Broadcast |
| `GAME_OVER` | `GameOver` | Broadcast |
| `HAND_DEALT` | `ConfigItem[]` | Private (player-specific) |

### Key DTOs
| DTO | Fields | Used By |
|-----|--------|---------|
| `MoveResult` | gameId, alias, row, col, value, result, points, message, nextTurn, currentRound | MOVE_MADE event |
| `GameOver` | gameId, winner, totalPoints | GAME_OVER event |
| `Game` | id, status, boardSize, totalRounds, currentRound, currentTurn, maxAttempts, winner | createGame/joinGame response |
| `GameSummary` | gameId, winner, totalPoints, duration, won, choices[], config[] | REST 1 response |
| `ChoiceDto` | row, col, value, extraValue, result, points | Inside GameSummary + ROUND_REVEAL |
| `ConfigItem` | id, value, numericValue, owner, used, order | HAND_DEALT event |

---

## Exam Day Checklist

1. **Read the subject.** Identify which pattern (A-E) matches.
2. **Copy `game-page.ts`** → rename if needed.
3. **Remove unused components** from imports and template.
4. **Set up computed signals** for the components you're using (gridCells, handItems, etc.).
5. **Wire `MOVE_MADE` handler** to update your local state.
6. **Wire user actions** (cellClick/itemSelect/addScore) to `onMove()`.
7. **Adapt `rest1-page.ts`** columns to your subject's GameSummary shape.
8. **Adapt `rest2-page.ts`** form fields to your subject's config shape.
9. **Test:** Create game → Join → Make moves → Check WS events → Check REST pages.
