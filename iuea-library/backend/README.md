# Usomi backend (Spring Boot)

Drop-in replacement for the Express server in `../server`: same 84 endpoints under `/api`, same JSON shapes, same database. Mobile and web clients only need their API base URL pointed here.

## Run

```bash
# Java 21+ (Android Studio's bundled JBR works: export JAVA_HOME=/snap/android-studio/current/jbr)
./mvnw spring-boot:run                 # :5000, DB from DATABASE_URL or JDBC_DATABASE_URL
./mvnw verify                          # all tests (needs Docker: Testcontainers Postgres)
./mvnw test -Dtest=LibraryFeaturesTest # one class
./mvnw test -Dtest='LibraryFeaturesTest#borrowLifecycle'
docker build -t usomi-backend .        # production image
```

Environment variables are the same as `../server/.env.example` (`DATABASE_URL` in `postgres://` form is accepted). Optional extras: `DB_POOL_SIZE`, `GEMINI_MODEL`, `UPLOADS_DIR`.

Books and podcasts work without any keys. Two optional settings add more:

- `STANDARD_EBOOKS_EMAIL`: the email of a [Standard Ebooks Patrons Circle](https://standardebooks.org/feeds) member. Their whole catalogue is then used, and readers get those editions in place of Gutenberg's. Without it only the newest releases are added.
- `PODCASTINDEX_KEY` and `PODCASTINDEX_SECRET`: free from [api.podcastindex.org](https://api.podcastindex.org). Adds trending shows to Apple's charts.

## Database

Flyway owns the schema. `V1__baseline.sql` is the Prisma init migration: on an existing Prisma database Flyway baselines at V1 and applies only V2+. Add changes as new `V<n>__name.sql` files; never edit an applied one.

## Layout

`app.usomi.<feature>` packages (`book`, `library`, `progress`, `review`, `borrow`, `podcast`, `chat`, `audio`, `translate`, `admin`, `user`), each with entity, repository and controller. Cross-cutting: `security` (JWT compatible with Express-issued tokens, per-user rate limits), `common` (error shape `{message}` / `{message, errors}`), `config` (caches, HTTP client), `notify` (email, FCM), `external` (Archive, Gutenberg, Open Library), `jobs` (cron).

## Differences from Express (intentional)

- Rate limits per signed-in user, not per IP (campus NAT shared one 100-request budget).
- External catalog / podcast / translation calls are cached and time-boxed.
- Fixed: progress saves with numeric `currentChapter` (were 400), admin book edits wiping faculty/tags/languages, uncached TTS crashing, `speed_reader` badge never awarded, subscriber ids exposed in podcast responses.
