# Agent Adaptation Guide — What to Modify Per Exam Subject

This guide tells you exactly which files to change and what to do in each, depending on the exam task. Files not listed here are **DO NOT TOUCH** — they work as-is for every subject.

---

## Files That Change Per Subject

| File | What Changes | Always? |
|------|-------------|---------|
| `Server/.../DataInitializer.java` | Seed data: uncomment the right seed variant, add subject-specific data | Yes |
| `Server/.../service/MainService.java` | Constants, `setupGame()`, `processMove()`, REST delegation | Yes |
| `Server/.../rest/GameRestController.java` | REST 1 query params/filtering, REST 2 body fields/validation | Yes |
| `Server/.../rest/GameController.java` | Move body fields (row/col/value), config submission body | Sometimes |
| `NgClient/.../pages/game-page/game-page.ts` | Components used, computed signals, event handlers | Yes |
| `NgClient/.../pages/rest1-page/rest1-page.ts` | Search fields, displayed columns, detail row layout | Yes |
| `NgClient/.../pages/rest2-page/rest2-page.ts` | Form fields, validation display | Yes |
| `NgClient/.../services/game.service.ts` | REST endpoint paths and method signatures (if controller paths change) | Sometimes |
| `NgClient/.../models/*.ts` | Add/remove fields on interfaces if DTOs change | Sometimes |

---

## 1. DataInitializer.java

**Location:** `Server/src/main/java/mpp/server/DataInitializer.java`

**What to do:**

In `run()`, uncomment ONE seed method matching your subject type:

```java
seedForCategories();  // TOM, quiz, trivia — category names + valid answers per category
// seedForValues();   // Mutări, cards — numbered configurations (2*N values per config)
// seedForGrid();     // Bătălii navale, Groapa — grid position layouts
// seedForLetters();  // Anagrams, word games — letter pool + valid words
```

Adapt the seed data to your subject. For example if your subject uses animals instead of countries, replace the `seedAnswers("Tari", ...)` calls.

If your subject needs a data shape not covered by any variant, combine helpers:
```java
seedCategories(List.of("Cat1", "Cat2"));
seedConfigValues("config_0", List.of(10, 20, 30));
seedPositions("layout_0", List.of(new int[]{0,0}, new int[]{1,2}));
```

---

## 2. MainService.java

**Location:** `Server/src/main/java/mpp/server/service/MainService.java`

This is the **main file you rewrite**. Four sections:

### 2a. Constants (top of file)

```java
private static final int REQUIRED_PLAYERS = 2;        // how many players to start
private static final int BOARD_SIZE = 0;               // 0 = no grid, N = NxN grid
private static final int TOTAL_ROUNDS = 1;             // 1 = no rounds, M = M rounds
private static final Integer MAX_ATTEMPTS = null;      // null = unlimited
private static final boolean SIMULTANEOUS_MODE = false; // true = all play at once per round
private static final boolean NEEDS_CONFIG = false;      // true = config phase before play
```

Set these based on the subject description. Examples:

| Subject Type | PLAYERS | BOARD | ROUNDS | SIMULTANEOUS | CONFIG |
|-------------|---------|-------|--------|-------------|--------|
| TOM (quiz) | 2+ | 0 | M+1 | true | false |
| Mutări (track) | 2+ | 2*N | many | false | false |
| Bătălii navale | 2 | 10 | many | false | true |
| Groapa (pit) | 1 | 5 | 1 | false | false |
| Indiciu (clue) | 1 | 5 | 1 | false | false |

### 2b. setupGame()

Called once when the game transitions to IN_PROGRESS. Load seed data and configure the game.

**What goes here:**
- Load seed config: `configService.getItems(seedId, "categories")`
- Pick random subset: `DataInitializer.randomSubset(list, count)`
- Generate random values: `DataInitializer.randomValues(count, min, max)`
- Deal cards to players: `configService.dealToPlayerWithValues(game, values, points, alias)`
- Init round data: `roundService.initFirstRound(game)`
- Broadcast setup info: `broadcast("GAME_SETUP", Map.of("categories", names, "letter", letter))`

### 2c. processMove()

**This is your game logic.** The method receives `(gameId, alias, row, col, value)` — use whichever params your subject needs.

**Pattern to follow:**
1. Get game + player + round from DB
2. Validate turn
3. **YOUR LOGIC** — compute result, points, whether game is over
4. Record the move: `moveService.recordGridMove(...)` or `moveService.recordValueMove(...)`
5. Advance turn (sequential) or check all-moved (simultaneous)
6. Handle round end / game over
7. Broadcast result

### 2d. REST methods

For REST 1: the default `getPlayerGames(alias)` and `getWonGames(alias)` delegate to StatsService. Add custom filtering logic here if the subject requires it (e.g. "games where player scored ≥ 5 points").

For REST 2: `addItemConfig()` and `addPositionConfig()` delegate to ConfigService. Add validation before the call (e.g. "values.size() must equal 2*N").

---

## 3. GameRestController.java

**Location:** `Server/src/main/java/mpp/server/rest/GameRestController.java`

### REST 1 — Query endpoint

Change `@GetMapping` path and add `@RequestParam` if the subject needs extra filters:

```java
@GetMapping("/stats/players/{alias}/games")
public ResponseEntity<?> getPlayerGames(
        @PathVariable String alias,
        @RequestParam(required = false) Integer minPoints,  // ← add subject params
        @RequestParam(required = false, defaultValue = "false") boolean won) {
    // ... filter results by minPoints if provided
}
```

### REST 2 — Insert with validation

Change the `@RequestBody` extraction and add validation:

```java
@PostMapping("/config/items")
public ResponseEntity<?> addConfigItem(@RequestBody Map<String, Object> body) {
    // Extract fields
    Integer playerCount = (Integer) body.get("playerCount");
    List<Integer> values = (List<Integer>) body.get("values");

    // Validate
    if (playerCount == null || playerCount < 1)
        return ResponseEntity.badRequest().body(Map.of("error", "playerCount required"));
    if (values == null || values.size() != 2 * playerCount)
        return ResponseEntity.badRequest().body(Map.of("error", "Need exactly 2*N values"));
    if (values.stream().anyMatch(v -> v == null || v <= 0))
        return ResponseEntity.badRequest().body(Map.of("error", "All values must be positive"));

    // Save
    var result = mainService.addItemConfig(gameId, ...);
    return ResponseEntity.status(201).body(result);
}
```

---

## 4. GameController.java

**Location:** `Server/src/main/java/mpp/server/rest/GameController.java`

Usually unchanged. Modify only if:
- Your move needs different body fields (e.g. `configIndex` instead of `row`/`col`)
- Your config submission has a different structure than `positions: [[r,c], ...]`

---

## 5. game-page.ts (Frontend)

**Location:** `NgClient/src/app/pages/game-page/game-page.ts`

### 5a. Pick components

Remove unused component imports and template sections. Keep only what your subject uses:

| Subject Pattern | Components to Keep |
|----------------|-------------------|
| Grid game (Groapa, Indiciu) | `game-state`, `game-grid` |
| Simultaneous + hand (TOM) | `game-state`, `player-hand`, `round-tracker`, `leaderboard` |
| Config before start (Bătălii navale) | `game-state`, `game-grid` (2 phases) |
| Dealt hand + grid (Scrabble) | `game-state`, `game-grid`, `player-hand` |
| Jury/scoring | `game-state`, `participant-table`, `leaderboard` |

### 5b. Signals to customize

```typescript
// Add subject-specific state signals
readonly categories = signal<string[]>([]);
readonly currentLetter = signal('');
readonly revealedCells = signal<{row:number, col:number, result:string}[]>([]);

// Rebuild computed signals for your components
readonly gridCells = computed<GridCell[][]>(() => { /* build from your state */ });
readonly handItems = computed<HandItem[]>(() => { /* convert ConfigItem[] */ });
readonly leaderboardEntries = computed<LeaderboardEntry[]>(() => { /* build scores */ });
```

### 5c. Event handling

In `handleGameEvent()`:
- `GAME_STARTED` / `GAME_SETUP` → parse setup data (categories, letter, board layout)
- `MOVE_MADE` → update local state (mark cells, update scores)
- `ROUND_REVEAL` → show round results (simultaneous games)
- `GAME_OVER` → set final scores

In `handlePlayerEvent()`:
- `HAND_DEALT` → set hand items

### 5d. Actions

Wire component outputs to `onMove()`:
- `onCellClick(event)` → `onMove(event.row, event.col, selectedValue)`
- `onHandSelect(event)` → `selectedHandItem.set(event.item)` or `onMove(null, null, event.item.display)`
- `onAddScore(event)` → `onMove(null, null, event.participantId + ':' + event.score)`

---

## 6. rest1-page.ts (Frontend)

**Location:** `NgClient/src/app/pages/rest1-page/rest1-page.ts`

Change:
- **Search input labels** — match what your REST 1 queries for
- **Table columns** — display fields from your `GameSummary` DTO
- **Expandable detail row** — show per-round data matching your subject
- **API call** — if you added extra query params, update `gameApi.getPlayerGames(alias, ...)`

---

## 7. rest2-page.ts (Frontend)

**Location:** `NgClient/src/app/pages/rest2-page/rest2-page.ts`

Change:
- **Form fields** — match your REST 2 body structure
- **Validation messages** — display server errors
- **API call** — update `gameApi.addItemConfig(...)` or `gameApi.addPositionConfig(...)`

---

## 8. game.service.ts (Frontend)

**Location:** `NgClient/src/app/services/game.service.ts`

Change only if:
- You renamed REST endpoints
- You added new endpoints (e.g. `selectConfig()`, `submitAnswer()`)
- You changed method parameters (e.g. `processMove` needs `configIndex` instead of `row`)

```typescript
// Example: add a subject-specific method
selectConfig(gameId: number, configIndex: number): Observable<Game> {
  return this.api.post<Game>(`/game/${gameId}/config/select`, { configIndex });
}
```

---

## Quick Checklist

Before running:

1. [ ] `DataInitializer` — right seed variant uncommented, data matches subject
2. [ ] `MainService` — constants set, `setupGame()` loads config, `processMove()` has game logic
3. [ ] `GameRestController` — REST 1 has right query params, REST 2 has validation
4. [ ] `game-page.ts` — right components in template, signals compute from your state
5. [ ] `rest1-page.ts` — columns match your DTO fields
6. [ ] `rest2-page.ts` — form fields match your REST 2 body
7. [ ] Delete `exam.db` before starting (or it uses stale data)

---

## Files That NEVER Change

These are reusable infrastructure — do not modify:

- `ApiService`, `WebSocketService` — HTTP + WS plumbing
- `SecurityConfig`, `AuthController`, `JwtUtil`, `JwtCookieFilter` — auth
- `HibernateConfig`, `HibernateUtils`, `AbstractHibernateCrudRepo` — DB
- `GameService`, `MoveService`, `RoundService`, `ConfigService`, `StatsService` — core services
- `PlayerUserDetailsService`, `AppUserDetailsService`, `AppUserDetails` — auth loading
- All 6 shared components (`game-grid`, `game-state`, `player-hand`, `round-tracker`, `leaderboard`, `participant-table`)
- `login.ts`, `app.ts`, `app.routes.ts`, `app.config.ts`
