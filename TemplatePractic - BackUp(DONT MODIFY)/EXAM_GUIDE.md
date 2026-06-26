# Exam Implementation Guide

## Template Module Overview

| Module | Purpose | Key classes |
|--------|---------|-------------|
| `Model` | Entity classes + Identifiable interface | `Identifiable<ID>` |
| `Repository` | Data access — Hibernate or JDBC | `AbstractHibernateCrudRepo`, `AbstractJdbcCrudRepo`, `HibernateUtils`, `JdbcUtils` |
| `Network` | gRPC proto + shared utilities | `ObserverManager`, `GrpcServerStarter`, `service.proto` |
| `Server` | Spring Boot — gRPC service + REST controllers | `ServiceImpl`, `BaseRestController`, `GlobalExceptionHandler` |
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
Create `GameService` (or equivalent) in `mpp.server.service`.
This is a plain `@Service` class — no interface needed.
It holds:
- The repos (injected via constructor)
- The `ObserverManager<ServerResponse>` (passed in or owned here)
- Game state (round counter, score map, submission tracking)

Key methods to implement first:
1. `login(username)` — validates user, triggers game start when N players connected
2. `submitAction(...)` — processes player input, checks if all submitted, broadcasts result
3. `calculateScore(...)` — pure logic, write and test mentally before wiring up
4. `buildResponse(type, data)` — builds `ServerResponse` for broadcast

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

Change the trigger condition in `GameService` and `ServiceImpl`:
```java
// 3 players (default):
if (observerManager.size() == 3) { observerManager.broadcast(gameStartResponse); }

// 2 players:
if (observerManager.size() == 2) { observerManager.broadcast(gameStartResponse); }
```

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
