/*
 * Me'haz paketli SQLite derleme ayarları (K07, Görev 2.2a).
 * Hem Android (CMake/NDK) hem birim testleri için bilgisayarda yapılan derleme bu dosyayı kullanır;
 * ayarlar tek yerdedir.
 */
#ifndef MEHAZ_SQLITE_AYAR_H
#define MEHAZ_SQLITE_AYAR_H

/* Arama dizini: FTS5 (trigram ayırıcı dahil). */
#define SQLITE_ENABLE_FTS5 1
#define SQLITE_ENABLE_DBSTAT_VTAB 1         /* salt okunur sayfa istatistiği: Depolama kartındaki dağılım (Görev 4.3) */

/* Güvenli ve öngörülebilir davranış. */
#define SQLITE_DQS 0                       /* çift tırnaklı metin dizgesi kabul edilmez */
#define SQLITE_DEFAULT_FOREIGN_KEYS 1
#define SQLITE_ENABLE_API_ARMOR 1          /* yanlış API kullanımında çökme yerine hata */
#define SQLITE_OMIT_LOAD_EXTENSION 1       /* dışarıdan eklenti yüklenmez; sqlite-vec statik derlenir (mehaz_sqlite_vec.c) */
#define SQLITE_OMIT_DEPRECATED 1
#define SQLITE_OMIT_SHARED_CACHE 1
#define SQLITE_LIKE_DOESNT_MATCH_BLOBS 1
#define SQLITE_USE_URI 0

/* Bağlantı başına tek iş parçacığı; Kotlin katmanı bağlantıyı kilitler. */
#define SQLITE_THREADSAFE 2
#define SQLITE_DEFAULT_MEMSTATUS 0
#define SQLITE_DEFAULT_WAL_SYNCHRONOUS 1   /* WAL + NORMAL */
#define SQLITE_TEMP_STORE 3                /* geçici tablolar bellekte (Android'de /tmp yok) */
#define SQLITE_DEFAULT_FILE_PERMISSIONS 0600
#define HAVE_USLEEP 1

#endif
