# Exam Implementation Guide

## Template Module Overview

| Module | Purpose | Key classes |
|--------|---------|-------------|
| `Model` | Entity classes + Identifiable interface | `Identifiable<ID>` |
| `Repository` | Data access — Hibernate or JDBC | `AbstractHibernateCrudRepo`, `AbstractJdbcCrudRepo`, `HibernateUtils`, `JdbcUtils` |
| `Network` | gRPC proto + shared utilities | `ObserverManager`, `GrpcServerStarter`, `service.proto` |
| `Server` | Spring Boot — gRPC service + REST controllers | `ServiceImpl`, `BaseRestController`, `GlobalExceptionHandler`, `GameService` (abstract) + `SinglePlayerGameService` / `NPlayerGameService` / `TwoPlayerGameService` / `RoleBasedGameService` |
| `FxClient` | JavaFX desktop client | `MainApp`, `GrpcClientConnection`, `BaseController`, `BaseStreamObserver` |
| `NgClient` | Angular REST viewer (2 GET endpoints) | `ApiService`, `models.ts` |

---

## Order of Implementation (2-hour exam)

### 1. Read the subject (5 min)
Identify:
- How many players / clients
- Login type: username-only or username + password
- What actions players send (becomes your `sendAction` switch cases)
- What the server pushes back (becomes your `ServerResponse` payload)
- What the 2 REST endpoints return (feeds directly into NgClient)
- Which entities need to be persisted (Hibernate or JDBC)

---

### 2. Database schema + entities (15 min)
Create entity classes in `Model`, extending `Identifiable<Long>`:

```java
@Entity
@Table(name = "games")
public class Game implements Identifiable<Long> {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String status; // "WAITING", "PLAYING", "FINISHED"
    // getters + setters
}
```

Register entities in `HibernateConfig` (if using Hibernate):
```java
HibernateUtils.configure(Game.class, GamePlayer.class, Guess.class);
```
Or call `JdbcUtils.configure()` in `JdbcConfig` (if using plain JDBC).

---

### 3. Repositories (10 min)
Extend `AbstractHibernateCrudRepo` or `AbstractJdbcCrudRepo` per entity.
Add custom query methods needed by the game logic (e.g. `findByUsername`, `findByGameId`).
Annotate with `@Repository`.

```java
@Repository
public class GameRepo extends AbstractHibernateCrudRepo<Game, Long> {
    public GameRepo() { super(Game.class); }

    public List<Game> findByStatus(String status) {
        try (Session s = getSession()) {
            return s.createQuery("from Game g where g.status=:s", Game.class)
                    .setParameter("s", status).list();
        }
    }
}
```

---

### 4. Proto file (5 min)
Edit `Network/src/main/proto/service.proto`.
Keep message types generic — use `repeated string payload` to avoid adding fields mid-exam.
Run `./gradlew :Network:generateProto` then reload Gradle in IntelliJ.

---

### 5. Game logic service (20 min)
Four concrete service templates already exist in `mpp.server.service`. Pick the one matching your exam:

| Game type | File to use | Activate |
|-----------|-------------|---------|
| 1 player per game | `SinglePlayerGameService.java` | uncomment `@Service` |
| N players submit simultaneously | `NPlayerGameService.java` | uncomment `@Service` |
| 2 players alternate turns | `TwoPlayerGameService.java` | uncomment `@Service` |
| Jury / correctors / roles | `RoleBasedGameService.java` | uncomment `@Service` |

**Only ONE file should have `@Service` active at a time.**

Then inside the chosen file:
1. Inject your repos via constructor (follow the TODO comment)
2. Fill in `processSubmit()` / `processMove()` / `addScore()` with the scoring logic
3. Fill in `buildClassamentResponse()` with the DB query (already in `GameService` base)
4. Fill in `finalizeGame()` to set `endTime` and save the score

`ServiceImpl` already injects `GameService` (the abstract base) — Spring finds the one active subclass automatically.

---

### 6. gRPC ServiceImpl (10 min)
Fill in `ServiceImpl.java`:
- `subscribe()` — validate user, `observerManager.register()`, push `LOGIN_OK`
- `sendAction()` switch — delegate to `GameService`, broadcast when all players submitted

```java
case "SUBMIT_GUESS" -> {
    gameService.submitGuess(
        request.getParams(0),  // guesser
        request.getParams(1),  // target
        Integer.parseInt(request.getParams(2))  // position
    );
    if (gameService.allGuessesSubmitted()) {
        observerManager.broadcast(gameService.buildRoundResultResponse());
    }
}
```

---

### 7. REST controllers (10 min)
Two `@RestController` classes extending `BaseRestController`.
Call repo methods directly — no extra service layer needed.

```java
@RestController
@RequestMapping("/api/games")
public class GameController extends BaseRestController {

    private final GamePlayerRepo gamePlayerRepo;

    public GameController(GamePlayerRepo gamePlayerRepo) {
        this.gamePlayerRepo = gamePlayerRepo;
    }

    @GetMapping("/{gameId}/players")
    public ResponseEntity<?> getPlayers(@PathVariable Long gameId) {
        return ok(gamePlayerRepo.findByGameId(gameId));
    }
}
```

---

### 8. JavaFX client (20 min)
For each window, create an FXML file in `FxClient/src/main/resources/mpp/fxclient/views/`
and a controller extending `BaseController`.

**Login controller pattern:**
```java
@FXML void onLogin() {
    LoginRequest req = LoginRequest.newBuilder()
        .setUsername(usernameField.getText()).build();

    getStub().subscribe(req, new BaseStreamObserver<ServerResponse>(this) {
        @Override
        protected void handleResponse(ServerResponse response) {
            switch (response.getType()) {
                case "LOGIN_OK"      -> statusLabel.setText("Waiting for players...");
                case "GAME_START"    -> MainApp.switchScene("game.fxml", "Game",
                                           (GameController c) -> c.init(response));
                case "ROUND_RESULT"  -> { /* handle in GameController */ }
                case "FINAL_RANKING" -> showRanking(response.getPayloadList());
            }
        }
    });
}
```

**Switching scenes with data:**
```java
MainApp.switchScene("game.fxml", "Game", (GameController c) -> c.init(username, gameData));
```

---

### 9. Angular client (10 min)
1. Define DTOs in `models/models.ts` matching your REST response JSON
2. Create a service extending `ApiService` with the 2 GET methods
3. Create 2 components with `@for` loops displaying the data
4. Add routes in `app.routes.ts`
5. Run `ng serve` and test with browser

---

### 10. Test everything (10 min)
- Open 3 FxClient windows, log in with different usernames
- Verify automatic updates appear on all windows simultaneously
- Test REST endpoints with Postman
- Test Angular in browser

---

## Scenario Decision Table

### Login type

| Exam says | What to do |
|-----------|-----------|
| Username only | Delete `SecurityConfig`, `AppUserDetails`, `AppUserDetailsService`. Remove `spring-boot-starter-security` from `Server/build.gradle`. In `subscribe()`, just check if username exists in repo. |
| Username + password | Keep security classes. Extend `AppUserDetailsService`, inject your player repo, implement `findByUsername()`. `BCryptPasswordEncoder` is already wired. |

---

### Persistence

| Exam says | What to do |
|-----------|-----------|
| Use ORM (not Spring JPA) | Keep `HibernateConfig`, extend `AbstractHibernateCrudRepo` for your entities, delete `JdbcConfig`. |
| Use plain JDBC | Keep `JdbcConfig`, extend `AbstractJdbcCrudRepo`, delete `HibernateConfig`. Create tables manually via SQL script. |
| Use both | Keep both configs. Hibernate for some entities, JDBC for others. |

---

### Number of players / clients

Change `game.player-count` in `application.properties` — no code change needed:
```properties
game.player-count=2   # 2-player game (barcute, avioane)
game.player-count=3   # 3-player game (TOM, Cauta obiectele)
game.player-count=4   # etc.
```

The active game service reads `playerCount` via `@Value` and uses it for the submission barrier / matchmaking trigger automatically.

Also pick the matching service type (see Step 5):
- 2 players alternating → `TwoPlayerGameService` (matchmaking, not a count barrier)
- N players simultaneously → `NPlayerGameService` (barrier fires when `submissionCount == playerCount`)

---

### No JavaFX client required
Delete the `FxClient` module and remove it from `settings.gradle`.
Angular + REST is the only client.

---

### No Angular client required
The 2 REST endpoints are tested with Postman only.
Keep `@RestController` classes in Server but don't touch NgClient.

---

### REST endpoints need authentication
Switch `SecurityConfig` from Option A to Option B (already set up).
In Postman: set Auth → Basic Auth → enter username + password.
In Angular `ApiService`, add the `Authorization` header:
```typescript
protected get<T>(path: string, username: string, password: string): Observable<T> {
    const headers = { Authorization: 'Basic ' + btoa(username + ':' + password) };
    return this.http.get<T>(`${this.baseUrl}${path}`, { headers });
}
```

---

---

## Game Type Decision Table

Read the subject and classify it first — this determines the entire gRPC flow.

| Clue in subject | Game type | Key pattern |
|----------------|-----------|-------------|
| "Un joc cu un jucător" | **Single-player** | `subscribe()` pushes GAME_START immediately; use `send()` for game events, `broadcast()` for clasament only |
| "Doi utilizatori" / "2 jucători" alternate turns | **2-player turn-based** | Matchmaking queue (`AtomicReference<String> waitingPlayer`); send to each player individually |
| "Trei/N jucători" all submit simultaneously | **N-player simultaneous** | Wait-for-all barrier (`AtomicInteger submissionCount`); `broadcast()` results when counter == N |
| "Juriul format din 3 membri" / correctors / roles | **Role-based multi-user** | Each user has a role; `subscribe()` pushes role-specific data; `broadcast()` on any change |

---

## Common Game Patterns

### Pattern 1 — Clasament auto-update (worth 1p in EVERY subject)

When any game finishes, ALL connected clients must see the updated leaderboard automatically.
`observerManager` already holds every connected client — call `broadcast()` after any game ends.

**In GameService:**
```java
public ServerResponse buildClassamentResponse() {
    List<Game> finished = gameRepo.findFinishedOrdered(); // order by score desc
    ServerResponse.Builder b = ServerResponse.newBuilder().setType("CLASAMENT_UPDATE");
    for (Game g : finished) {
        long duration = Duration.between(g.getStartTime(), g.getEndTime()).getSeconds();
        // "alias|score|startTime|durationSeconds"
        b.addPayload(g.getPlayerAlias() + "|" + g.getScore() + "|" + g.getStartTime() + "|" + duration);
    }
    return b.build();
}
```

**In ServiceImpl.sendAction() after ANY game ends:**
```java
gameService.finalizeGame(username);                       // set endTime, save score
observerManager.send(username, gameService.buildGameEndResponse(username));
observerManager.broadcast(gameService.buildClassamentResponse()); // ALL clients update
```

**In FxClient handleResponse():**
```java
case "CLASAMENT_UPDATE" -> updateClassamentTable(response.getPayloadList());
// each payload item: "alias|score|startTime|duration" → split("|")
```

---

### Pattern 2 — Single-player game flow

One player per game instance. Server picks config from DB on `subscribe()`; use `observerManager.send()` not `broadcast()` for per-game events.

**In ServiceImpl.subscribe():**
```java
observerManager.register(username, responseObserver);
// TODO: validate username against repo
gameService.startGame(username); // picks random config, saves Game with startTime=now()
responseObserver.onNext(gameService.buildGameStartResponse(username)); // only this player
responseObserver.onNext(gameService.buildClassamentResponse());        // show leaderboard
// Do NOT call onCompleted()
```

**In ServiceImpl.sendAction():**
```java
case "SUBMIT" -> {
    String username = request.getParams(0);
    gameService.processSubmit(username, request.getParams(1));
    observerManager.send(username, gameService.buildRoundResultResponse(username)); // this player only
    if (gameService.isGameFinished(username)) {
        gameService.finalizeGame(username);
        observerManager.send(username, gameService.buildGameEndResponse(username));
        observerManager.broadcast(gameService.buildClassamentResponse()); // ALL clients
    }
}
```

---

### Pattern 3 — 2-player matchmaking

First player who subscribes waits; second player triggers game start.

**In ServiceImpl:**
```java
private final AtomicReference<String> waitingPlayer = new AtomicReference<>();

@Override
public void subscribe(LoginRequest request, StreamObserver<ServerResponse> responseObserver) {
    String username = request.getUsername();
    // TODO: validate username against repo
    observerManager.register(username, responseObserver);
    observerManager.send(username, ServerResponse.newBuilder()
        .setType("LOGIN_OK").addPayload(username).build());
    observerManager.send(username, gameService.buildClassamentResponse());

    String opponent = waitingPlayer.getAndSet(null);
    if (opponent != null && observerManager.contains(opponent)) {
        // Both ready — start game, each sees their own piece position
        gameService.createGame(opponent, username);
        observerManager.send(opponent, gameService.buildGameStartResponse(opponent, username));
        observerManager.send(username,  gameService.buildGameStartResponse(username, opponent));
    } else {
        waitingPlayer.set(username);
        observerManager.send(username, ServerResponse.newBuilder().setType("WAITING").build());
    }
}
```

**In ServiceImpl.sendAction() — turn-based move:**
```java
case "MAKE_MOVE" -> {
    String mover    = request.getParams(0);
    String position = request.getParams(1);
    MoveResult result = gameService.processMove(mover, position);
    // Both players see the board, but may receive different info (e.g. own piece vs opponent's)
    observerManager.send(result.getPlayer1(), gameService.buildBoardUpdate(result, result.getPlayer1()));
    observerManager.send(result.getPlayer2(), gameService.buildBoardUpdate(result, result.getPlayer2()));
    if (result.isGameOver()) {
        observerManager.broadcast(gameService.buildClassamentResponse());
    }
}
```

---

### Pattern 4 — N-player simultaneous submission barrier

All N players submit → process once → broadcast results. Reset counter for next round.

**In GameService:**
```java
private final AtomicInteger submissionCount = new AtomicInteger(0);
private final Map<String, String> submissions = new ConcurrentHashMap<>();
private static final int N = 3; // set from exam subject

public synchronized boolean recordSubmission(String username, String value) {
    submissions.put(username, value);
    return submissionCount.incrementAndGet() == N;
}

public void resetRound() {
    submissionCount.set(0);
    submissions.clear();
}
```

**In ServiceImpl.sendAction():**
```java
case "SUBMIT" -> {
    boolean allSubmitted = gameService.recordSubmission(
        request.getParams(0), request.getParams(1));
    if (allSubmitted) {
        observerManager.broadcast(gameService.buildRoundResultResponse());
        gameService.resetRound();
        if (gameService.isLastRound()) {
            observerManager.broadcast(gameService.buildClassamentResponse());
        }
    }
}
```

---

### Pattern 5 — Role-based users (Jury / Corrector subjects)

Multiple users with different roles. Each sees role-specific data on login; actions broadcast to all.

**In ServiceImpl.subscribe():**
```java
String role = userRepo.findByUsername(username).orElseThrow().getRole();
observerManager.register(username, responseObserver);
ServerResponse.Builder b = ServerResponse.newBuilder()
    .setType("LOGIN_OK").addPayload(role);
for (Participant p : participantRepo.findAll()) {
    b.addPayload(p.getName() + "|" + p.getStatus() + "|" + p.getTotal());
}
responseObserver.onNext(b.build());
```

**After one member submits a score:**
```java
// Broadcast to ALL connected jury members — each redraws their view
observerManager.broadcast(ServerResponse.newBuilder()
    .setType("PARTICIPANT_UPDATE")
    .addPayload(participant.getName() + "|" + participant.getStatus() + "|" + participant.getTotal())
    .build());
```

---

### Pattern 6 — Angular POST for REST 2

REST 2 almost always requires POST to add a new configuration (game config, board config, etc.).

**In your Angular service:**
```typescript
addConfig(dto: ConfigDto): Observable<ConfigDto> {
    return this.post<ConfigDto>('/configs', dto);
}
updateConfig(id: number, dto: ConfigDto): Observable<ConfigDto> {
    return this.put<ConfigDto>(`/configs/${id}`, dto);
}
```

**Minimal form component (add to a route in app.routes.ts):**
```typescript
@Component({
    selector: 'app-add-config',
    standalone: true,
    imports: [FormsModule],
    template: `
        <form (ngSubmit)="onSubmit()">
            <input [(ngModel)]="value" name="value" placeholder="Enter config data" required />
            <button type="submit" [disabled]="svc.loading()">Save</button>
            @if (svc.error()) { <p style="color:red">{{ svc.error() }}</p> }
            @if (saved) { <p style="color:green">Saved!</p> }
        </form>`
})
export class AddConfigComponent {
    protected svc = inject(GameService);
    value = '';
    saved = false;
    onSubmit() {
        this.svc.addConfig({ value: this.value }).subscribe({
            next: () => { this.saved = true; this.value = ''; },
            error: () => {}
        });
    }
}
```

---

### Pattern 7 — Game duration tracking

Every leaderboard shows duration in seconds. Store `startTime` + `endTime` in the Game entity.

```java
@Entity @Table(name = "games")
public class Game implements Identifiable<Long> {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String playerAlias;
    private int score;
    private LocalDateTime startTime;
    private LocalDateTime endTime;    // null while playing

    public long getDurationSeconds() {
        return (endTime == null) ? 0 : Duration.between(startTime, endTime).getSeconds();
    }
}
```

Set `game.setStartTime(LocalDateTime.now())` in `startGame()`.
Set `game.setEndTime(LocalDateTime.now())` in `finalizeGame()` before saving.

---

## Quick Reference — Most Common Mistakes

| Mistake | Fix |
|---------|-----|
| UI not updating in JavaFX | Wrap in `runOnUI()` — gRPC callbacks are NOT on the FX thread |
| `AppServiceGrpc` not found | Run `./gradlew :Network:generateProto` then reload Gradle |
| Spring fails to start | Missing concrete `@Service` for `AppUserDetailsService` — delete security classes if not needed |
| Broadcast fires too early | Track submission count with `synchronized` counter in `GameService` |
| Hibernate creates no tables | Entity class not registered in `HibernateConfig.initHibernate()` |
| JDBC tables don't exist | JDBC doesn't auto-create tables — run your SQL script first |
| CORS error in Angular | Check `SecurityConfig.corsConfigurationSource()` — `localhost:4200` must be in `allowedOrigins` |
| `onCompleted()` called on stream | Never call `responseObserver.onCompleted()` in `subscribe()` — only in `sendAction()` |
| Spring `NoUniqueBeanDefinitionException` on startup | More than one concrete service has `@Service` uncommented — only ONE should be active |
| `ClassCastException` in ServiceImpl | You cast to the wrong concrete type (e.g. `(SinglePlayerGameService)` but `NPlayerGameService` is active) |
