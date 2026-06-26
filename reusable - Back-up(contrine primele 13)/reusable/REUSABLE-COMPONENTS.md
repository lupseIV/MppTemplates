# Reusable Angular Game Components — Template Guide

Use these components to quickly scaffold any grid-based or multiplayer game frontend for MPP exam subjects.

## Architecture

```
components/reusable/
├── game-state/game-state.component.ts         — phase display (not-started → waiting → playing → finished)
├── game-grid/game-grid.component.ts           — NxN clickable grid with styled cells
├── participant-table/participant-table.component.ts — participant list with status & scoring (jury subjects)
├── leaderboard/leaderboard.component.ts       — ranked player list with configurable columns
├── player-hand/player-hand.component.ts       — selectable items: cards, letters, words
├── round-tracker/round-tracker.component.ts   — round progress bar with results history
└── index.ts                                   — barrel exports
```

Import everything from the barrel:
```typescript
import {
  GameStateComponent, GameGridComponent, GridCell, CellClickEvent, GamePhase,
  ParticipantTableComponent, Participant, ScoreEvent,
  LeaderboardComponent, LeaderboardEntry,
  PlayerHandComponent, HandItem, HandSelectEvent,
  RoundTrackerComponent, RoundResult
} from '../reusable';
```

---

## 1. GameStateComponent

Displays game lifecycle phases with `ng-content` slots for custom content per phase.

| Binding        | Type                  | Description                            |
|----------------|-----------------------|----------------------------------------|
| `[phase]`      | `'not-started' \| 'waiting' \| 'playing' \| 'finished'` | Current game phase |
| `[statusMsg]`  | `string`              | Status text shown in current phase     |
| `[players]`    | `string[]`            | Player names (shown in waiting phase)  |
| `[scores]`     | `Map<string, number>` | Final scores (shown in finished phase) |
| `[winner]`     | `string`              | Winner name (shown in finished phase)  |
| `(playAgain)`  | `EventEmitter<void>`  | Emitted when "Play Again" is clicked   |

Content slots: `[slot=setup]`, `[slot=playing]`, `[slot=finished]`

**Use for:** Every subject — wraps the entire game UI in phase-based display.

---

## 2. GameGridComponent

Renders a grid. Supports both square (size×size) and rectangular (rows×cols) layouts.

| Binding         | Type             | Default | Description                          |
|-----------------|------------------|---------|--------------------------------------|
| `[size]`        | `number`         | `3`     | Square shorthand (size × size)       |
| `[rows]`        | `number`         | `0`     | Explicit row count (overrides size)  |
| `[cols]`        | `number`         | `0`     | Explicit col count (overrides size)  |
| `[cellSize]`    | `number`         | `52`    | Cell width/height in px              |
| `[cells]`       | `GridCell[][]`   | `[]`    | 2D array of `{ display, style }`    |
| `[clickable]`   | `boolean`        | `false` | Enable click events                  |
| `[label]`       | `string`         | `''`    | Header text above the grid           |
| `(cellClick)`   | `CellClickEvent` | —       | Emits `{ row, col }` on cell click  |

Priority: if `[rows]`/`[cols]` are set (> 0) they win; otherwise `[size]` gives a square grid.

Built-in styles: `default`, `hit`, `miss`, `ship`, `selected`, `highlight`, `empty`

**Use for:**
- **Square grids:** Avioane, barcute, cauta obiecte, X-O, groapa, capcane, indiciu, memory.
- **Linear tracks:** `[rows]="1" [cols]="6"` — board games with a 1D path (joc mutari, etc.).
- **Custom rectangles:** Any non-square layout.

---

## 3. ParticipantTableComponent *(NEW)*

Table showing participants with name, status, score. Built-in score input form.

| Binding               | Type              | Default                      | Description                          |
|-----------------------|-------------------|------------------------------|--------------------------------------|
| `[participants]`      | `Participant[]`   | `[]`                         | List of participants                 |
| `[juryLabel]`         | `string`          | `''`                         | Header (e.g. "Technical Execution")  |
| `[showTotalScore]`    | `boolean`         | `true`                       | Show total score column              |
| `[allowDuplicateScore]`| `boolean`        | `false`                      | Prevent double-scoring               |
| `[minScore]`          | `number`          | `0`                          | Min allowed score                    |
| `[maxScore]`          | `number`          | `10`                         | Max allowed score                    |
| `[finishedStatuses]`  | `string[]`        | `['FINISHED']`               | Statuses meaning "fully scored"      |
| `[scorableStatuses]`  | `string[]`        | `['NO RESULTS', 'PENDING']`  | Statuses allowing scoring            |
| `(addScore)`          | `ScoreEvent`      | —                            | Emits `{ participantId, score }`     |

**Participant interface:**
```typescript
interface Participant {
  id: number;
  name: string;
  status: string;         // 'NO RESULTS', 'PENDING', 'FINISHED', etc.
  score: number | null;   // score from THIS jury member
  totalScore: number | null;  // total from all jury members
}
```

**Use for:** Talent show, ice-skating, exam correction — any subject with a jury of 3 members scoring participants.

**Example:**
```html
<app-participant-table
  [participants]="participants"
  [juryLabel]="'Artistic Impression'"
  [scorableStatuses]="['NO RESULTS', 'PENDING']"
  [maxScore]="10"
  (addScore)="onAddScore($event)">
</app-participant-table>
```

---

## 4. LeaderboardComponent *(NEW)*

Ranked list of players with configurable columns. Auto-sorts entries.

| Binding            | Type                | Default           | Description                     |
|--------------------|---------------------|-------------------|---------------------------------|
| `[entries]`        | `LeaderboardEntry[]`| `[]`              | Player data                     |
| `[columns]`        | `string[]`          | `['alias','score']`| Which fields to show           |
| `[title]`          | `string`            | `'Leaderboard'`   | Header text                     |
| `[sortBy]`         | `string`            | `'score'`          | Field to sort by               |
| `[sortDir]`        | `'asc' \| 'desc'`  | `'desc'`           | Sort direction                 |
| `[highlightAlias]` | `string`            | `''`               | Highlight current player's row |

**LeaderboardEntry interface:**
```typescript
interface LeaderboardEntry {
  alias: string;
  score: number;
  duration?: number;    // seconds → displayed as mm:ss
  attempts?: number;
  date?: string;
  [key: string]: any;   // extra fields per subject
}
```

**Use for:** All game subjects with a clasament. Adapt `columns` per subject.

**Example:**
```html
<app-leaderboard
  [entries]="rankings"
  [columns]="['alias', 'score', 'duration']"
  [highlightAlias]="currentPlayer"
  [sortBy]="'score'"
  [sortDir]="'desc'">
</app-leaderboard>
```

---

## 5. PlayerHandComponent *(NEW)*

Displays selectable items (cards, letters, words) as clickable chips.

| Binding          | Type               | Default  | Description                     |
|------------------|--------------------|----------|---------------------------------|
| `[items]`        | `HandItem[]`       | `[]`     | Items to display                |
| `[label]`        | `string`           | `''`     | Header text                     |
| `[selectable]`   | `boolean`          | `true`   | Enable selection                |
| `[multiSelect]`  | `boolean`          | `false`  | Allow multiple selections       |
| `[emptyMsg]`     | `string`           | `'No items.'` | Text when no items         |
| `(itemSelect)`   | `HandSelectEvent`  | —        | Emits `{ item, index }`        |

**HandItem interface:**
```typescript
interface HandItem {
  id: string | number;
  display: string;      // 'A', '7', 'car', 'CVC'
  disabled?: boolean;   // grayed out
  style?: string;       // 'default', 'selected', 'used', 'correct', 'wrong', 'hidden'
  tooltip?: string;
}
```

**Use for:** Razboi (cards), ghiceste cuvantul (letters), anagrame (words), TOM (answers), memory (positions).

**Example — card game:**
```html
<app-player-hand
  [items]="myCards"
  [label]="'Your Cards'"
  [selectable]="true"
  (itemSelect)="onCardPick($event)">
</app-player-hand>
```

**Example — letter guessing:**
```html
<app-player-hand
  [items]="availableLetters"
  [label]="'Pick a letter'"
  (itemSelect)="onLetterGuess($event)">
</app-player-hand>
```

---

## 6. RoundTrackerComponent *(NEW)*

Shows current round with a dot progress bar and optional round results history.

| Binding           | Type              | Default | Description                     |
|-------------------|-------------------|---------|---------------------------------|
| `[currentRound]`  | `number`          | `1`     | Current round number            |
| `[totalRounds]`   | `number`          | `3`     | Total number of rounds          |
| `[roundResults]`  | `RoundResult[]`   | `[]`    | Results per round               |
| `[showResults]`   | `boolean`         | `true`  | Show results history            |

**RoundResult interface:**
```typescript
interface RoundResult {
  round: number;
  description: string;   // "Guessed position (2,3) — correct!"
  points: number;
}
```

**Use for:** Cauta obiecte (3 rounds), TOM (3 rounds), ghiceste cuvantul (repeats), any subject with rounds.

**Example:**
```html
<app-round-tracker
  [currentRound]="currentRound"
  [totalRounds]="3"
  [roundResults]="roundHistory"
  [showResults]="true">
</app-round-tracker>
```

---

## Subject → Component Mapping

| Subject Type                          | Components to use                                          |
|---------------------------------------|------------------------------------------------------------|
| **Jury scoring** (talent show, ice-skating) | `GameState` + `ParticipantTable`                    |
| **2-player grid** (avioane, barcute)  | `GameState` + `GameGrid` × 2                               |
| **Single-player grid** (groapa, capcane, X-O, indiciu) | `GameState` + `GameGrid` + `Leaderboard` |
| **Card/letter game** (razboi, ghiceste cuvantul) | `GameState` + `PlayerHand` + `RoundTracker` + `Leaderboard` |
| **Word game** (anagrame, TOM)         | `GameState` + `PlayerHand` + `RoundTracker` + `Leaderboard` |
| **Grid + rounds** (cauta obiecte)     | `GameState` + `GameGrid` + `RoundTracker` + `Leaderboard`  |
| **Memory game**                       | `GameState` + `GameGrid` + `Leaderboard`                   |
| **Exam correction** (corector)        | `GameState` + `ParticipantTable`                            |
| **Checkpoint race** (cercetasi)       | `GameState` + `ParticipantTable`                            |

---

## Quick Start — Full Game Skeleton

```typescript
import { Component, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import {
  GameStateComponent, GameGridComponent, GridCell, CellClickEvent, GamePhase,
  ParticipantTableComponent, Participant, ScoreEvent,
  LeaderboardComponent, LeaderboardEntry,
  PlayerHandComponent, HandItem, HandSelectEvent,
  RoundTrackerComponent, RoundResult
} from '../reusable';

@Component({
  selector: 'app-game',
  standalone: true,
  imports: [
    FormsModule, GameStateComponent, GameGridComponent,
    LeaderboardComponent, PlayerHandComponent, RoundTrackerComponent
    // Add ParticipantTableComponent for jury subjects
  ],
  template: `
    <app-game-state [phase]="phase()" [statusMsg]="statusMsg()"
                    [players]="players()" [scores]="scores()"
                    [winner]="winner()" (playAgain)="reset()">

      <div slot="setup">
        <!-- IMPLEMENT: setup form per subject -->
        <button (click)="joinGame()">Join Game</button>
      </div>

      <div slot="playing">
        <!-- IMPLEMENT: pick components per subject type -->

        <!-- For grid games: -->
        <app-game-grid [size]="gridSize" [cells]="board"
                       [clickable]="true" (cellClick)="onGuess($event)">
        </app-game-grid>

        <!-- For card/letter games: -->
        <app-player-hand [items]="hand" [label]="'Your Hand'"
                         (itemSelect)="onPick($event)">
        </app-player-hand>

        <!-- For round-based games: -->
        <app-round-tracker [currentRound]="round" [totalRounds]="3"
                           [roundResults]="results">
        </app-round-tracker>
      </div>

      <div slot="finished">
        <app-leaderboard [entries]="leaderboard"
                         [columns]="['alias', 'score']"
                         [highlightAlias]="myAlias">
        </app-leaderboard>
      </div>

    </app-game-state>
  `
})
export class GameComponent {
  // IMPLEMENT: adapt these per subject
  gridSize = 3;
  phase = signal<GamePhase>('not-started');
  statusMsg = signal('');
  players = signal<string[]>([]);
  scores = signal<Map<string, number>>(new Map());
  winner = signal('');
  myAlias = '';

  board: GridCell[][] = [];
  hand: HandItem[] = [];
  round = 1;
  results: RoundResult[] = [];
  leaderboard: LeaderboardEntry[] = [];

  joinGame() { /* IMPLEMENT: WS/REST call → phase.set('waiting') */ }
  onGuess(e: CellClickEvent) { /* IMPLEMENT: send guess */ }
  onPick(e: HandSelectEvent) { /* IMPLEMENT: send selection */ }
  reset() { this.phase.set('not-started'); }
}
```

---

## Dependencies

All components use only `@angular/core` and `@angular/common`. 
Import `FormsModule` in host if using `[(ngModel)]` (only `ParticipantTableComponent` needs it internally).

---

# Server Templates

Reusable server-side templates in `server/`. Composable — pick what you need.

## Composable Services (game subjects)

Small, focused services you compose together. Each handles one concern.

| Service               | Concern                | What it does                                          |
|-----------------------|------------------------|-------------------------------------------------------|
| `LobbyService`        | Player join            | Create lobby, join, ready detection. Identical for all multiplayer subjects. |
| `TurnService`         | Turn order             | Whose turn, advance, "has everyone moved". Skip for jury subjects. |
| `RoundService`        | Round progression      | Round tracking, per-round scores, round-end. Skip for single-round games. |
| `GameSessionService`  | Game lifecycle & state | Create/start/end game, in-memory data store, status transitions. |
| `TurnBasedGameService`| **Composition example**| Shows how to wire Lobby + Turn + Round + Session together. Copy & adapt `processMove()`. |

**How to compose per subject type:**

```
Board game (joc mutari):     Lobby + Turn + Round + Session
Grid 2-player (avioane):     Lobby + Turn + Session           (no rounds)
Word game (anagrame):        Lobby + Turn + Round + Session
Letter guessing (ghiceste):  Lobby + Turn + Session           (or + Round)
```

## Jury/Scoring Service

| Service               | Concern                | What it does                                          |
|-----------------------|------------------------|-------------------------------------------------------|
| `JuryScoringService`  | Multi-jury scoring     | Participant status lifecycle, independent scoring, auto-update, aggregation, difference check. |

Configurable per subject:
- **Ice-skating**: statusFlow=`[NO_PRESENTATION, PRESENTING, FINISHED]`, juryCount=3, aggregation=SUM, maxRounds=1
- **Ski-jumping**: statusFlow=`[NO_JUMPS, FIRST_JUMP, FINISHED]`, juryCount=3, aggregation=SUM, maxRounds=2
- **Corector**: statusFlow=`[PENDING, GRADED]`, juryCount=2, aggregation=AVERAGE, maxRounds=1, differenceCheck=true

## Standalone Services

| Service                | Pattern                  | Use for                                              |
|------------------------|--------------------------|------------------------------------------------------|
| `ConfigurationService` | Config CRUD + validation | Any subject with "add new configuration" (REST 2)     |
| `PlayerStatsService`   | Filtered game history    | Any subject with "show player's games where X" (REST 1)|
| `MainService`          | Generic skeleton         | Simple CRUD, or as base for custom logic              |

## Controllers

| Controller                  | Endpoints                                     | Pairs with                |
|-----------------------------|-----------------------------------------------|---------------------------|
| `TurnBasedGameController`   | join, select-config, move, state              | Lobby + Turn + Round + Session |
| `JuryScoringController`     | participants (by status), score, change-status, review | JuryScoringService    |
| `ConfigurationController`   | POST with validation, GET, GET /random        | ConfigurationService       |
| `PlayerStatsController`     | GET /{alias}/games, GET /{alias}/stats        | PlayerStatsService         |
| `ExampleController`         | Generic CRUD + broadcast                      | MainService                |

## Event DTOs

| DTO                     | EventType                    | Payload                                    |
|-------------------------|------------------------------|--------------------------------------------|
| `PlayerJoinedEvent`     | `PLAYER_JOINED`              | alias, counts, player list, gameReady flag |
| `ConfigSelectedEvent`   | `CONFIG_SELECTED`            | gameId, selectedBy, config values          |
| `MoveEvent`             | `MOVE_MADE`                  | player, value, position, result, points    |
| `RoundEndEvent`         | `ROUND_ENDED`                | round/total scores, round winner, gameOver |
| `GameOverEvent`         | `GAME_OVER`                  | winner, final scores, career totals        |
| `ScoreSubmittedEvent`   | `SCORE_SUBMITTED`            | participant, jury, score, status           |

## Subject → Full Stack Mapping

| Subject                | Frontend Components                     | Server Services                          | Controller              |
|------------------------|-----------------------------------------|------------------------------------------|-------------------------|
| **Joc mutari** (board) | GameState + GameGrid(1×N) + RoundTracker + Leaderboard | Lobby + Turn + Round + Session + Config | TurnBased + Config + PlayerStats |
| **Avioane** (2p grid)  | GameState + GameGrid(3×3) + Leaderboard | Lobby + Turn + Session                  | TurnBased + PlayerStats |
| **Anagrame** (words)   | GameState + PlayerHand + Leaderboard    | Lobby + Turn + Round + Session          | TurnBased + PlayerStats |
| **Ghiceste cuvantul**  | GameState + PlayerHand + Leaderboard    | Lobby + Turn + Session                  | TurnBased + PlayerStats |
| **Ice-skating** (jury) | GameState + ParticipantTable            | JuryScoring                              | JuryScoring             |
| **Ski-jumping** (jury) | GameState + ParticipantTable            | JuryScoring (maxRounds=2)                | JuryScoring             |
| **Corector** (grading) | GameState + ParticipantTable            | JuryScoring (diffCheck=true)             | JuryScoring             |
