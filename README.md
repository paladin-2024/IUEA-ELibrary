<p align="center">
  <img src="iuea-library/web/public/usomi_mark.png" alt="" width="88">
</p>

<h1 align="center">Usomi</h1>

<p align="center">Open a book and start reading. Free classics and podcasts, in your browser and on your phone.</p>

<p align="center">
  <a href="https://usomi.nzabb.tech"><img src="https://img.shields.io/website?url=https%3A%2F%2Fusomi.nzabb.tech&label=usomi.nzabb.tech&up_message=live&up_color=4B2FE0&down_message=down" alt="Site status"></a>
  <a href="https://github.com/paladin-2024/Usomi/actions/workflows/backend-ci.yml"><img src="https://github.com/paladin-2024/Usomi/actions/workflows/backend-ci.yml/badge.svg?branch=main" alt="Backend CI"></a>
  <a href="https://github.com/paladin-2024/Usomi/actions/workflows/web-ci.yml"><img src="https://github.com/paladin-2024/Usomi/actions/workflows/web-ci.yml/badge.svg?branch=main" alt="Web CI"></a>
  <a href="https://github.com/paladin-2024/Usomi/actions/workflows/mobile-ci.yml"><img src="https://github.com/paladin-2024/Usomi/actions/workflows/mobile-ci.yml/badge.svg?branch=main" alt="Mobile CI"></a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Flutter-3.50-02569B?logo=flutter&logoColor=white" alt="Flutter 3.50">
  <img src="https://img.shields.io/badge/React-18-20232A?logo=react" alt="React 18">
  <img src="https://img.shields.io/badge/Spring_Boot-4.1-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot 4.1">
  <img src="https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white" alt="PostgreSQL 16">
</p>

![The Usomi home page: a shelf of books, one open at its first line](docs/screenshots/home.webp)

## What you can do

- **Read without an account.** More than 78,000 books open right on the page. Sign in and your place follows you between the web and the app.
- **Pick a book by its first line.** Spin the shelf on the home page, or search by title, author or topic.
- **Listen to podcasts.** Popular shows for each topic, with a player that stays with you as you browse.
- **Go further in the app.** Highlights, books saved for offline reading, read aloud, page translation, a reading assistant and reading streaks.

| Read | Look closer |
|---|---|
| ![Pride and Prejudice open across two pages](docs/screenshots/reader.webp) | ![The page for Pride and Prejudice](docs/screenshots/book.webp) |
| **Explore** | **Listen** |
| ![Topics to explore](docs/screenshots/explore.webp) | ![The podcasts page](docs/screenshots/podcasts.webp) |

The website on a phone:

![Home, a book, the reader and podcasts on a phone](docs/screenshots/phone.webp)

## How it fits together

| Part | Where | Built with |
|---|---|---|
| App | [`iuea-library/mobile`](iuea-library/mobile) | Flutter |
| Website and admin | [`iuea-library/web`](iuea-library/web) | React, Vite, Tailwind CSS |
| API | [`iuea-library/backend`](iuea-library/backend) | Spring Boot, Java 21, PostgreSQL |
| Hosting | [`iuea-library/deploy`](iuea-library/deploy) | Docker Compose |

The app and the website use the same API. `iuea-library/server` is the earlier Express API, which the Spring Boot one replaces.

## Run it yourself

You need Java 21, Node 22, Docker, and Flutter for the app.

```bash
git clone https://github.com/paladin-2024/Usomi.git && cd Usomi/iuea-library

# 1. Database
docker run -d --name usomi-db -p 5433:5432 -e POSTGRES_DB=usomi -e POSTGRES_PASSWORD=dev postgres:16-alpine

# 2. API on http://localhost:5000
cd backend && DATABASE_URL=postgres://postgres:dev@localhost:5433/usomi ./mvnw spring-boot:run

# 3. Website on http://localhost:5173 (in a second terminal, from iuea-library)
npm install && npm run dev:web

# 4. App (in a third terminal, from iuea-library)
cd mobile && cp .env.example .env && flutter run
```

The book list downloads by itself the first time the API starts. Everything that needs a key is optional: see [the API's README](iuea-library/backend/README.md).

## Test

```bash
cd iuea-library/backend && ./mvnw verify     # needs Docker running
cd iuea-library && npm test --workspace=web
cd iuea-library/mobile && flutter test
```

## Branches

Each change gets its own branch and a pull request into `dev`, where it is tried out. `main` is what runs on [usomi.nzabb.tech](https://usomi.nzabb.tech). To put a new version live, see [Hosting](iuea-library/deploy/README.md).

## Where the books and shows come from

Books come from [Project Gutenberg](https://www.gutenberg.org), [Standard Ebooks](https://standardebooks.org) and the [Internet Archive](https://archive.org). Most are in the public domain in the United States, and the law can differ where you live. Podcasts come from each show's own feed, found through Apple Podcasts and [Podcast Index](https://podcastindex.org). Illustrations are from [3dicons.co](https://3dicons.co) and icons from [Hugeicons](https://hugeicons.com).
