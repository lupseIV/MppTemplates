# Angular + TypeScript Quick Reference

## Signals

### Creating signals

```typescript
import { signal, computed, effect } from '@angular/core';

// Primitive
readonly count = signal(0);
readonly name = signal<string | null>(null);
readonly loading = signal(false);

// Object
readonly game = signal<Game | null>(null);

// Array
readonly items = signal<string[]>([]);
readonly players = signal<Player[]>([]);

// Map
readonly scores = signal<Map<string, number>>(new Map());

// Set
readonly selectedIds = signal<Set<number>>(new Set());
```

### Reading signals

```typescript
// In TypeScript — call it like a function
const val = this.count();           // number
const g = this.game();              // Game | null
const list = this.items();          // string[]

// In template — same syntax, no `this`
// {{ count() }}
// @if (game()) { ... }
// @for (item of items(); track item) { ... }
```

### Setting signals

```typescript
// Replace entire value
this.count.set(5);
this.name.set('player1');
this.game.set(null);
this.items.set(['a', 'b', 'c']);

// Update based on previous value
this.count.update(n => n + 1);
this.name.update(n => n?.toUpperCase() ?? 'DEFAULT');
```

### Updating objects in signals

```typescript
// Replace the whole object (signals are immutable — you must create a new reference)
this.game.set({ ...this.game()!, status: 'FINISHED' });

// Using update (safer — no need to null-check separately)
this.game.update(g => g ? { ...g, status: 'FINISHED', winner: 'player1' } : g);

// Update a nested field
this.game.update(g => g ? { ...g, currentRound: g.currentRound + 1 } : g);
```

### Updating arrays in signals

```typescript
// Add to end
this.items.update(arr => [...arr, 'new item']);

// Add to beginning
this.items.update(arr => ['new item', ...arr]);

// Remove by index
this.items.update(arr => arr.filter((_, i) => i !== indexToRemove));

// Remove by value
this.items.update(arr => arr.filter(x => x !== 'remove me'));

// Remove by condition
this.players.update(arr => arr.filter(p => p.id !== targetId));

// Replace one item
this.players.update(arr => arr.map(p => p.id === targetId ? { ...p, score: 10 } : p));

// Sort (must create new array — sort() mutates in place)
this.players.update(arr => [...arr].sort((a, b) => b.score - a.score));

// Clear
this.items.set([]);
```

### Updating Maps in signals

```typescript
// Add/update entry
this.scores.update(m => {
  const next = new Map(m);
  next.set('player1', 42);
  return next;
});

// Delete entry
this.scores.update(m => {
  const next = new Map(m);
  next.delete('player1');
  return next;
});

// Build from array
const entries: [string, number][] = players.map(p => [p.alias, p.score]);
this.scores.set(new Map(entries));
```

### Updating Sets in signals

```typescript
// Add
this.selectedIds.update(s => {
  const next = new Set(s);
  next.add(5);
  return next;
});

// Remove
this.selectedIds.update(s => {
  const next = new Set(s);
  next.delete(5);
  return next;
});

// Toggle
this.selectedIds.update(s => {
  const next = new Set(s);
  next.has(5) ? next.delete(5) : next.add(5);
  return next;
});

// Clear
this.selectedIds.set(new Set());

// Check membership
const isSelected = this.selectedIds().has(5);  // boolean
```

---

## Computed Signals

Derived values that auto-update when dependencies change. Read-only — you cannot `.set()` them.

```typescript
// Simple derived value
readonly doubleCount = computed(() => this.count() * 2);

// Derived from multiple signals
readonly isMyTurn = computed(() => {
  const g = this.game();
  return g?.status === 'IN_PROGRESS' && g.currentTurn === this.myAlias();
});

// String building
readonly statusMsg = computed(() => {
  const g = this.game();
  if (!g) return '';
  return `Round ${g.currentRound} / ${g.totalRounds}`;
});

// Array transformation
readonly playerNames = computed(() =>
  this.players().map(p => p.alias)
);

// Filtering
readonly activePlayers = computed(() =>
  this.players().filter(p => p.status === 'ACTIVE')
);

// Converting array to Map
readonly scoreMap = computed(() =>
  new Map(this.players().map(p => [p.alias, p.score]))
);

// Conditional type
readonly phase = computed<GamePhase>(() => {
  const g = this.game();
  if (!g) return 'not-started';
  if (g.status === 'WAITING') return 'waiting';
  if (g.status === 'IN_PROGRESS') return 'playing';
  return 'finished';
});
```

---

## Effects

Run side effects when signals change. Used in constructor only.

```typescript
constructor() {
  // React to WS events
  effect(() => {
    const event = this.ws.incomingEvent();
    if (!event) return;
    this.handleEvent(event);
  });

  // Log changes (debugging)
  effect(() => {
    console.log('Game changed:', this.game());
  });
}
```

**Important:** effects track which signals you read inside them. If you read `this.ws.incomingEvent()`, the effect re-runs every time that signal changes.

---

## Template Syntax

### @if / @else

```html
<!-- Simple condition -->
@if (loading()) {
  <p>Loading...</p>
}

<!-- If/else -->
@if (game()) {
  <p>Game in progress</p>
} @else {
  <p>No game</p>
}

<!-- If/else-if/else -->
@if (phase() === 'waiting') {
  <p>Waiting...</p>
} @else if (phase() === 'playing') {
  <p>Playing!</p>
} @else {
  <p>Game over</p>
}

<!-- Null checking — access safely after @if -->
@if (game(); as g) {
  <p>{{ g.currentRound }} / {{ g.totalRounds }}</p>
}
```

### @for (iterating arrays)

```html
<!-- Basic loop — track is REQUIRED -->
@for (item of items(); track item) {
  <p>{{ item }}</p>
}

<!-- Track by index (when items aren't unique) -->
@for (item of items(); track $index) {
  <p>{{ $index + 1 }}. {{ item }}</p>
}

<!-- Track by object field -->
@for (player of players(); track player.id) {
  <p>{{ player.alias }}: {{ player.score }}</p>
}

<!-- With index variable -->
@for (item of items(); track item; let i = $index) {
  <p>{{ i + 1 }}. {{ item }}</p>
}

<!-- Other implicit variables -->
@for (item of items(); track item; let i = $index; let first = $first; let last = $last; let even = $even; let odd = $odd; let count = $count) {
  <p [class.first]="first" [class.last]="last" [class.even]="even">
    {{ item }}
  </p>
}

<!-- Empty fallback -->
@for (item of items(); track item) {
  <p>{{ item }}</p>
} @empty {
  <p>No items found.</p>
}

<!-- Nested loops -->
@for (row of gridRows(); track $index; let r = $index) {
  @for (col of gridCols(); track $index; let c = $index) {
    <div (click)="onCellClick(r, c)">{{ getCellValue(r, c) }}</div>
  }
}

<!-- Iterating a Map -->
@for (entry of scoresArray(); track entry[0]) {
  <p>{{ entry[0] }}: {{ entry[1] }} pts</p>
}
<!-- Where: scoresArray = computed(() => [...this.scores().entries()]); -->
```

### Property binding

```html
<!-- One-way binding -->
<input [value]="name()" />
<div [class.active]="isActive()">...</div>
<div [style.width.px]="width()">...</div>
<button [disabled]="loading()">Submit</button>

<!-- Multiple classes -->
<div [class]="'cell cell-' + cellStyle()">...</div>

<!-- Conditional class -->
<div [class.selected]="isSelected()" [class.disabled]="isDisabled()">...</div>
```

### Event binding

```html
<button (click)="onClick()">Click</button>
<input (input)="onInput($event)" />
<input (keyup.enter)="onSubmit()" />
<form (ngSubmit)="onSubmit()">...</form>

<!-- Pass event target value -->
<input (input)="onInput($any($event.target).value)" />
<input type="number" (input)="onNumber($any($event.target).valueAsNumber)" />

<!-- Pass data to handler -->
<button (click)="onSelect(item)">Select {{ item.name }}</button>
```

### Two-way binding (FormsModule)

```html
<!-- Requires: imports: [FormsModule] in component -->
<input [(ngModel)]="username" name="u" />
<input [(ngModel)]="password" name="p" type="password" />
<select [(ngModel)]="selectedOption" name="opt">
  @for (opt of options; track opt) {
    <option [value]="opt">{{ opt }}</option>
  }
</select>
```

---

## TypeScript Type Conversions

### Primitives

```typescript
// String → Number
const n = Number('42');           // 42
const n2 = parseInt('42', 10);    // 42 (integer)
const n3 = parseFloat('3.14');    // 3.14
const n4 = +'42';                 // 42 (unary plus shorthand)

// Number → String
const s = String(42);             // '42'
const s2 = (42).toString();       // '42'
const s3 = `${42}`;               // '42' (template literal)

// To Boolean
const b = Boolean(value);         // falsy → false, truthy → true
const b2 = !!value;               // same thing, shorthand

// Falsy values: false, 0, '', null, undefined, NaN
```

### Null/Undefined handling

```typescript
// Nullish coalescing (??) — use default when null or undefined
const name = player?.alias ?? 'Unknown';
const score = data.points ?? 0;

// Optional chaining (?.) — safe property access
const turn = game?.currentTurn;           // string | undefined
const len = game?.players?.length;        // number | undefined
const first = game?.players?.[0]?.alias;  // string | undefined

// Non-null assertion (!) — tell TS "I know this isn't null"
const id = this.game()!.id;              // dangerous if actually null

// Type narrowing with if
const g = this.game();
if (!g) return;
// g is now Game (not null) below this line
console.log(g.id, g.status);
```

### Type assertions

```typescript
// "as" cast
const move = event.data as MoveResult;
const items = event.data as ConfigItem[];
const status = g.status as GameStatus;

// In template (use $any to bypass type checking)
<input (input)="onInput($any($event.target).value)" />
```

### Working with `unknown` / `any`

```typescript
// From API response
const body = response as { gameId: number; status: string };
const gameId = (body as any).gameId;

// Type guard function
function isMoveResult(data: unknown): data is MoveResult {
  return typeof data === 'object' && data !== null && 'gameId' in data && 'result' in data;
}

// Usage
if (isMoveResult(event.data)) {
  console.log(event.data.result);  // TypeScript knows it's MoveResult
}
```

---

## Array Operations

### map — transform each element

```typescript
// Extract field
const names = players.map(p => p.alias);                    // string[]

// Transform objects
const items: HandItem[] = configs.map(c => ({
  id: c.id,
  display: c.value,
  disabled: c.used,
  style: c.used ? 'used' : 'default',
}));

// With index
const numbered = items.map((item, i) => `${i + 1}. ${item}`);
```

### filter — keep matching elements

```typescript
const active = players.filter(p => p.status === 'ACTIVE');
const nonNull = items.filter(x => x !== null);              // still (T | null)[]
const nonNull2 = items.filter((x): x is string => x !== null);  // string[] (type-safe)
const unique = items.filter((v, i, arr) => arr.indexOf(v) === i);
```

### find — first matching element

```typescript
const player = players.find(p => p.id === targetId);        // Player | undefined
const winner = players.find(p => p.alias === winnerName);

// With nullish coalescing
const score = players.find(p => p.alias === name)?.score ?? 0;
```

### findIndex — index of first match

```typescript
const idx = players.findIndex(p => p.id === targetId);      // number (-1 if not found)
```

### some / every — boolean checks

```typescript
const hasWinner = players.some(p => p.score >= 100);        // true if any match
const allReady = players.every(p => p.status === 'READY');  // true if all match
```

### reduce — accumulate to single value

```typescript
// Sum
const total = scores.reduce((sum, s) => sum + s, 0);

// Sum of field
const totalPoints = players.reduce((sum, p) => sum + p.score, 0);

// Group by
const byStatus = players.reduce((groups, p) => {
  const key = p.status;
  groups[key] = groups[key] || [];
  groups[key].push(p);
  return groups;
}, {} as Record<string, Player[]>);

// Build Map from array
const scoreMap = players.reduce(
  (m, p) => m.set(p.alias, p.score),
  new Map<string, number>()
);
```

### flat / flatMap

```typescript
// Flatten nested arrays
const all = [[1,2], [3,4], [5]].flat();        // [1,2,3,4,5]

// Map + flatten in one step
const allChoices = games.flatMap(g => g.choices);  // ChoiceDto[]
```

### sort — order elements (MUTATES — spread first)

```typescript
// Sort numbers ascending
const sorted = [...scores].sort((a, b) => a - b);

// Sort numbers descending
const sorted2 = [...scores].sort((a, b) => b - a);

// Sort objects by field
const ranked = [...players].sort((a, b) => b.score - a.score);

// Sort strings
const alpha = [...names].sort((a, b) => a.localeCompare(b));
```

### includes / indexOf

```typescript
const has = items.includes('target');          // boolean
const idx = items.indexOf('target');           // number (-1 if not found)
```

### slice — sub-array (does NOT mutate)

```typescript
const first3 = items.slice(0, 3);             // first 3 elements
const last2 = items.slice(-2);                // last 2 elements
const copy = items.slice();                   // shallow copy
```

### splice — add/remove at index (MUTATES)

```typescript
// Don't use on signal arrays directly — use update with filter/spread instead
// But useful in local variables:
const arr = [1, 2, 3, 4, 5];
arr.splice(2, 1);            // remove 1 at index 2 → [1, 2, 4, 5]
arr.splice(1, 0, 99);        // insert 99 at index 1 → [1, 99, 2, 4, 5]
```

### Chaining

```typescript
// Filter + map + sort
const topScorers = players
  .filter(p => p.score > 0)
  .map(p => ({ alias: p.alias, score: p.score }))
  .sort((a, b) => b.score - a.score)
  .slice(0, 5);

// In a computed signal
readonly leaderboard = computed(() =>
  this.players()
    .filter(p => p.score > 0)
    .sort((a, b) => b.score - a.score)
    .map(p => ({ alias: p.alias, score: p.score }))
);
```

---

## Building 2D Arrays (Grids)

```typescript
// Create empty NxN grid
const size = 4;
const grid: string[][] = Array.from({ length: size }, () =>
  Array.from({ length: size }, () => '')
);

// Create grid with default GridCell
const cells: GridCell[][] = Array.from({ length: size }, () =>
  Array.from({ length: size }, () => ({ display: '', style: 'default' }))
);

// Create NxM grid
const rows = 3, cols = 5;
const grid2 = Array.from({ length: rows }, () =>
  Array.from({ length: cols }, () => 0)
);

// Access cell
const val = grid[row][col];

// Update one cell (immutable for signals)
readonly gridCells = computed<GridCell[][]>(() => {
  const size = this.boardSize();
  const cells = Array.from({ length: size }, () =>
    Array.from({ length: size }, () => ({ display: '', style: 'default' } as GridCell))
  );
  // Overlay revealed moves
  for (const m of this.moves()) {
    cells[m.row][m.col] = { display: m.result, style: 'hit' };
  }
  return cells;
});

// Iterate 2D grid
for (let r = 0; r < rows; r++) {
  for (let c = 0; c < cols; c++) {
    console.log(`[${r}][${c}] = ${grid[r][c]}`);
  }
}
```

---

## Object Spread Patterns

```typescript
// Copy + override fields
const updated = { ...original, status: 'FINISHED' };

// Merge two objects
const merged = { ...defaults, ...userInput };

// Conditional field
const obj = {
  alias: 'player1',
  score: 42,
  ...(includeDetails ? { duration: 120, attempts: 5 } : {}),
};

// Remove a field (destructure + rest)
const { password, ...safeUser } = user;  // safeUser has everything except password
```

---

## Common Patterns in Components

### @Input with signal (new style)

```typescript
import { input, output } from '@angular/core';

// Required input
readonly name = input.required<string>();

// Optional with default
readonly size = input(3);
readonly label = input('');
readonly items = input<Item[]>([]);

// Output
readonly cellClick = output<CellClickEvent>();
readonly submit = output<void>();

// Emit
this.cellClick.emit({ row: 0, col: 1 });
this.submit.emit();
```

### @ViewChild to call child methods

```typescript
import { ViewChild } from '@angular/core';
import { PlayerHandComponent } from './player-hand.component';

@ViewChild(PlayerHandComponent) handComp!: PlayerHandComponent;

// Call child method
this.handComp.clearSelection();
```

### Subscribing to Observables

```typescript
// Simple subscribe
this.gameApi.createGame().subscribe(game => {
  this.game.set(game);
});

// With error handling
this.gameApi.processMove(id, alias, row, col, val).subscribe({
  next: result => console.log('Move result:', result),
  error: err => console.error('Move failed:', err.message),
});

// Assign to signal directly
this.gameApi.getWaitingGames().subscribe(games => {
  this.waitingGames.set(games);
});
```

### JSON parse/stringify

```typescript
// Object → JSON string
const json = JSON.stringify(obj);
const pretty = JSON.stringify(obj, null, 2);   // indented

// JSON string → Object
const parsed = JSON.parse(jsonString) as MyType;
```

### Template reference variables

```html
<!-- Reference an element -->
<input #nameInput />
<button (click)="greet(nameInput.value)">Greet</button>

<!-- Reference a component -->
<app-player-hand #hand [items]="items()"></app-player-hand>
<button (click)="hand.clearSelection()">Clear</button>
```

---

## Useful TypeScript Shortcuts

```typescript
// Ternary (inline if/else)
const label = isMyTurn ? 'Your turn' : 'Waiting...';

// Destructuring
const { row, col, result, points } = moveResult;
const [first, second, ...rest] = items;

// Template literals
const msg = `Player ${alias} scored ${points} pts at (${row}, ${col})`;

// Record type (string-keyed object)
const config: Record<string, number> = { width: 4, height: 4, rounds: 3 };

// Partial (all fields optional)
function updateGame(patch: Partial<Game>) { ... }

// Pick / Omit
type Summary = Pick<Game, 'id' | 'status' | 'winner'>;
type NoId = Omit<Game, 'id'>;

// keyof
type GameKey = keyof Game;  // 'id' | 'status' | 'boardSize' | ...

// Enum-like from union
type Status = Game['status'];  // GameStatus

// Type narrowing with switch
switch (event.type) {
  case 'MOVE_MADE':
    const move = event.data as MoveResult;
    break;
  case 'GAME_OVER':
    const over = event.data as GameOver;
    break;
}
```
