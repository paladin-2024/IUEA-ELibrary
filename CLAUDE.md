# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Layout

All code lives in `iuea-library/`, an npm workspaces monorepo (`web`, `server`) plus a Flutter app:

- `server/`: Express API (CommonJS), Prisma + PostgreSQL. Serves both clients.
- `web/`: React 18 + Vite + Tailwind v4. **Admin-only.** It has no user-facing routes, so all student/reader features belong in mobile.
- `mobile/`: Flutter app (Provider, go_router, Dio). The actual end-user product.
- `shared/`: JSON constants (`api_endpoints.json`, `categories.json`, `languages.json`).

## Commands

Run from `iuea-library/`:

```bash
npm run install:all      # npm install + flutter pub get
npm run dev              # server (nodemon, :5000) + web (vite, :5173)
npm run dev:server | dev:web | dev:mobile
npm run build:web
npm run lint:web
npm run test:server
```

Server (from `iuea-library/server/`):

```bash
npx jest src/__tests__/books.test.js        # single test file
npx jest -t "name of test"                  # single test by name
npm run seed / npm run seed:clear           # seed books (--clear resets first)
npx prisma generate                         # required before tests (CI does this)
npx prisma migrate dev --name <name>        # user runs this; DB is not reachable from Claude's env
```

Mobile (from `iuea-library/mobile/`): `flutter analyze --no-fatal-infos`, `dart format --set-exit-if-changed lib/`, `flutter test`. CI enforces analyze + format. After provider/router changes, do a full restart, not a hot reload.

## Server architecture

- `src/app.js` builds the Express app (helmet, CORS, global rate limiter, routes mounted under `/api/*`, `/health`, error handler). `src/server.js` connects the DB, inits Firebase, serves `/uploads`, and registers the **node-cron jobs** (podcast RSS sync every 6h, reading reminders, overdue-loan marking, weekly digest). Tests import `app.js` only, so cron never runs in tests.
- Request flow: `routes/*.routes.js` → `middleware/authGuard` (JWT Bearer → loads `req.user` from Prisma, rejects inactive users) → `adminOnly` → `validate(schema)` (Zod schemas in `schemas/`, replaces `req.body` with parsed data) → `controllers/` → `services/` (external integrations: Gemini, R2, Firebase FCM, Internet Archive, Open Library, MyMemory translation, podcasts, email via nodemailer/Gmail SMTP).
- DB access goes through the singleton `src/config/prisma.js`. Complex analytics use `prisma.$queryRaw` tagged templates with Postgres syntax (cast counts with `COUNT(*)::integer`). Any Mongo/Mongoose references (e.g. `MONGODB_URI` in test setup, README mentions) are leftovers. The datasource env var is `DATABASE_URL`.
- Books come from several sources (manual upload to R2, Internet Archive, Gutenberg). External books are looked up by `id` with fallback to `archiveId`/`gutenbergId`. When importing from Archive.org, only accept EPUB or "Text PDF"/"Additional Text PDF". Plain `PDF` formats and items with `_scandata.xml` are scanned images.
- Tests (`src/__tests__/`, Jest + supertest) never hit a real DB: each file does `jest.mock('../config/prisma', () => require('./mocks/prisma.mock'))` and mocks external services, then mints JWTs with the test `JWT_SECRET` from `setup.js`. When adding a Prisma model, add it to `mocks/prisma.mock.js`.

## Web conventions

- All HTTP goes through `src/services/api.js` (axios instance; reads the JWT from the Zustand-persisted `iuea_auth` localStorage key, redirects to `/login` on 401). Don't import axios elsewhere.
- State: Zustand stores in `src/store/`; server data via TanStack Query. Icons: `react-icons` only. Styling: Tailwind only (v4 via `@tailwindcss/vite`, `@import "tailwindcss"`, no `@tailwind` directives, no inline styles).
- Desktop layout is a fixed maroon left sidebar (`components/layout/DesktopSidebar`) with the IUEA shield + "DIGITAL CURATOR" wordmark.

## Mobile conventions

- Layers: `core/` (constants, router, theme), `data/` (models, repositories, services incl. `api_service.dart` over Dio), `providers/` (ChangeNotifier state), `presentation/<feature>/`.
- Never hardcode colors/text styles/spacing: use `AppColors`, `AppTextStyles`, `AppSpacing` from `core/constants/`. Loading skeletons use `Shimmer.fromColors`.
- Bottom nav: Home, Library, Podcasts, Downloads, Profile. Android emulator reaches the host API at `http://10.0.2.2:5000/api`.

## Brand

Primary maroon `#7B0D1E`, accent gold `#C9A84C`, surface `#FDF6F7`, surface-dark `#2A0D12`. Use these as tokens, not ad hoc hex values.

## Environment / deploy

- Local Postgres runs on port **5433** (db `iuea_library`).
- Env: `server/.env` (see `iuea-library/README.md` for the full list), `web/.env.local` (`VITE_API_BASE_URL`, `VITE_GOOGLE_CLIENT_ID`), `mobile/.env` (`API_BASE_URL`, …).
- Deploys: web goes to Vercel automatically on push to main (SPA rewrite in `web/vercel.json`). Server goes to Render via a deploy hook in `.github/workflows/deploy.yml`.

## Workflow

- Branches: `main` is the deployment branch (pushes deploy to Vercel/Render). `dev` is staging. Every feature or fix gets its own branch off `dev` (e.g. `feature/spring-backend`), merged back into `dev` by PR. `dev` goes to `main` by PR when ready to ship.
- **Never add Claude/AI attribution** to commit messages or PR descriptions: no `Co-Authored-By: Claude`, no "Generated with Claude Code" lines.
- Don't commit unless explicitly asked. Otherwise, provide the commit message for the user to run.
