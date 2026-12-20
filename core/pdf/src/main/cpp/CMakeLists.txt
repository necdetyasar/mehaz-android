cmake_minimum_required(VERSION 3.22.1)
project(mehaz_pdf C)

# İnce JNI köprüsü. pdfium'a bağlanmaz; libpdfium.so (jniLibs) çalışma anında dlopen ile açılır.
add_library(mehaz_pdf SHARED mehaz_pdf_jni.c)
target_compile_options(mehaz_pdf PRIVATE -O2 -fvisibility=hidden)
target_link_libraries(mehaz_pdf dl m)
# Android 15+ 16 KB bellek sayfası uyumu
target_link_options(mehaz_pdf PRIVATE "-Wl,-z,max-page-size=16384")
