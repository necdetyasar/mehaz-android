package tr.mehaz.app.domain.hifz

import tr.mehaz.app.core.database.Gecis
import tr.mehaz.app.core.database.GecisYoneticisi
import tr.mehaz.app.core.database.Veritabani
import java.io.File

/**
 * `hifz.db` şeması (Görev 5.1, K07: library.db'den ayrı; aynı paketli SQLite). Metin
 * `docs/04_MIMARI/semalar/hifz.sql` ile birebir aynıdır; birim testi karşılaştırır. Yayımlanmış geçiş
 * değiştirilmez; yenisi eklenir.
 */
object HifzSemasi {

    const val DOSYA_ADI = "hifz.db"

    /** v1 — `semalar/hifz.sql` ile aynı. */
    const val V1 = """-- hifz.db şeması v1 (Hıfz + hatırlatma + Nida hafızası). library.db'den ayrıdır.
-- Zaman: UTC epoch ms. Plan günleri yerel tarih + saat dilimi. Kimlikler TEXT (UUID).
PRAGMA foreign_keys=ON;

-- Kanonik Kur'an metni (Tanzil). Uygulama metni değiştirmez.
CREATE TABLE quran_edition(
  id TEXT PRIMARY KEY, title TEXT NOT NULL, variant TEXT NOT NULL CHECK(variant IN ('uthmani','simple')),
  source TEXT NOT NULL, license_notice TEXT NOT NULL, package_sha256 TEXT NOT NULL CHECK(length(package_sha256)=64),
  verse_count INTEGER NOT NULL CHECK(verse_count=6236), imported_at INTEGER NOT NULL, active INTEGER NOT NULL DEFAULT 0);
CREATE TABLE verse(
  edition_id TEXT NOT NULL REFERENCES quran_edition(id) ON DELETE CASCADE,
  sura INTEGER NOT NULL CHECK(sura BETWEEN 1 AND 114), ayah INTEGER NOT NULL CHECK(ayah>=1),
  ordinal INTEGER NOT NULL CHECK(ordinal BETWEEN 1 AND 6236), juz INTEGER CHECK(juz BETWEEN 1 AND 30), page INTEGER,
  text TEXT NOT NULL, text_sha256 TEXT NOT NULL CHECK(length(text_sha256)=64),
  PRIMARY KEY(edition_id,sura,ayah), UNIQUE(edition_id,ordinal));

-- Kullanıcının eklediği tilavet sesleri (dosyalar uygulama alanında; depoda değil).
CREATE TABLE recitation_asset(
  id TEXT PRIMARY KEY, reciter TEXT NOT NULL, sura INTEGER NOT NULL CHECK(sura BETWEEN 1 AND 114),
  ayah INTEGER, relative_path TEXT NOT NULL, sha256 TEXT NOT NULL CHECK(length(sha256)=64),
  byte_size INTEGER NOT NULL CHECK(byte_size>0), timing_json TEXT, license_note TEXT, added_at INTEGER NOT NULL);

-- Ezber birimi: ayet aralığı (ordinal ile).
CREATE TABLE passage(
  id TEXT PRIMARY KEY, start_ordinal INTEGER NOT NULL CHECK(start_ordinal BETWEEN 1 AND 6236),
  end_ordinal INTEGER NOT NULL CHECK(end_ordinal>=start_ordinal AND end_ordinal<=6236),
  label TEXT NOT NULL, kind TEXT NOT NULL CHECK(kind IN ('new','recent','old')),
  memorized_at INTEGER, active INTEGER NOT NULL DEFAULT 1, created_at INTEGER NOT NULL);
CREATE INDEX passage_range ON passage(start_ordinal,end_ordinal);

-- FSRS kartı: aralık başına tek etkin kart.
CREATE TABLE review_card(
  id TEXT PRIMARY KEY, passage_id TEXT NOT NULL REFERENCES passage(id) ON DELETE CASCADE,
  scheduler_version TEXT NOT NULL, parameter_set TEXT NOT NULL, desired_retention REAL NOT NULL CHECK(desired_retention>0 AND desired_retention<1),
  state_json TEXT NOT NULL, due_at INTEGER NOT NULL, last_review_at INTEGER, archived INTEGER NOT NULL DEFAULT 0);
CREATE UNIQUE INDEX review_card_active ON review_card(passage_id) WHERE archived=0;
CREATE INDEX review_card_due ON review_card(due_at) WHERE archived=0;

CREATE TABLE review_log(
  review_id TEXT PRIMARY KEY, card_id TEXT NOT NULL REFERENCES review_card(id) ON DELETE CASCADE,
  rating TEXT NOT NULL CHECK(rating IN ('again','hard','good','easy')), reviewed_at INTEGER NOT NULL,
  previous_state_json TEXT NOT NULL, next_state_json TEXT NOT NULL, source TEXT NOT NULL CHECK(source IN ('user','teacher')),
  session_id TEXT, reverted_at INTEGER);

-- Günlük plan ve görevler.
CREATE TABLE plan(
  id TEXT PRIMARY KEY, local_date TEXT NOT NULL, zone_id TEXT NOT NULL, version INTEGER NOT NULL CHECK(version>=1),
  budget_min INTEGER NOT NULL CHECK(budget_min>=0), reason TEXT NOT NULL,
  status TEXT NOT NULL CHECK(status IN ('active','superseded','done')), created_at INTEGER NOT NULL,
  UNIQUE(local_date,zone_id,version));
CREATE TABLE task(
  id TEXT PRIMARY KEY, plan_id TEXT NOT NULL REFERENCES plan(id) ON DELETE CASCADE, passage_id TEXT REFERENCES passage(id),
  type TEXT NOT NULL CHECK(type IN ('new','recent','old','micro')), estimated_min INTEGER NOT NULL CHECK(estimated_min>0),
  due_at INTEGER NOT NULL,
  status TEXT NOT NULL CHECK(status IN ('planned','due','offered','snoozed','started','completed','skipped','cancelled','unknown')),
  started_at INTEGER, completed_at INTEGER, plan_version INTEGER NOT NULL);
CREATE INDEX task_due ON task(due_at,status);

CREATE TABLE study_session(
  id TEXT PRIMARY KEY, task_id TEXT REFERENCES task(id), started_at INTEGER NOT NULL, ended_at INTEGER,
  elapsed_sec INTEGER CHECK(elapsed_sec>=0), method TEXT NOT NULL,
  result TEXT CHECK(result IN ('completed','incomplete','abandoned')), note TEXT);

-- Hatırlatma teslim kaydı (alarm kimliği: görev + plan sürümü + deneme).
CREATE TABLE reminder(
  id TEXT PRIMARY KEY, task_id TEXT NOT NULL REFERENCES task(id) ON DELETE CASCADE, plan_version INTEGER NOT NULL,
  attempt INTEGER NOT NULL CHECK(attempt>=1), due_at INTEGER NOT NULL, attempted_at INTEGER,
  channel TEXT CHECK(channel IN ('notification','audio','inbox','none')),
  outcome TEXT CHECK(outcome IN ('delivered','suppressed','deferred','denied','failed','noop')), policy_reason TEXT,
  UNIQUE(task_id,plan_version,attempt));
CREATE INDEX reminder_due ON reminder(due_at,outcome);

-- Olaylar ve giden kutusu (tekrar uygulanabilir, idempotent).
CREATE TABLE event(
  event_id TEXT PRIMARY KEY, schema_version INTEGER NOT NULL, type TEXT NOT NULL, occurred_at INTEGER NOT NULL,
  payload_json TEXT NOT NULL, consent_scope TEXT NOT NULL);
CREATE INDEX event_time ON event(occurred_at,type);
CREATE TABLE outbox(
  id TEXT PRIMARY KEY, event_id TEXT NOT NULL UNIQUE REFERENCES event(event_id) ON DELETE CASCADE,
  command TEXT NOT NULL, payload_json TEXT NOT NULL, status TEXT NOT NULL CHECK(status IN ('pending','done','failed')),
  retry_count INTEGER NOT NULL DEFAULT 0, next_at INTEGER);

-- Nida hafızası (varsayılan kapalı; kullanıcı denetiminde).
CREATE TABLE memory(
  id TEXT PRIMARY KEY, type TEXT NOT NULL CHECK(type IN ('episodic','semantic','procedural','relational')),
  key TEXT NOT NULL, value_json TEXT NOT NULL,
  origin TEXT NOT NULL CHECK(origin IN ('user_confirmed','user_stated','observed','inferred')),
  confidence REAL NOT NULL CHECK(confidence BETWEEN 0 AND 1), priority REAL NOT NULL DEFAULT 0.5 CHECK(priority BETWEEN 0 AND 1),
  status TEXT NOT NULL CHECK(status IN ('active','superseded','expired','deleted')), consent_scope TEXT NOT NULL,
  created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, last_used_at INTEGER, expires_at INTEGER,
  supersedes_id TEXT REFERENCES memory(id));
CREATE INDEX memory_key ON memory(key,status);
CREATE TABLE memory_evidence(
  memory_id TEXT NOT NULL REFERENCES memory(id) ON DELETE CASCADE,
  event_id TEXT NOT NULL REFERENCES event(event_id) ON DELETE CASCADE, PRIMARY KEY(memory_id,event_id));
CREATE INDEX memory_evidence_event ON memory_evidence(event_id);
-- Silinen hafızanın içeriksiz izi: aynı olaydan yeniden üretimi engeller.
CREATE TABLE memory_tombstone(key_hash TEXT PRIMARY KEY, deleted_at INTEGER NOT NULL);
CREATE VIRTUAL TABLE memory_fts USING fts5(memory_id UNINDEXED, text, tokenize='trigram');

CREATE TABLE strategy_stats(
  strategy_id TEXT PRIMARY KEY, success INTEGER NOT NULL DEFAULT 0 CHECK(success>=0),
  failure INTEGER NOT NULL DEFAULT 0 CHECK(failure>=0), updated_at INTEGER NOT NULL);
CREATE TABLE reflection_log(
  id TEXT PRIMARY KEY, period_start INTEGER NOT NULL, period_end INTEGER NOT NULL CHECK(period_end>period_start),
  evidence_ids_json TEXT NOT NULL, recommendation TEXT NOT NULL,
  state TEXT NOT NULL CHECK(state IN ('proposed','accepted','rejected')), version INTEGER NOT NULL);

-- Nida sohbeti: varsayılan saklanmaz; kullanıcı isterse süreyle.
CREATE TABLE nida_message(
  id TEXT PRIMARY KEY, conversation_id TEXT NOT NULL, role TEXT NOT NULL CHECK(role IN ('user','nida')),
  text TEXT NOT NULL, created_at INTEGER NOT NULL, expires_at INTEGER);

CREATE TABLE preference(key TEXT PRIMARY KEY, value_json TEXT NOT NULL, updated_at INTEGER NOT NULL);
"""

    val GECISLER: List<Gecis> = listOf(
        Gecis(1, "hifz.db v1 şeması") { it.betik(V1) },
    )

    /**
     * Hıfz veritabanını açar ve şemayı günceller. Yükseltmeden önce yedek `yedekKlasoru`na yazılır.
     * Hata olursa bağlantı kapatılır ve hata yukarı iletilir (veri silinmez).
     */
    fun ac(dosya: File, yedekKlasoru: File): Veritabani {
        val vt = Veritabani.ac(dosya)
        try {
            GecisYoneticisi.uygula(vt, GECISLER, yedekKlasoru)
        } catch (t: Throwable) {
            vt.close()
            throw t
        }
        return vt
    }
}
