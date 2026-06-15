# Tunisian Rami — Online (Open / Progressive-Melds Variant)

Real-time multiplayer web app for **Tunisian Rami** (the Maghreb version of Rummy),
open / progressive-melds variant. Server is authoritative; clients never receive
other players' hands or the contents of the stock.

## Stack
- **Backend** — Java 21, Spring Boot 3.3, Maven. STOMP over WebSocket for gameplay,
  REST for the lobby. In-memory room registry (MVP — no database).
- **Frontend** — Angular 22 (standalone components), `@stomp/stompjs`, `sockjs-client`.

## Repo layout
```
backend/   Spring Boot app.
           - com.tunisianrami.engine  ← pure Java, ZERO Spring imports
           - com.tunisianrami.web     ← REST lobby + room registry + bot
           - com.tunisianrami.ws      ← STOMP config, controllers, DTOs
frontend/  Angular app (lobby, game table, STOMP wiring).
```

The `engine` package is intentionally framework-free: card model, deck, melds,
turn-by-turn state machine, multi-round orchestration, and scoring all live
there and have ~80 dedicated JUnit tests around them.

## Run

### Prereqs
- JDK 21 (Eclipse Temurin recommended)
- Maven 3.9+
- Node 22.22+ or 24+ (Angular CLI 22 requires it)
- Angular CLI: `npm install -g @angular/cli`

On Windows with [Scoop](https://scoop.sh):
```
scoop bucket add java
scoop install temurin21-jdk maven nodejs-lts
npm install -g @angular/cli
```

### Backend
```
cd backend
mvn test                # run all JUnit tests (107 of them)
mvn spring-boot:run     # start on http://localhost:8080
```

### Frontend
```
cd frontend
npm install
ng serve                # dev server on http://localhost:4200
                        # proxies /api and /ws to localhost:8080
```

Then open **two browser tabs** on `http://localhost:4200`:
1. Tab A creates a room, sees a 6-character code, becomes host.
2. Tab B joins with that code.
3. (Optional) Host clicks **Add bot** to fill the room with a CPU player.
4. Host clicks **Start game** — both tabs flip to the table.
5. The current-turn tab can draw / meld / lay off / joker-swap / discard.
6. Reload either tab — the saved seat resumes automatically via STOMP CONNECT
   with the persisted token.

### One-vs-bot quick test
1. Create a room with `Alice`.
2. **Add bot** twice (room now has Alice + Bot-1 + Bot-2).
3. **Start game**. The bot turns play instantly; Alice is the only human at the table.

## Game rules (open variant — defaults)
- **2 standard 52-card decks + 4 jokers = 108 cards.**
- **2 – 4 players**, dealt **14 cards** each.
- Each turn: **draw** (stock or discard) → optional **meld / lay-off / joker-swap** → **discard**.
- First meld must total **≥ 51 pts** (configurable to 0 to disable).
- **Sequence**: ≥3 same-suit consecutive ranks. Ace low (A-2-3) or high (Q-K-A); no wrap K-A-2.
- **Set**: 3 – 4 same-rank, distinct suits (configurable).
- **Joker**: max 1 per combination, count strictly fewer than naturals.
- **Joker swap**: replace a table-meld joker with the matching natural; freed joker
  must be played on the same turn before discarding.
- **Going out**: empty your hand by discarding the last card.
- **Rami sec**: going out in a single turn (never having melded before) doubles
  every opponent's penalty.
- **Scoring** (loser hand sum): 2-10 face, J/Q/K = 10, A = 11, joker = 25.
- **Game end**: any player crosses **500 pts** (lowest total wins overall).

| Rule | Default |
| --- | --- |
| Players per room | 2–4 |
| Cards dealt per player | 14 |
| Decks | 2 standard + 4 jokers (108 cards) |
| Opening minimum points | 51 (0 disables) |
| Lay-off onto opponents' melds once opened | allowed |
| Jokers per combination, max | 1 |
| Sets require distinct suits | yes |
| Joker swap | allowed |
| Rami sec bonus | doubled penalty |
| Ace value in scoring | 11 |
| Joker value in scoring | 25 |
| Game target | 500 (lowest total wins) |

Override any of these by passing a custom `ruleSet` in the room-creation request:
```
POST /api/rooms
{ "nickname": "Alice",
  "ruleSet": { "openingMinimum": 30, "ramiSecBonus": false, ... } }
```

## REST lobby contract
| Verb | Path | Body / Header | Returns |
| --- | --- | --- | --- |
| POST | `/api/rooms` | `{ nickname, ruleSet? }` | 201 `{ roomId, playerId, playerToken }` |
| POST | `/api/rooms/{id}/join` | `{ nickname }` | 201 `{ roomId, playerId, playerToken }` |
| GET  | `/api/rooms/{id}` | — | 200 `RoomView` |
| POST | `/api/rooms/{id}/start` | header `X-Player-Token` (host) | 200 `RoomView` (→ `IN_GAME`) |
| POST | `/api/rooms/{id}/bot` | header `X-Player-Token` (host) | 201 `RoomView` (bot added) |

Errors return JSON `{ "error": "…" }` with HTTP 404 (unknown room) or 409
(full, duplicate nickname, non-host start, started room, etc.). Player tokens
never appear in any public view.

## STOMP gameplay contract

WebSocket endpoint: `ws://<host>:8080/ws` (SockJS-wrapped).

**CONNECT** must include the headers:
- `token` — the player's `playerToken` from create/join
- `roomId` — the room code

The auth interceptor validates both, then attaches a `StompPrincipal` whose
`name` is the player id (so `/user/...` routes correctly).

| Direction | Destination | Payload |
| --- | --- | --- |
| C→S | `/app/room/{id}/draw` | `{ source: "STOCK" \| "DISCARD" }` |
| C→S | `/app/room/{id}/meld` | `{ combinations: [[cardId, ...], ...] }` |
| C→S | `/app/room/{id}/layoff` | `{ meldId, cardIds: [...] }` |
| C→S | `/app/room/{id}/jokerSwap` | `{ meldId, jokerIndex, cardId }` |
| C→S | `/app/room/{id}/discard` | `{ cardId }` |
| C→S | `/app/room/{id}/resync` | `{}` (reconnection — server replays state + hand to caller) |
| C→S | `/app/room/{id}/leave` | `{}` |
| S→C | `/topic/room/{id}/state` | `GameStateView` (public) |
| S→user | `/user/queue/state` | `GameStateView` (only on resync) |
| S→user | `/user/queue/hand` | `PrivateHandView` (this player's hand only) |
| S→user | `/user/queue/error` | `{ error: string }` |

### Hidden-information guarantee
Public state contains **counts**, never **cards**. Private hands are only ever
delivered to `/user/{playerId}/queue/hand`, which Spring's user-destination
resolver scopes to the session whose principal name matches that playerId.
There is no code path where one player's hand contents reach another player.

## Bot stub
A trivial server-side bot fills empty seats so a single human can still play.
It always draws from the stock and discards the last card in hand (never melds),
so it cycles forever — useful only for verifying lobby + state flow, not as a
real opponent. Added per-room via `POST /api/rooms/{id}/bot`.

## Tests
- `mvn test` — **107 JUnit tests** covering: card model, 108-card deck with
  seeded shuffle, sequence / set / joker validation, opening minimum, scoring,
  full state machine (deal, draw/meld/layoff/joker-swap/discard, win, rami sec,
  multi-round), REST lobby API (MockMvc), STOMP broadcaster / message handler
  (mocked SimpMessagingTemplate), and the bot driver.
- `ng build` — production bundle: ~360 kB gzipped to ~97 kB.

## Build status
- [x] Tooling (JDK 21, Maven, Node, Angular CLI)
- [x] Repo skeleton
- [x] **Milestone 1** — pure rules engine + JUnit tests
- [x] **Milestone 2** — game state machine + multi-round flow
- [x] **Milestone 3** — room registry + REST lobby
- [x] **Milestone 4** — WebSocket / STOMP gameplay layer
- [x] **Milestone 5** — Angular client (lobby + game table + reconnection)
- [x] **Milestone 6** — bot stub, polish, README
