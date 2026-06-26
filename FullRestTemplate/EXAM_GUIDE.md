# FullRestTemplate — Exam Implementation Guide

## Template Module Overview

| Module | Purpose | Key classes |
|--------|---------|-------------|
| `Model` | Entity classes + Identifiable interface | `Identifiable<ID>` |
| `Repository` | Data access — Hibernate or JDBC | `AbstractHibernateCrudRepo`, `AbstractJdbcCrudRepo`, `HibernateUtils`, `JdbcUtils` |
| `Server` | Spring Boot — REST + WebSocket + JWT auth | `SecurityConfig`, `WebSocketConfig`, `JwtUtil`, `AuthController`, `WebSocketController`, `GameService` (abstract) + 4 concrete subclasses |
| `NgClient` | Angular REST + WebSocket client | `ApiService`, `WebSocketService`, `models.ts` |

---

## Architecture (how the pieces connect)

```
Angular (port 4200)                          Spring Boot (port 8080)
─────────────────                            ────────────────────────
POST /api/auth/login ──────────────────────→ AuthController
  ← Set-Cookie: jwt=...; HttpOnly              validates via DaoAuthenticationProvider
                                                generates JWT via JwtUtil
                                                sets HTTP-only cookie

GET/POST /api/... ─────────────────────────→ REST Controllers
  (cookie sent automatically)                   JwtCookieFilter reads cookie → SecurityContext
                                                @RestController handles request

SockJS connect /ws ────────────────────────→ WebSocketConfig
  (cookie sent automatically)                   HandshakeInterceptor validates JWT cookie
                                                DefaultHandshakeHandler sets Principal
                                                → STOMP session established

STOMP send /app/action ────────────────────→ WebSocketController
                                                Principal.getName() = username from JWT
                                                delegates to GameService

  ← /topic/clasament (broadcast)               GameService.broadcast("clasament", data)
  ← /user/queue/notify (personal)              GameService.sendToUser(u, "notify", data)
```

---

## Order of Implementation (2-hour exam)

### 1. Read the subject (5 min)
Identify:
- How many players / clients
- Login type: username-only or username + password
- What actions players send (becomes your switch cases in `WebSocketController`)
- What the server pushes back (becomes your topic/queue payloads)
- What the 2 REST endpoints return (feeds into NgClient components)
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
    private String playerAlias;
    private int score;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    // getters + setters

    public long getDurationSeconds() {
        return (endTime == null) ? 0 : Duration.between(startTime, endTime).getSeconds();
    }
}
```

Register entities in `HibernateConfig`:
```java
HibernateUtils.configure(Game.class, Player.class);
```

---

### 3. Repositories (10 min)
Extend `AbstractHibernateCrudRepo` per entity. Add custom query methods.

```java
@Repository
public class GameRepo extends AbstractHibernateCrudRepo<Game, Long> {
    public GameRepo() { super(Game.class); }

    public List<Game> findFinishedOrdered() {
        try (Session s = getSession()) {
            return s.createQuery("from Game g where g.endTime is not null order by g.score desc", Game.class)
                    .list();
        }
    }
}
```

If the exam requires user+password login, create a `PlayerRepo` with `findByUsername()`:
```java
public Optional<Player> findByUsername(String username) {
    try (Session s = getSession()) {
        return s.createQuery("from Player p where p.username=:u", Player.class)
                .setParameter("u", username).uniqueResultOptional();
    }
}
```

---

### 4. Security setup (5 min)

Three modes are available. Pick ONE based on what the subject says.

#### MODE A — Username + password (default)

Keep everything as-is. Create concrete `PlayerUserDetailsService`:
```java
@Service
public class PlayerUserDetailsService extends AppUserDetailsService {
    private final PlayerRepo playerRepo;

    public PlayerUserDetailsService(PlayerRepo playerRepo) {
        this.playerRepo = playerRepo;
    }

    @Override
    protected Optional<AppUserDetails> findByUsername(String username) {
        return playerRepo.findByUsername(username)
            .map(p -> new AppUserDetails(p.getUsername(), p.getPassword()));
    }
}
```

Angular login: `apiService.login(username, password)`

#### MODE B — Nickname only + JWT cookie (recommended for nickname exams)

JWT cookie still works — WebSocket auth, REST auth, all unchanged. You just skip password validation.

**In code:**
1. `SecurityConfig.java` — comment out MODE A block (constructor + 3 beans), uncomment MODE B block
2. `AuthController.java` — comment out MODE A block, uncomment MODE B block

**Delete these files:**
- `AppUserDetails.java`
- `AppUserDetailsService.java`
- Any `PlayerUserDetailsService` you created

**Keep these files unchanged:**
- `JwtUtil.java` — still generates/validates tokens
- `JwtCookieFilter.java` — still reads cookie → SecurityContext
- `WebSocketConfig.java` — HandshakeInterceptor still validates JWT cookie
- `ApiService` (Angular) — `login()` just sends `{ username }` instead of `{ username, password }`

Angular login: `apiService.login(username, '')` or modify `login()` to accept only username.

**Angular ApiService.login() for nickname-only** — change the call in your login component:
```typescript
// Option 1: just pass empty password (server ignores it in MODE B)
this.api.login(this.username, '').subscribe(() => { ... });

// Option 2: add a loginNickname method to ApiService
loginNickname(username: string): Observable<any> {
    return this.http.post<any>(`${this.baseUrl}/auth/login`, { username }, { withCredentials: true }).pipe(
        tap(res => { this.loggedIn.set(true); this.username.set(res.username); }),
        catchError(e => this.handleError(e))
    );
}
```

#### MODE C — No security at all (simplest, no JWT)

If you want zero auth overhead:

**Delete these files:**
- `SecurityConfig.java`
- `AppUserDetails.java`
- `AppUserDetailsService.java`
- `JwtUtil.java`
- `JwtCookieFilter.java`
- `AuthController.java`

**Modify:**
- `Server/build.gradle` — remove `spring-boot-starter-security` and all `jjwt-*` dependencies
- `application.properties` — remove `jwt.secret` and `jwt.expiration-ms`
- `WebSocketConfig.java` — remove the HandshakeInterceptor and DefaultHandshakeHandler, use `.setAllowedOriginPatterns("*")` only
- `WebSocketController.java` — remove `Principal` parameter, get username from payload instead
- Angular — connect WebSocket directly without login, no `withCredentials` needed

---

### 5. Game logic service (20 min)

Pick the concrete service matching your exam. **Uncomment its `@Service` — only ONE active at a time.**

| Game type | File | Activate |
|-----------|------|----------|
| 1 player per game | `SinglePlayerGameService.java` | uncomment `@Service` |
| N players submit simultaneously | `NPlayerGameService.java` | uncomment `@Service` |
| 2 players alternate turns | `TwoPlayerGameService.java` | uncomment `@Service` |
| Jury / correctors / roles | `RoleBasedGameService.java` | uncomment `@Service` |

Then inside the chosen file:
1. Inject your repos via constructor (pass `SimpMessagingTemplate` to `super(messaging)`)
2. Fill in game logic methods (processSubmit / processMove / addScore)
3. Fill in response builders — they return `Map<String,Object>` which Jackson auto-serializes to JSON
4. Fill in `buildClassament()` in the parent `GameService` with your DB query

Example constructor with repos:
```java
@Service
public class SinglePlayerGameService extends GameService {
    private final GameRepo gameRepo;
    private final ConfigRepo configRepo;

    public SinglePlayerGameService(SimpMessagingTemplate messaging,
                                   GameRepo gameRepo, ConfigRepo configRepo) {
        super(messaging);
        this.gameRepo = gameRepo;
        this.configRepo = configRepo;
    }
    // ...
}
```

---

### 6. WebSocketController (10 min)

Inject your `GameService` and fill in the switch cases:

```java
@Controller
public class WebSocketController {
    private final SimpMessagingTemplate messagingTemplate;
    private final SinglePlayerGameService gameService; // or whichever type

    public WebSocketController(SimpMessagingTemplate messagingTemplate,
                               SinglePlayerGameService gameService) {
        this.messagingTemplate = messagingTemplate;
        this.gameService = gameService;
    }

    @MessageMapping("action")
    public void handleAction(Principal principal, @Payload Map<String, Object> payload) {
        String username = principal.getName(); // from JWT cookie
        String type = (String) payload.get("type");

        switch (type) {
            case "JOIN" -> {
                gameService.startGame(username);
                sendToUser(username, "notify", gameService.buildGameStart(username));
                sendToUser(username, "notify", gameService.buildClassament());
            }
            case "SUBMIT" -> {
                String value = (String) payload.get("value");
                gameService.processSubmit(username, value);
                sendToUser(username, "notify", gameService.buildRoundResult(username));
                if (gameService.isGameFinished(username)) {
                    gameService.finalizeGame(username);
                    sendToUser(username, "notify", gameService.buildGameEnd(username));
                    broadcast("clasament", gameService.buildClassament());
                }
            }
        }
    }
}
```

**Key point:** `principal.getName()` gives you the username from the JWT — you don't need to trust client-sent usernames.

---

### 7. REST controllers (10 min)

Two `@RestController` classes extending `BaseRestController`. These serve data to the Angular GET/POST endpoints.

```java
@RestController
@RequestMapping("/api/games")
public class GameController extends BaseRestController {
    private final GameRepo gameRepo;

    public GameController(GameRepo gameRepo) {
        this.gameRepo = gameRepo;
    }

    @GetMapping
    public ResponseEntity<?> getAll() {
        return ok(gameRepo.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id) {
        return gameRepo.findById(id)
            .map(this::ok)
            .orElseThrow(() -> new ResourceNotFoundException("Game " + id + " not found"));
    }
}
```

For POST (if required by the subject):
```java
@PostMapping
public ResponseEntity<?> create(@RequestBody ConfigDto dto) {
    Config config = new Config();
    config.setData(dto.data());
    configRepo.save(config);
    return created(config);
}
```

---

### 8. Angular client (15 min)

#### 8a. DTOs in `models/models.ts`
```typescript
export interface Player { id: number; username: string; score: number; }
export interface GameState { type: string; round: number; score: number; }
export interface ClassamentEntry { alias: string; score: number; duration: number; }
```

#### 8b. Game service extending `ApiService`
```typescript
@Injectable({ providedIn: 'root' })
export class GameService extends ApiService {
  getPlayers(): Observable<Player[]> { return this.get<Player[]>('/players'); }
  getGames(): Observable<Game[]> { return this.get<Game[]>('/games'); }
  addConfig(cfg: ConfigDto): Observable<ConfigDto> { return this.post('/configs', cfg); }
}
```

#### 8c. Login component
```typescript
@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  template: `
    <form (ngSubmit)="onLogin()">
      <input [(ngModel)]="username" name="u" placeholder="Username" required />
      <input [(ngModel)]="password" name="p" type="password" placeholder="Password" required />
      <button type="submit" [disabled]="api.loading()">Login</button>
      @if (api.error()) { <p style="color:red">{{ api.error() }}</p> }
    </form>`
})
export class LoginComponent {
  api = inject(ApiService);
  ws = inject(WebSocketService);
  router = inject(Router);
  username = ''; password = '';

  onLogin() {
    this.api.login(this.username, this.password).subscribe(() => {
      // Cookie is set — connect WebSocket (cookie sent automatically)
      this.ws.connect(() => {
        this.ws.subscribe('/topic/clasament', data => console.log('clasament', data));
        this.ws.subscribe('/user/queue/notify', data => console.log('notify', data));
        this.ws.send('action', { type: 'JOIN' });
      });
      this.router.navigate(['/game']);
    });
  }
}
```

#### 8d. Data display component
```typescript
@Component({
  selector: 'app-clasament',
  standalone: true,
  template: `
    <h2>Clasament</h2>
    @if (svc.loading()) { <p>Loading...</p> }
    @for (g of games(); track g.id) {
      <div>{{ g.playerAlias }} — Score: {{ g.score }} — Duration: {{ g.durationSeconds }}s</div>
    }`
})
export class ClassamentComponent implements OnInit {
  svc = inject(GameService);
  games = signal<Game[]>([]);

  ngOnInit() {
    this.svc.getGames().subscribe(data => this.games.set(data));
  }
}
```

#### 8e. Routes in `app.routes.ts`
```typescript
export const routes: Routes = [
  { path: 'login', component: LoginComponent },
  { path: 'game', component: GameComponent },
  { path: 'clasament', component: ClassamentComponent },
  { path: '', redirectTo: 'login', pathMatch: 'full' }
];
```

---

### 9. Test everything (10 min)
- Start Server (`./gradlew :Server:bootRun`)
- Start Angular (`cd NgClient && ng serve`)
- Log in via Angular → verify JWT cookie appears in browser DevTools (Application → Cookies)
- Verify WebSocket connects (no 401 on handshake)
- Test REST endpoints with browser or Postman (cookie is sent automatically from browser)
- Open multiple browser tabs → verify broadcasts arrive on all tabs

---

## Scenario Decision Tables

### Login type

| Exam says | Mode | What to do |
|-----------|------|-----------|
| Username + password | **A** | Keep everything. Create `PlayerUserDetailsService`. (see Step 4) |
| Username only (nickname) | **B** (recommended) | Switch SecurityConfig + AuthController to MODE B. Delete `AppUserDetails.java`, `AppUserDetailsService.java`. JWT cookie still protects REST + WebSocket. |
| Username only + no security needed | **C** | Delete all security files + JWT files. Remove security/jjwt deps from build.gradle. Simplest but no auth on REST or WebSocket. |

### Persistence

| Exam says | What to do |
|-----------|-----------|
| Use ORM (not Spring JPA) | Keep `HibernateConfig`, extend `AbstractHibernateCrudRepo`, delete `JdbcConfig`. |
| Use plain JDBC | Keep `JdbcConfig`, extend `AbstractJdbcCrudRepo`, delete `HibernateConfig`. Create tables via SQL. |
| Use both | Keep both configs. |

### Number of players

Change `game.player-count` in `application.properties`. Pick the matching service type (see Step 5).

---

## Game Type Patterns (WebSocket / STOMP)

### Pattern 1 — Single-player game flow

```
Angular                          Server
──────                           ──────
login(u, p) ───────────────────→ AuthController → cookie set
ws.connect() ──────────────────→ WebSocketConfig → JWT validated → handshake OK
ws.send('action', {type:'JOIN'})→ WebSocketController:
                                    gameService.startGame(username)
  ← /user/queue/notify             sendToUser(u, "notify", buildGameStart(u))
  ← /user/queue/notify             sendToUser(u, "notify", buildClassament())

ws.send('action', {type:'SUBMIT', value:'42'}) →
                                    gameService.processSubmit(u, "42")
  ← /user/queue/notify             sendToUser(u, "notify", buildRoundResult(u))
                                    if finished:
  ← /user/queue/notify               sendToUser(u, "notify", buildGameEnd(u))
  ← /topic/clasament                 broadcast("clasament", buildClassament())
```

### Pattern 2 — 2-player matchmaking

```java
// In WebSocketController — maintain waiting player
private final AtomicReference<String> waitingPlayer = new AtomicReference<>();

case "JOIN" -> {
    String opponent = waitingPlayer.getAndSet(null);
    if (opponent != null) {
        gameService.createGame(opponent, username);
        sendToUser(opponent, "notify", gameService.buildGameStart(opponent, username));
        sendToUser(username, "notify", gameService.buildGameStart(username, opponent));
    } else {
        waitingPlayer.set(username);
        sendToUser(username, "notify", Map.of("type", "WAITING"));
    }
}

case "MAKE_MOVE" -> {
    String position = (String) payload.get("position");
    var result = gameService.processMove(username, position);
    sendToUser(result.mover(), "notify", gameService.buildBoardUpdate(result, result.mover()));
    sendToUser(result.opponent(), "notify", gameService.buildBoardUpdate(result, result.opponent()));
    if (result.gameOver()) {
        gameService.finalizeGame(result.mover());
        broadcast("clasament", gameService.buildClassament());
    }
}
```

### Pattern 3 — N-player simultaneous submission barrier

```java
case "JOIN" -> {
    // Track joined players (use a Set<String> field)
    joinedPlayers.add(username);
    if (joinedPlayers.size() == gameService.playerCount) {
        gameService.startMultiplayerGame(joinedPlayers);
        broadcast("game-start", gameService.buildGameStart());
    } else {
        sendToUser(username, "notify", Map.of("type", "WAITING",
            "joined", joinedPlayers.size(), "needed", gameService.playerCount));
    }
}

case "SUBMIT" -> {
    String value = (String) payload.get("value");
    boolean allSubmitted = gameService.recordSubmission(username, value);
    if (allSubmitted) {
        gameService.processRound();
        broadcast("round-result", gameService.buildRoundResult());
        gameService.resetRound();
        if (gameService.isLastRound()) {
            for (String player : joinedPlayers) gameService.finalizeGame(player);
            broadcast("clasament", gameService.buildClassament());
        }
    }
}
```

### Pattern 4 — Role-based (jury/correctors)

```java
case "JOIN" -> {
    sendToUser(username, "notify", gameService.buildLoginResponse(username));
}

case "ADD_SCORE" -> {
    String participant = (String) payload.get("participant");
    int score = Integer.parseInt(payload.get("score").toString());

    // Check for duplicate
    if (gameService.alreadyScored(username, participant)) {
        sendToUser(username, "notify", gameService.buildDuplicateScoreError(participant));
        return;
    }

    boolean allScored = gameService.addScore(username, participant, score);
    broadcast("updates", gameService.buildParticipantUpdate(participant));
}
```

### Pattern 5 — Clasament auto-update (in EVERY subject)

After ANY game finishes, ALL connected clients must see the updated leaderboard:
```java
// After finalizeGame():
broadcast("clasament", gameService.buildClassament());
```

Angular subscribes once on connect:
```typescript
this.ws.subscribe('/topic/clasament', data => this.clasament.set(data));
```

### Pattern 6 — Angular POST for REST endpoint 2

```typescript
// In your game service:
addConfig(dto: ConfigDto): Observable<ConfigDto> {
    return this.post<ConfigDto>('/configs', dto);
}

// Minimal form component:
@Component({
    selector: 'app-add-config',
    standalone: true,
    imports: [FormsModule],
    template: `
        <form (ngSubmit)="onSubmit()">
            <input [(ngModel)]="value" name="value" placeholder="Enter data" required />
            <button type="submit" [disabled]="svc.loading()">Save</button>
            @if (svc.error()) { <p style="color:red">{{ svc.error() }}</p> }
            @if (saved) { <p style="color:green">Saved!</p> }
        </form>`
})
export class AddConfigComponent {
    svc = inject(GameService);
    value = '';
    saved = false;
    onSubmit() {
        this.svc.addConfig({ value: this.value }).subscribe(() => {
            this.saved = true; this.value = '';
        });
    }
}
```

---

## JWT Cookie Auth — Quick Reference

### How it works (zero frontend token management)

1. Angular calls `apiService.login(username, password)`
2. Server validates credentials → generates JWT → responds with `Set-Cookie: jwt=...; HttpOnly; Path=/`
3. Browser stores cookie automatically (invisible to JavaScript — HttpOnly)
4. Every subsequent HTTP request and WebSocket handshake includes the cookie
5. Server reads cookie → validates JWT → sets SecurityContext / Principal
6. On logout: `apiService.logout()` → server responds with expired cookie → browser clears it

### What Angular does NOT need to do

- No `localStorage.setItem('token', ...)`
- No `Authorization: Bearer ...` header
- No HTTP interceptor for token injection
- No token refresh logic
- No manual token passing to WebSocket

### Server-side flow

```
Request arrives
    ↓
JwtCookieFilter.doFilterInternal()
    ↓ reads cookie "jwt"
    ↓ calls jwtUtil.extractUsername(token)
    ↓ sets SecurityContextHolder.getContext().setAuthentication(...)
    ↓
REST Controller / @MessageMapping receives authenticated request
    ↓ Principal.getName() == username
```

### WebSocket handshake flow

```
SockJS HTTP request to /ws (with cookie)
    ↓
HandshakeInterceptor.beforeHandshake()
    ↓ reads cookie "jwt" from ServletRequest
    ↓ validates token via jwtUtil
    ↓ stores username in attributes map
    ↓ returns true (allow) or false (reject with 401)
    ↓
DefaultHandshakeHandler.determineUser()
    ↓ reads username from attributes
    ↓ returns Principal with getName() = username
    ↓
STOMP session established
    ↓ convertAndSendToUser(username, ...) works correctly
```

---

## Response Format — Map vs Proto

This template uses `Map<String,Object>` instead of proto `ServerResponse`. Jackson auto-serializes to JSON.

**Server builds:**
```java
Map.of("type", "GAME_START", "config", configData, "round", 1)
```

**Angular receives (via WebSocket):**
```json
{ "type": "GAME_START", "config": "...", "round": 1 }
```

**Angular receives (via REST):**
```json
{ "id": 1, "playerAlias": "alice", "score": 42, "startTime": "2024-..." }
```

Use records for cleaner DTOs if preferred:
```java
record GameDto(Long id, String playerAlias, int score, String startTime) {}

@GetMapping
public ResponseEntity<?> getAll() {
    return ok(gameRepo.findAll().stream()
        .map(g -> new GameDto(g.getId(), g.getPlayerAlias(), g.getScore(), g.getStartTime().toString()))
        .toList());
}
```

---

## Quick Reference — Most Common Mistakes

| Mistake | Fix |
|---------|-----|
| WebSocket handshake rejected 401 | User hasn't logged in first — call `apiService.login()` before `ws.connect()` |
| CORS error on login | Check `SecurityConfig.corsConfigurationSource()` — `localhost:4200` must be in `allowedOrigins`, `allowCredentials` must be `true` |
| Cookie not sent to WebSocket | `SockJS` sends cookies by default for same-site; verify CORS `allowCredentials: true` on server |
| `convertAndSendToUser()` doesn't deliver | Principal not set — check `DefaultHandshakeHandler.determineUser()` returns non-null |
| 403 on REST endpoints | JWT cookie expired or missing — re-login. Check `JwtCookieFilter` is registered before `UsernamePasswordAuthenticationFilter` |
| Spring fails to start | Missing concrete `@Service` for `AppUserDetailsService` — create `PlayerUserDetailsService` |
| `NoUniqueBeanDefinitionException` | More than one game service has `@Service` uncommented — only ONE |
| Hibernate creates no tables | Entity not registered in `HibernateConfig.initHibernate()` |
| Angular `withCredentials` missing | Every HTTP call must have `{ withCredentials: true }` — already set in `ApiService` helpers |
| WebSocket message not JSON-parsed | Angular `WebSocketService.subscribe()` auto-parses — use the callback data directly |
| `principal` is null in `@MessageMapping` | HandshakeInterceptor didn't set username in attributes, or `determineUser()` returned null |
| SockJS falls back to polling | Check browser console — if native WebSocket fails, SockJS uses xhr-polling (still works, just slower) |

---

## File Checklist

### Files you MUST create per exam:
- [ ] Entity classes in `Model` (e.g. `Game.java`, `Player.java`)
- [ ] Repository classes in `Server` (e.g. `GameRepo.java`, `PlayerRepo.java`)
- [ ] `PlayerUserDetailsService` (MODE A only — username+password login)
- [ ] Uncomment `@Service` on ONE game service subclass
- [ ] Fill in game logic in the chosen service
- [ ] Fill in `WebSocketController` switch cases
- [ ] 2 REST controllers in `Server`
- [ ] DTOs in `NgClient/models/models.ts`
- [ ] Angular service extending `ApiService`
- [ ] Angular components (login, game view, clasament)
- [ ] Routes in `app.routes.ts`

### Files that are READY (don't touch unless needed):
- `SecurityConfig.java` — JWT + cookie auth (has MODE A/B blocks, comment/uncomment)
- `WebSocketConfig.java` — handshake JWT validation configured
- `JwtUtil.java` — token generation/validation
- `JwtCookieFilter.java` — cookie → SecurityContext
- `AuthController.java` — login/logout (has MODE A/B blocks, comment/uncomment)
- `BaseRestController.java` — response helpers
- `BaseService.java` — broadcast/sendToUser helpers
- `GameService.java` — abstract base with clasament/finalizeGame
- `GlobalExceptionHandler.java` — RFC 7807 error responses
- `ApiService` (Angular) — HTTP with credentials + login/logout
- `WebSocketService` (Angular) — STOMP with cookie auth
- `app.config.ts` — HttpClient configured

### Files to DELETE per mode:

| File | MODE A (user+pass) | MODE B (nickname+JWT) | MODE C (no security) |
|------|--------------------|-----------------------|---------------------|
| `AppUserDetails.java` | KEEP | **DELETE** | **DELETE** |
| `AppUserDetailsService.java` | KEEP | **DELETE** | **DELETE** |
| `PlayerUserDetailsService` | CREATE | don't create | don't create |
| `JwtUtil.java` | KEEP | KEEP | **DELETE** |
| `JwtCookieFilter.java` | KEEP | KEEP | **DELETE** |
| `AuthController.java` | KEEP (MODE A) | KEEP (MODE B) | **DELETE** |
| `SecurityConfig.java` | KEEP (MODE A) | KEEP (MODE B) | **DELETE** |
| `WebSocketConfig.java` | KEEP | KEEP | KEEP (remove interceptor) |
| `HibernateConfig.java` | if ORM | if ORM | if ORM |
| `JdbcConfig.java` | if JDBC | if JDBC | if JDBC |
| `spring-boot-starter-security` | KEEP | KEEP | **REMOVE from build.gradle** |
| `jjwt-*` deps | KEEP | KEEP | **REMOVE from build.gradle** |
