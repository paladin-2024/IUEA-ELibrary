-- UserProgress only remembers the latest read of each book, so yesterday's readers vanished from the
-- charts when they read again today. One row per reader, book and hour keeps the history.
CREATE TABLE "ReadingLog" (
    "userId" TEXT NOT NULL REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE,
    "bookId" TEXT NOT NULL REFERENCES "Book"("id") ON DELETE CASCADE ON UPDATE CASCADE,
    "hour"   TIMESTAMP(3) NOT NULL,
    PRIMARY KEY ("userId", "bookId", "hour")
);
CREATE INDEX "ReadingLog_hour_idx" ON "ReadingLog" ("hour");

INSERT INTO "ReadingLog"
SELECT "userId", "bookId", date_trunc('hour', "lastReadAt") FROM "UserProgress" WHERE "lastReadAt" IS NOT NULL;
