-- Carefully typeset editions from Standard Ebooks (StandardCatalog keeps it up to date).
-- "gutenbergId" links an edition to the same work in "CatalogBook"; null when Gutenberg does not have it.
CREATE TABLE "StandardBook" (
    "id"          TEXT PRIMARY KEY,
    "title"       TEXT NOT NULL,
    "author"      TEXT NOT NULL,
    "description" TEXT NOT NULL,
    "topic"       TEXT NOT NULL,
    "coverUrl"    TEXT,
    "fileUrl"     TEXT NOT NULL,
    "gutenbergId" INTEGER UNIQUE,
    "search"      TSVECTOR NOT NULL
);
