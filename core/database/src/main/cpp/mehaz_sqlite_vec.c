/*
 * sqlite-vec (Görev 6.3a): anlam dizininin vektör işlevleri aynı kütüphaneye statik girer; dışarıdan eklenti
 * yüklenmez (SQLITE_OMIT_LOAD_EXTENSION açık kalır). Dosya sistemi işlevleri derlenmez. sqlite-vec/ altındaki
 * dosyalar değiştirilmez. SQLite'ın iç türleriyle çakışmasın diye ayrı derleme birimidir.
 */
#include "mehaz_sqlite_ayar.h"
#define SQLITE_CORE 1
#define SQLITE_VEC_STATIC 1
#define SQLITE_VEC_OMIT_FS 1
#include "sqlite-vec/sqlite-vec.c"
