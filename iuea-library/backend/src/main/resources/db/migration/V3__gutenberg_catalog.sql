-- Our own copy of Project Gutenberg's official catalogue (GutenbergCatalog refreshes it weekly).
CREATE TABLE "CatalogBook" (
    "id"       INTEGER PRIMARY KEY,
    "title"    TEXT NOT NULL,
    "authors"  TEXT NOT NULL,
    "language" TEXT NOT NULL,
    "topic"    TEXT NOT NULL,
    "classic"  BOOLEAN NOT NULL,
    "search"   TSVECTOR NOT NULL
);
CREATE INDEX "CatalogBook_search_idx" ON "CatalogBook" USING gin ("search");
