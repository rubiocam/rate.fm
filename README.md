# rate.fm
An application where users are able to rate whole albums song by song as opposed to having to rate the whole album.

## Backend (`backend/rate_fm`)

Spring Boot 4 · Java 17+ · PostgreSQL · Flyway · MusicBrainz for album data.

### Run tests
No database or Docker needed. Tests start an embedded PostgreSQL.
```
cd backend/rate_fm
./mvnw test
```

### Run locally
Needs a PostgreSQL database (defaults: `localhost:5432/ratefm`, user/password `ratefm`). Override with
`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`. Set `JWT_SECRET` (32+ bytes) outside of local dev.
MusicBrainz asks API clients to include contact info, so set
`MUSICBRAINZ_USER_AGENT` to something like `rate.fm/0.0.1 ( you@example.com )`.
```
./mvnw spring-boot:run
```

### API
| Method | Path | Auth | |
|---|---|---|---|
| POST | `/api/auth/register` | – | `{email, password, username, displayName?}` → `{token, user}` |
| POST | `/api/auth/login` | – | `{email, password}` → `{token, user}` |
| GET | `/api/auth/me` | ✓ | current user |
| GET | `/api/albums/search?q=&artist=` | – | search MusicBrainz release groups |
| GET | `/api/albums/{releaseGroupMbid}` | optional | album + tracklist with community averages (and your scores if signed in); imported on first view |
| PUT | `/api/tracks/{trackId}/rating` | ✓ | `{score: 1..10}` |
| DELETE | `/api/tracks/{trackId}/rating` | ✓ | remove your rating |
| GET | `/api/me/albums` | ✓ | albums you've rated, with your average |

Send the token as `Authorization: Bearer <token>`.

## Frontend (`frontend/`)

React + Vite + TypeScript. Bare-bones and functional, with no styling yet.

```
cd frontend
npm install      # first time only
npm run dev      # http://localhost:5173
```
The backend must be running on port 8080. The Vite dev server forwards `/api/*` to it.
