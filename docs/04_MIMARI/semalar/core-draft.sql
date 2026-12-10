-- Minimal design fixture, NOT a production migration. Add full tables/contracts when first needed. v1 uses v1-reader.sql.
PRAGMA foreign_keys=ON;
CREATE TABLE work(id TEXT PRIMARY KEY,title TEXT NOT NULL);
CREATE TABLE edition(id TEXT PRIMARY KEY,work_id TEXT NOT NULL REFERENCES work(id),publisher TEXT,year INTEGER);
CREATE TABLE document(id TEXT PRIMARY KEY,edition_id TEXT NOT NULL REFERENCES edition(id),original_name TEXT NOT NULL,sha256 TEXT NOT NULL CHECK(length(sha256)=64),mime TEXT NOT NULL);
CREATE TABLE unit(id TEXT PRIMARY KEY,document_id TEXT NOT NULL REFERENCES document(id),ordinal INTEGER NOT NULL CHECK(ordinal>=0),printed_page TEXT,locator_json TEXT NOT NULL,UNIQUE(document_id,ordinal));
CREATE TABLE text_revision(id TEXT PRIMARY KEY,unit_id TEXT NOT NULL REFERENCES unit(id),rev INTEGER NOT NULL CHECK(rev>=1),text_sha256 TEXT NOT NULL CHECK(length(text_sha256)=64),origin TEXT NOT NULL CHECK(origin IN ('digital','ocr','corrected')),quality TEXT NOT NULL CHECK(quality IN ('digital','reviewed','ocr','suspect','failed','pending')),body TEXT NOT NULL,UNIQUE(unit_id,rev));
CREATE TABLE passage(id TEXT PRIMARY KEY,body TEXT NOT NULL,normalized TEXT NOT NULL);
CREATE TABLE passage_span(passage_id TEXT NOT NULL REFERENCES passage(id) ON DELETE CASCADE,ordinal INTEGER NOT NULL CHECK(ordinal>=0),revision_id TEXT NOT NULL REFERENCES text_revision(id),start_offset INTEGER NOT NULL CHECK(start_offset>=0),end_offset INTEGER NOT NULL CHECK(end_offset>=start_offset),PRIMARY KEY(passage_id,ordinal));
CREATE TABLE human_review(id TEXT PRIMARY KEY,revision_id TEXT NOT NULL REFERENCES text_revision(id),reviewed_at TEXT NOT NULL,reviewer TEXT NOT NULL);
CREATE VIRTUAL TABLE passage_fts USING fts5(passage_id UNINDEXED,body,normalized,tokenize='trigram');
CREATE TABLE ingest_job(id TEXT PRIMARY KEY,document_id TEXT NOT NULL REFERENCES document(id),idempotency_key TEXT NOT NULL UNIQUE,state TEXT NOT NULL CHECK(state IN ('queued','running','paused','blocked','failed','cancelled','completed')),step TEXT NOT NULL,processed_units INTEGER NOT NULL DEFAULT 0 CHECK(processed_units>=0),unit_total INTEGER CHECK(unit_total>=0),lease_until TEXT,error_code TEXT,CHECK(unit_total IS NULL OR processed_units<=unit_total));
-- Application transactions must populate/revise/remove derived FTS rows; active revision and full FK schema added in production.
