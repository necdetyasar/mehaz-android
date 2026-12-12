cmake_minimum_required(VERSION 3.22.1)
project(mehaz_sqlite C)

add_library(mehaz_sqlite SHARED mehaz_sqlite_jni.c mehaz_sqlite_motor.c mehaz_sqlite_vec.c)
# sqlite-vec "sqlite3.h" başlığını buradan bulur (Görev 6.3a).
target_include_directories(mehaz_sqlite PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/sqlite)
target_compile_options(mehaz_sqlite PRIVATE -O2 -fvisibility=hidden)
target_link_libraries(mehaz_sqlite m)
# Android 15+ 16 KB bellek sayfası uyumu
target_link_options(mehaz_sqlite PRIVATE "-Wl,-z,max-page-size=16384")
