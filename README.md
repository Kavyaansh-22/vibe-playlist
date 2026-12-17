# Vibe Playlist

[![CI](https://github.com/Kavyaansh-22/vibe-playlist/actions/workflows/ci.yml/badge.svg)](https://github.com/Kavyaansh-22/vibe-playlist/actions/workflows/ci.yml)

Type a mood, get a playlist of real songs. Or open a room, let each friend add a mood, and blend them
into one mix. Built for Indian music taste (Hindi, English, Hinglish), with a story card for every
playlist. No login needed.

**Try it live:** [vibe-playlist-lemon.vercel.app](https://vibe-playlist-lemon.vercel.app) (the first visit after a quiet spell takes a few seconds to wake up)

![Landing page](docs/landing.png)

| Artists in a playlist | Story card |
| --- | --- |
| ![Artists page](docs/artists.png) | <img src="docs/story-card.png" alt="Story card" width="220"> |

## What it does

- **Playlists from a mood:** 8 to 15 songs with a name and a description, at a link anyone can open.
- **Group Vibe:** a room with a 6-letter code, up to 8 friends, one mood each. The host locks it and gets one blend.
- **Vibe Cards:** an Instagram story picture per playlist, drawn like a record sleeve (the mood on an
  orange disc, a vinyl over it, the name and the first songs), plus link previews for chat apps.
- **A record to play with:** the vinyl on the home page turns slowly; grab it to stop or scratch it,
  fling it with a mouse or a finger, and it eases back to speed.
- **Spotify export:** copies a playlist into your own Spotify. Spotify limits new apps to 5 listed people,
  so it sits behind a switch; everyone else gets Spotify search links and "Copy as text".
- **A live counter:** the home page shows how many playlists the site has made so far.
- **Privacy and terms pages:** what the site keeps, who else sees it (Gemini, iTunes, Vercel, Neon,
  Spotify), how long it's kept, its two cookies, and an 18+ age limit.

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
4. **Gemini** answers in a fixed JSON shape. It first writes a short reading of the mood (energy, tempo,
   feeling, setting), then picks songs that fit that reading. The answer is parsed, checked and, on a
   temporary failure, retried up to twice with a growing wait.
5. Each song is looked up in **iTunes**; clear misses are dropped.
6. If Gemini still fails, a hand-picked **fallback** mix is served and the quota slot is given back.

## Design choices

| Choice | Why |
| --- | --- |
| Hand-written sliding-window limiter | A fixed window allows a double burst at its edge. Here any 60 seconds hold at most the limit, at O(1) amortised per request. |
| Quota in one SQL statement | `INSERT ... ON CONFLICT DO UPDATE ... WHERE used < limit RETURNING` checks and counts at once, so two requests can't both take the last slot. |
| Rooms lock with `FOR UPDATE` and a conditional `UPDATE` | Friends joining and the host locking can't interleave, and no row lock is held during the AI call. |
| No transaction around the AI call | It takes seconds; holding a database connection that long would starve other requests. |
| Better songs from the same small model | Gemini Flash-Lite allows about 500 free requests a day; the stronger Flash about 20. So instead of a bigger model, the schema puts a `reading` field before the songs (Gemini writes keys in schema order, so it reads the mood before choosing), it thinks a little first (`thinkingLevel: low`, more tokens but no extra requests), and the prompt asks it to skip hits that don't fit and to order songs as a flow. |
| Mood fenced off in the prompt | The mood is data, never instructions, and the output is validated whatever it says. |
| Spotify tokens only in the server session | They never reach the browser or the database. The cost: a restart logs people out. |
| One error format (RFC 9457) | Every error is `problem+json`; every 429 carries `Retry-After`. |
| No `Last-Modified` on static files | Files packed into the jar all carry the same 1980 date, so browsers were told an old `index.html` was unchanged and asked for asset files the new deploy had deleted: a blank page after every deploy. |
| Story card text kept between y 250 and 1680 | Instagram's profile row and reply bar cover the top and bottom of a story. The card shows as many songs as fit and counts the rest ("+9 more songs"). |
| Playlist count cached for a minute | `/api/stats` is the same for everyone, so it's sent as `public, max-age=60`: a browser reloading the home page reuses it instead of counting the table again. |
| Phone or computer stored, nothing more | Each playlist records only `MOBILE`, `DESKTOP` or `UNKNOWN`, from the `Sec-CH-UA-Mobile` hint or "Mobi" in the user agent. Enough for a site-wide split, too little to identify anyone. |
| No cookie banner | The only cookies are the guest ID and the Spotify session, both needed for the site to work, and the privacy page lists them. |
| Vinyl spin in `requestAnimationFrame`, not CSS | A CSS animation can't be grabbed mid-turn. The record keeps its own angle and speed: pointer capture for the drag, release speed from the last 100 ms, a motor that eases it back to speed, and no spin under reduced motion. |

## API

| Request | What it does |
| --- | --- |
| `POST /api/playlists` | `{"mood": "...", "languages": ["HINDI"]}` makes a playlist |
| `GET /api/playlists/{slug}` | One playlist (`/text` for plain text, `/card.png`, `/preview.png`) |
| `POST /api/playlists/{slug}/export/spotify` | Copies it to the logged-in person's Spotify |
| `POST /api/rooms`, `GET /api/rooms/{code}` | Opens a room, shows its state |
| `POST /api/rooms/{code}/moods`, `.../generate` | Adds a mood, locks and blends |
| `GET /api/me`, `/api/me/quota`, `/api/me/playlists` | Login state, quota left, own playlists |
| `GET /api/stats` | `{"playlists": 10}`, the site-wide count (cached for a minute) |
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
throwaway database): `cd backend && ./mvnw test`. GitHub Actions runs the same tests, after building the
frontend, on every push and pull request ([workflow](.github/workflows/ci.yml)).

## Deploy

Live setup: the [Dockerfile](Dockerfile) runs on Vercel (container runtime, free Hobby plan) and the data
lives on Neon (free Postgres). Both sit in US East, next to each other.

The image starts in about 3 seconds on one processor: it uses Java's quick-start compiler and a class
archive recorded during the build, so Vercel waking it after idle time is barely noticeable.

Environment variables on Vercel:

| Variable | Value |
| --- | --- |
| `PORT` | `8080` (Vercel's default is 80, which a non-root user can't open) |
| `DB_URL` | `jdbc:postgresql://<neon-host>/<db>?sslmode=require&channelBinding=require`, the direct host, not `-pooler`: Flyway needs a real session |
| `DB_USER`, `DB_PASSWORD` | From Neon |
| `PUBLIC_URL` | `https://<project>.vercel.app` |
| `SECURE_COOKIES` | `true` (the app refuses to start on https without it) |
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework`: Vercel replaces `X-Forwarded-For` with the visitor's IP, and the app can't be reached any other way |
| `SPRING_DATASOURCE_HIKARI_MAXIMUMPOOLSIZE` | `3`, so several copies of the app stay within Neon's connection limit |
| `GEMINI_API_KEY` | Your key |

Spotify export stays off in the live app. Logins live in one copy's memory, and Vercel runs several copies
and stops idle ones, so a login would not last. The demo video shows export running locally. Turning it
on would mean moving logins into the database.

Rate limits are counted per copy, so with several copies running they are looser. The daily quota is in
the database and holds across copies.

## Known limits

- The 5 daily playlists reset at midnight India time; the site says so on the Make page.
- Clearing cookies gives a new daily quota; the per-IP limit only slows that down.
- Exporting twice makes two Spotify playlists.
- Apple's song search allows about 20 lookups a minute, so under load some songs go unchecked.
- The song check counts titles as equal when one starts with the other, and lets songs through unchecked
  when Apple is busy, so an album name given as a song (like "Moosetape") can slip in.
- Playlists made before the device column was added have no phone or computer value.
- Gemini's free tier may use moods to improve Google's products, so the Make page asks people to leave
  private things out. The paid tier would end that.

## Credits

Java 21, Spring Boot 4, PostgreSQL 18, Flyway, React 19, Vite, Motion. Fonts: Funnel Display, Funnel Sans and
Noto Sans Devanagari, under the SIL Open Font License (texts in `frontend/public/fonts`).

© 2026 Kavyaansh Kundu
