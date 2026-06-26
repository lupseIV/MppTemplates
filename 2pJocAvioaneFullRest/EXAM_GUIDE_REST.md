# FullRestTemplate — Exam Guide

**Stack:** Spring Boot 3.4.1 · REST · WebSocket (STOMP/SockJS) · Angular 21 · Hibernate/JDBC · No gRPC · No JavaFX

---

## Module structure

```
FullRestTemplate/
├── Model/       Identifiable<ID>, entity base
├── Repository/  CrudRepository, AbstractHibernateCrudRepo, AbstractJdbcCrudRepo,
│                HibernateUtils, JdbcUtils, log4j2.properties, hibernate.properties, jdbc.properties
├── Server/      Spring Boot: REST + WebSocket (STOMP)
│   └── config/      WebSocketConfig, HibernateConfig, JdbcConfig, SecurityConfig
│   └── exception/   GlobalExceptionHandler, ResourceNotFoundException
│   └── rest/        BaseRestController
│   └── security/    AppUserDetails, AppUserDetailsService
│   └── service/     BaseService (broadcast + sendToUser helpers)
│   └── ws/          WebSocketController (@MessageMapping), WebSocketEventListener
└── NgClient/    Angular 21 standalone
    └── services/    ApiService (REST), WebSocketService (STOMP)
    └── models/      models.ts (DTOs + ProblemDetail)
```

---

## Implementation order (per exam)

1. `application.properties` — set `game.player-count`, `game.round-count`, log filename
2. **Model/** — add `@Entity @Table` classes that `implement Identifiable<Long>`
3. **`HibernateConfig.java`** — add entity classes to `HibernateUtils.configure(...)`
4. **Repository/** — create `XxxRepo extends AbstractHibernateCrudRepo<Xxx, Long>`
5. **Service** — create `GameService extends BaseService`, inject repos, add game logic
6. **`WebSocketController.java`** — inject `GameService`, fill in `switch` cases
7. **REST controllers** — create `@RestController` classes extending `BaseRestController`
8. **NgClient models** — add DTO interfaces to `models/models.ts`
9. **NgClient services** — extend `ApiService`, use `WebSocketService` in components
10. **NgClient components** — create login, game, clasament components

---

## WebSocket patterns

### Server → Angular (push)

```java
// In GameService (extends BaseService):

// Broadcast to ALL connected clients:
broadcast("clasament", clasamentList);          // → Angular /topic/clasament
broadcast("game-state", gameStateDto);          // → Angular /topic/game-state
broadcast("players", playerList);               // → Angular /topic/players

// Send to ONE user:
sendToUser(username, "notify", Map.of("msg", "Your turn!"));  // → Angular /user/queue/notify
sendToUser(username, "error",  Map.of("msg", "Invalid move")); // → Angular /user/queue/error
```

### Angular → Server (action)

```typescript
// In a component:
private ws = inject(WebSocketService);

this.ws.send('action', { type: 'JOIN',   username: this.username });
this.ws.send('action', { type: 'SUBMIT', username: this.username, value: this.guess });
```

```java
// WebSocketController.java receives it:
case "JOIN"   -> gameService.onPlayerJoined(username);
case "SUBMIT" -> gameService.processSubmit(username, (String) payload.get("value"));
```

### Angular connect + subscribe pattern

```typescript
// Login component:
private ws = inject(WebSocketService);
players = signal<Player[]>([]);
clasament = signal<ClassamentEntry[]>([]);
message = signal<string>('');

onLogin(username: string) {
  this.ws.connect(username, () => {
    // Subscribe INSIDE the callback — connection is ready here
    this.ws.subscribe<Player[]>('/topic/players', data => this.players.set(data));
    this.ws.subscribe<ClassamentEntry[]>('/topic/clasament', data => this.clasament.set(data));
    this.ws.subscribe<{msg: string}>('/user/queue/notify', data => this.message.set(data.msg));

    // Tell server this user joined
    this.ws.send('action', { type: 'JOIN', username });
  });
}

ngOnDestroy() { this.ws.disconnect(); }
```

### Clasament rule (always do this when a game ends)

```java
// In GameService:
public void finalizeGame() {
    // 1. persist final scores
    // 2. push clasament to everyone
    broadcast("clasament", buildClassament());
}

private List<Map<String,Object>> buildClassament() {
    return playerRepo.findAll().stream()
        .sorted(Comparator.comparingInt(Player::getScore).reversed())
        .map(p -> Map.of("username", p.getUsername(), "score", p.getScore()))
        .toList();
}
```

---

## REST patterns

### Controller

```java
@RestController
@RequestMapping("/api/games")
public class GameController extends BaseRestController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    @GetMapping
    public ResponseEntity<?> getAll() {
        return ok(gameService.findAll());
    }

    @PostMapping("/configurations")
    public ResponseEntity<?> addConfig(@RequestBody ConfigDto dto) {
        // Validate
        if (dto.values() == null || dto.values().size() != dto.count() * 2)
            return badRequest("Configuration must have exactly " + dto.count() * 2 + " values");
        return created(gameService.saveConfig(dto));
    }

    @GetMapping("/{id}/players")
    public ResponseEntity<?> getPlayers(@PathVariable Long id) {
        return gameService.findById(id)
            .map(g -> ok(g.getPlayers()))
            .orElseThrow(() -> new ResourceNotFoundException("Game " + id + " not found"));
    }
}
```

### CORS — already configured in `SecurityConfig`
- REST: `/api/**` allows `http://localhost:4200`
- WebSocket: `/ws/**` allows `http://localhost:4200`

---

## Login type

| Exam type | What to do |
|-----------|-----------|
| **Nickname only** (no password) | Delete `SecurityConfig`, `AppUserDetails`, `AppUserDetailsService`; remove `spring-boot-starter-security` from `Server/build.gradle` |
| **Username + password** | Keep security files; create a concrete `@Service` subclass of `AppUserDetailsService` |

---

## Persistence

| Choice | Files to keep | Files to delete |
|--------|--------------|-----------------|
| **Hibernate (ORM)** | `HibernateConfig`, `AbstractHibernateCrudRepo`, `hibernate.properties` | `JdbcConfig`, `AbstractJdbcCrudRepo`, `jdbc.properties` |
| **Plain JDBC** | `JdbcConfig`, `AbstractJdbcCrudRepo`, `jdbc.properties` | `HibernateConfig`, `AbstractHibernateCrudRepo`, `hibernate.properties` |
| **Both** | Keep all | — |

---

## Common mistakes

| Mistake | Fix |
|---------|-----|
| Angular can't connect to WebSocket | Add `/ws/**` to permitted requests in `SecurityConfig.filterChain()` |
| `convertAndSendToUser()` message never arrives | The Angular `connect(username)` call must pass the same username as STOMP `login` header |
| Angular subscribes but gets nothing | Subscriptions must happen INSIDE the `onConnect` callback, not before |
| `@MessageMapping` method not called | Angular sends to `/app/action` but mapping says `@MessageMapping("something-else")` |
| CORS error on WS handshake | `SecurityConfig.corsConfigurationSource()` must cover `/ws/**` — already done in template |
| Hibernate tables not created | Entity class not registered in `HibernateConfig.initHibernate()` |
| Spring Security blocks everything | Use `.anyRequest().permitAll()` or `.requestMatchers("/api/**").permitAll()` for exam |
| `SimpMessagingTemplate` not injected | BaseService uses `@Autowired` field injection — the concrete `@Service` subclass must be a Spring bean |
| Topics and queues confused | `/topic/x` = broadcast to all; `/user/queue/x` = one user only |

---

## Useful commands

```bash
# Server
./gradlew :Server:bootRun

# Angular
cd NgClient
npm install          # first time — installs @stomp/stompjs and sockjs-client
npm start            # ng serve on http://localhost:4200

# Copy this template for a new exam subject
cd ..
../new-project-rest.ps1 MyExamProject
```

---

## Differences vs TemplatePractic (gRPC template)

| | TemplatePractic | FullRestTemplate |
|-|-----------------|-----------------|
| Real-time transport | gRPC streaming | WebSocket (STOMP/SockJS) |
| Desktop client | JavaFX | ✗ (Angular only) |
| Network module | Yes (proto + ObserverManager) | ✗ (Spring handles WS broker) |
| Push to all | `observerManager.broadcast()` | `broadcast("topic", data)` |
| Push to one | `observerManager.send(username, msg)` | `sendToUser(username, "queue", data)` |
| Angular login | Username sent in gRPC `LoginRequest` | Username sent as STOMP `login` header |
| Angular receive | gRPC stream callback | STOMP subscription callback |
| Angular send | gRPC `sendAction()` | `ws.send('action', { type, ... })` |
