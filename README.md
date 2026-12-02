# Vibe Playlist

Type a mood, get a playlist of real songs. Or open a room, let each friend add a mood, and blend them
into one mix. Built for Indian music taste (Hindi, English, Hinglish), with a story card for every
playlist. No login needed.

![Landing page](docs/landing.png)

| Artists in a playlist | Story card |
| --- | --- |
| ![Artists page](docs/artists.png) | <img src="docs/story-card.png" alt="Story card" width="220"> |

## What it does

- **Playlists from a mood:** 8 to 15 songs with a name and a description, at a link anyone can open.
- **Group Vibe:** a room with a 6-letter code, up to 8 friends, one mood each. The host locks it and gets one blend.
- **Vibe Cards:** an Instagram-sized picture per playlist, plus link previews for chat apps.
- **Spotify export:** copies a playlist into your own Spotify. Spotify limits new apps to 5 listed people,
  so it sits behind a switch; everyone else gets Spotify search links and "Copy as text".

## Architecture

```mermaid
flowchart LR
    B[Browser<br/>React app] -->|pages, /api, /auth| F[Guest cookie and<br/>security headers]
    F --> R[Rate limiter<br/>sliding window, per IP]
    R --> P[Playlists]
    R --> G[Rooms]
    R --> C[Cards and<br/>link previews]
    R --> S[Spotify login<br/>and export]
    G --> P
    P --> K[(Mood cache)]
    P --> Q[(Daily quota)]
    P --> L[Retry, then verify]
    L --> AI[Gemini]
    L --> IT[iTunes Search<br/>is the song real?]
    S --> SP[Spotify]
    P --> DB[(PostgreSQL)]
    G --> DB
    K --- DB
    Q --- DB
```

One Spring Boot app serves both the API and the built React files, so there is no CORS and cookies just work.

### What happens to a mood

1. The **rate limiter** checks the caller's IP (3 new playlists a minute).
2. The **cache** looks for the same mood and languages. A hit costs no AI call and no quota.
3. The **quota** takes one of the visitor's 5 daily slots.
4. **Gemini** answers in a fixed JSON shape. The answer is parsed, checked and, on a temporary failure,
   retried up to twice with a growing wait.
5. Each song is looked up in **iTunes**; clear misses are dropped.
6. If Gemini still fails, a hand-picked **fallback** mix is served and the quota slot is given back.

## Design choices

| Choice | Why |
| --- | --- |
| Hand-written sliding-window limiter | A fixed window allows a double burst at its edge. Here any 60 seconds hold at most the limit, at O(1) amortised per request. |
| Quota in one SQL statement | `INSERT ... ON CONFLICT DO UPDATE ... WHERE used < limit RETURNING` checks and counts at once, so two requests can't both take the last slot. |
| Rooms lock with `FOR UPDATE` and a conditional `UPDATE` | Friends joining and the host locking can't interleave, and no row lock is held during the AI call. |
| No transaction around the AI call | It takes seconds; holding a database connection that long would starve other requests. |
| Mood fenced off in the prompt | The mood is data, never instructions, and the output is validated whatever it says. |
| Spotify tokens only in the server session | They never reach the browser or the database. The cost: a restart logs people out. |
| One error format (RFC 9457) | Every error is `problem+json`; every 429 carries `Retry-After`. |

## API

| Request | What it does |
| --- | --- |
| `POST /api/playlists` | `{"mood": "...", "languages": ["HINDI"]}` makes a playlist |
| `GET /api/playlists/{slug}` | One playlist (`/text` for plain text, `/card.png`, `/preview.png`) |
| `POST /api/playlists/{slug}/export/spotify` | Copies it to the logged-in person's Spotify |
| `POST /api/rooms`, `GET /api/rooms/{code}` | Opens a room, shows its state |
| `POST /api/rooms/{code}/moods`, `.../generate` | Adds a mood, locks and blends |
| `GET /api/me`, `/api/me/quota`, `/api/me/playlists` | Login state, quota left, own playlists |
| `GET /auth/spotify/login`, `POST /auth/logout` | Spotify login and logout |

## Run it

You need Docker, Java 21 and Node 22.

```bash
cp backend/.env.example backend/.env    # add your Gemini key
docker compose up -d db
cd frontend && npm ci && npm run build && cd ..
cd backend && ./mvnw spring-boot:run
```

Open http://127.0.0.1:8080 (not `localhost`: the Spotify login returns to 127.0.0.1). Without a Gemini
key you get the fallback mixes.

Everything in Docker instead: `docker compose --profile full up --build`. Tests (they start their own
throwaway database): `cd backend && ./mvnw test`.

## Deploy

The [Dockerfile](Dockerfile) builds one image with the whole app. Set these on the host:

| Variable | Value |
| --- | --- |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | The database, e.g. `jdbc:postgresql://host/name?sslmode=require` |
| `PUBLIC_URL` | `https://your-address` |
| `SECURE_COOKIES` | `true` (the app refuses to start on https without it) |
| `GEMINI_API_KEY` | Your key |
| `SPOTIFY_ENABLED`, `SPOTIFY_CLIENT_ID`, `SPOTIFY_CLIENT_SECRET` | Optional |
| `SPOTIFY_REDIRECT_URI` | `https://your-address/auth/spotify/callback`, exactly as in the Spotify dashboard |
| `SERVER_FORWARD_HEADERS_STRATEGY` | `native`, only behind a proxy you trust; check that the rate limiter sees visitors' real IPs |

Run one instance: logins, rate limits and cached cards live in its memory.

## Known limits

- Clearing cookies gives a new daily quota; the per-IP limit only slows that down.
- Exporting twice makes two Spotify playlists.
- Apple's song search allows about 20 lookups a minute, so under load some songs go unchecked.

## Credits

Java 21, Spring Boot 4, PostgreSQL 18, Flyway, React 19, Vite, Motion. Fonts: Funnel Display, Funnel Sans and
Noto Sans Devanagari, under the SIL Open Font License (texts in `frontend/public/fonts`).

© 2026 Kavyaansh Kundu
