# Context — MPP Exam Template (continue here)

## What this is

A reusable Gradle 9 multi-module Java project at `C:\Users\lupse\Desktop\mpp-pregatire\TemplatePractic\` built to cover all MPP/MAP exam subjects. The template is complete and ready to use. The primary exam subject is **JocMutariMPP** (N-player game, June 19 2026).

---

## Module structure

```
TemplatePractic/
├── Model/          Identifiable<ID> interface, entity base, jakarta.persistence-api
├── Repository/     CrudRepository, AbstractHibernateCrudRepo, AbstractJdbcCrudRepo,
│                   HibernateUtils, JdbcUtils, hibernate.properties, jdbc.properties,
│                   log4j2.properties (Log4j2, NOT Logback)
├── Network/        service.proto (generic gRPC), ObserverManager<T>, GrpcServerStarter
├── Server/         Spring Boot 3.4.1, ServiceImpl (gRPC), REST controllers,
│                   GameService (abstract) + 4 concrete services, SecurityConfig,
│                   GlobalExceptionHandler, application.properties
├── FxClient/       JavaFX 21, MainApp, GrpcClientConnection, BaseController,
│                   BaseStreamObserver (auto-dispatches to FX thread)
├── NgClient/       Angular 21 standalone, ApiService (get/post/put/delete),
│                   models.ts (ProblemDetail), app.routes.ts
└── Services/       empty placeholder (unused)
```

---

## Key technology choices

| Concern | Choice |
|---------|--------|
| Build | Gradle 9.2.0, multi-module |
| Server framework | Spring Boot 3.4.1 |
| Real-time comms | gRPC (net.devh:grpc-server-spring-boot-starter:3.1.0.RELEASE) |
| ORM | Hibernate 6.4.4.Final (NOT Spring Data JPA) via hibernate.properties |
| JDBC fallback | Plain JDBC via JdbcUtils + AbstractJdbcCrudRepo |
| DB (default) | SQLite for dev; PostgreSQL commented in .properties files |
| Logging | SLF4J + Log4j2 (log4j2.properties). Logback EXCLUDED from Spring Boot. |
| Desktop client | JavaFX 21 |
| Web client | Angular 21 (standalone components, signals, inject()) |
| REST errors | RFC 7807 Problem Details (spring.mvc.problemdetails.enabled=true) |
| Security | Spring Security with BCrypt, CORS for localhost:4200, HTTP Basic |

---

## Game service architecture (most important part)

`GameService.java` is an **abstract base class** (not `@Service`). Four concrete subclasses exist — **only ONE should have `@Service` uncommented** per exam:

| File | When to use | `@Service` |
|------|-------------|------------|
| `SinglePlayerGameService.java` | "un joc cu un jucator" | commented — uncomment to activate |
| `NPlayerGameService.java` | N players submit simultaneously | commented — uncomment to activate |
| `TwoPlayerGameService.java` | 2 players, turns alternate | commented — uncomment to activate |
| `RoleBasedGameService.java` | jury / correctors / roles | commented — uncomment to activate |

`ServiceImpl` injects `GameService` (the base) — Spring auto-wires whichever subclass has `@Service` active. In `subscribe()` and `sendAction()` you cast to the concrete type (e.g. `(SinglePlayerGameService) gameService`). All four cast blocks are already written as comments in `ServiceImpl.java`.

**Configurable constants** (no code change needed — edit `application.properties`):
```properties
game.player-count=3
game.round-count=3
```

---

## gRPC flow (critical — always follow this)

### `service.proto` (generic, no changes needed for most exams)
- `subscribe(LoginRequest) returns (stream ServerResponse)` — login, stays open
- `sendAction(ActionRequest) returns (Ack)` — player actions
- `ActionRequest` has `type: string` + `repeated string params`
- `ServerResponse` has `type`, `repeated string payload`, `error`, `errorMessage`

### ObserverManager (in Network module)
- `register(username, observer)` — called on login
- `broadcast(message)` — sends to ALL connected clients
- `send(username, message)` — sends to ONE client
- `contains(username)`, `size()`, `getAllUsernames()`

### CLASAMENT RULE (1p in every exam subject — never skip)
After any game ends:
```java
gameService.finalizeGame(username);                               // sets endTime, saves score
observerManager.send(username, gameService.buildGameEndResponse(username));
observerManager.broadcast(gameService.buildClassamentResponse()); // ALL clients update leaderboard
```

---

## Files to touch per exam (in order)

1. **`application.properties`** — set `game.player-count`, `game.round-count`, log filename
2. **`Model/`** — add entity classes (`@Entity @Table`, `implements Identifiable<Long>`)
3. **`HibernateConfig.java`** — add entity classes to `HibernateUtils.configure(...)`
4. **`Repository/`** — create `XxxRepo extends AbstractHibernateCrudRepo<Xxx, Long>`, add custom queries
5. **`service.proto`** — usually no change needed; run `./gradlew :Network:generateProto` if changed
6. **One of the 4 service files** — uncomment `@Service`, inject repos, fill in logic TODOs
7. **`ServiceImpl.java`** — uncomment the matching subscribe/sendAction block, fill in switch cases
8. **REST controllers** — create `@RestController` classes extending `BaseRestController`
9. **`FxClient/`** — FXML + controller extending `BaseController`, use `BaseStreamObserver`
10. **`NgClient/`** — add DTOs to `models.ts`, extend `ApiService`, create components

---

## Scenario quick reference

### Login type
- **Username only** → delete `SecurityConfig`, `AppUserDetails`, `AppUserDetailsService`; remove `spring-boot-starter-security` from `Server/build.gradle`
- **Username + password** → keep security classes; extend `AppUserDetailsService`, implement `findByUsername()`

### Persistence
- **ORM (default)** → keep `HibernateConfig`, extend `AbstractHibernateCrudRepo`, delete `JdbcConfig`
- **Plain JDBC** → keep `JdbcConfig`, extend `AbstractJdbcCrudRepo`, delete `HibernateConfig`, create tables manually
- **Both** → keep both configs

### No FxClient needed → delete module, remove from `settings.gradle`
### No NgClient needed → keep REST controllers, test with Postman

---

## Common mistakes

| Mistake | Fix |
|---------|-----|
| UI not updating in JavaFX | Wrap in `runOnUI()` — gRPC callbacks NOT on FX thread |
| `AppServiceGrpc` not found | Run `./gradlew :Network:generateProto` then reload Gradle |
| Spring fails to start (no UserDetailsService bean) | Delete security classes if login is username-only |
| Broadcast fires too early | Use `AtomicInteger` counter in `NPlayerGameService.recordSubmission()` |
| Hibernate creates no tables | Entity class not registered in `HibernateConfig.initHibernate()` |
| JDBC tables don't exist | Run SQL script manually — JDBC never auto-creates |
| CORS error in Angular | Check `SecurityConfig.corsConfigurationSource()` — `localhost:4200` must be in `allowedOrigins` |
| `onCompleted()` called on stream | Never call in `subscribe()` — only in `sendAction()` |
| Spring `NoUniqueBeanDefinitionException` | More than one concrete service has `@Service` active — only ONE |
| `ClassCastException` in ServiceImpl | Wrong concrete type cast — must match the active `@Service` |
| `Cannot resolve symbol 'StreamObserver'` in FxClient | Add `io.grpc:grpc-stub:1.62.2` to `FxClient/build.gradle` |

---

## Primary exam subject — JocMutariMPP (June 19, 2026)

- **N players** (N≥2), login by **nickname (porecla)**
- **N/2-th player** chooses config (2×N natural numbers = point values per position)
- Game type: **N-player simultaneous** → use `NPlayerGameService`
- Each round: player generates random Y (1 to 2N), advances Y positions
  - Position occupied → give target half the position value, take their spot
  - Position > 2N → go to start, get 10 bonus points
- Game ends after **N rounds**
- **REST 1**: for a player, games where ≥5 points scored; show rounds/positions/points
- **REST 2**: **Angular web client** + REST to add new configuration (validate 2N values)
- **ORM** for 2 entities (not SpringJPA), **PostgreSQL** database named `MutariMPP`
- Logging to `JocMutariMPP_19.06.2026.log`
- **No Spring Security** (nickname-only login) → delete security classes

### Barem (grading)
- Incepere joc 0.5p, Alegere configuratie 0.75p, Generare numar 0.75p
- Final joc 1p, REST1 1p, REST2 0.5p + 0.75p client web
- ORM 1p, DB structure 0.5p, Architecture 0.5p
- Logging 0.25p, Config files 0.25p, Github 0.25p

---

## What was already done in previous sessions

Everything in the template was built from scratch across two chat sessions:
- All module `build.gradle` files configured (Gradle 9, correct deps, no Logback)
- All template Java classes created with full TODO comments
- All config files created (`hibernate.properties`, `jdbc.properties`, `log4j2.properties`, `application.properties`)
- `service.proto` created (generic, works for all exam types)
- Angular base app created (`ApiService`, `models.ts`, routes, app.config)
- `EXAM_GUIDE.md` written with 10-step implementation order + all patterns
- ~20 previous-year exam subjects analyzed; template verified to cover all game types
- Game services split into 4 concrete types (Single/NPlayer/TwoPlayer/RoleBased)
- `grpc-stub` dep added to FxClient (fixes `StreamObserver` resolve error)
- `ObserverManager.getAllUsernames()` added

## What still needs to be done

Nothing in the template itself — it is complete. The next step is to **implement JocMutariMPP** using the template as a starting point.

Suggested starting point for the next session:
> "I want to implement JocMutariMPP using the TemplatePractic template. The template is complete and located at C:\Users\lupse\Desktop\mpp-pregatire\TemplatePractic\. Read EXAM_GUIDE.md and the primary subject description in this file, then help me implement it step by step."
