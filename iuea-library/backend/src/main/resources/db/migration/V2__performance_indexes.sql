-- Usomi V2: indexes for the hot read paths + AudioCache storage key.
-- Safe on databases that were created by Prisma (all guarded with IF NOT EXISTS).

CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- Fast case-insensitive search (ILIKE '%q%') on titles/authors/people.
CREATE INDEX IF NOT EXISTS "Book_title_trgm_idx"  ON "Book" USING gin ("title" gin_trgm_ops);
CREATE INDEX IF NOT EXISTS "Book_author_trgm_idx" ON "Book" USING gin ("author" gin_trgm_ops);
CREATE INDEX IF NOT EXISTS "User_name_trgm_idx"   ON "User" USING gin ("name" gin_trgm_ops);
CREATE INDEX IF NOT EXISTS "User_email_trgm_idx"  ON "User" USING gin ("email" gin_trgm_ops);

-- Array membership filters (languages/faculty "has", podcast subscribers).
CREATE INDEX IF NOT EXISTS "Book_languages_gin_idx"       ON "Book"    USING gin ("languages");
CREATE INDEX IF NOT EXISTS "Book_faculty_gin_idx"         ON "Book"    USING gin ("faculty");
CREATE INDEX IF NOT EXISTS "Podcast_subscribers_gin_idx"  ON "Podcast" USING gin ("subscribers");

-- Default listing order + per-user shelves.
CREATE INDEX IF NOT EXISTS "Book_isActive_createdAt_idx"          ON "Book" ("isActive", "createdAt" DESC);
CREATE INDEX IF NOT EXISTS "UserProgress_userId_updatedAt_idx"    ON "UserProgress" ("userId", "updatedAt" DESC);
CREATE INDEX IF NOT EXISTS "UserProgress_userId_lastReadAt_idx"   ON "UserProgress" ("userId", "lastReadAt" DESC);
CREATE INDEX IF NOT EXISTS "UserProgress_lastReadAt_idx"          ON "UserProgress" ("lastReadAt");
CREATE INDEX IF NOT EXISTS "User_createdAt_idx"                   ON "User" ("createdAt");

-- The Express version wrote a non-existent column here; give the cache a real storage key.
ALTER TABLE "AudioCache" ADD COLUMN IF NOT EXISTS "fileKey" TEXT;
