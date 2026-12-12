# Me'haz yerel dil modeli (Görev 6.1). Uyarlama kaynağı: llama.cpp examples/llama.android/lib/src/main/cpp/CMakeLists.txt
cmake_minimum_required(VERSION 3.22.1)
project("mehaz_llm" LANGUAGES C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED true)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED true)

if(ANDROID_ABI STREQUAL "arm64-v8a")
    # Telefon: resmî bağlamadaki gibi; her işlemci kuşağı için ayrı CPU kütüphanesi, açılışta uygun olan yüklenir.
    set(GGML_BACKEND_DL ON CACHE BOOL "" FORCE)
    set(GGML_CPU_ALL_VARIANTS ON CACHE BOOL "" FORCE)
    set(GGML_CPU_KLEIDIAI ON CACHE BOOL "" FORCE)
    set(GGML_OPENMP ON CACHE BOOL "" FORCE)
elseif(ANDROID_ABI STREQUAL "x86_64")
    # Yalnız emülatör testi: tek, genel CPU kütüphanesi (derleme süresi kısa kalsın).
    set(GGML_BACKEND_DL OFF CACHE BOOL "" FORCE)
    set(GGML_CPU_ALL_VARIANTS OFF CACHE BOOL "" FORCE)
    set(GGML_CPU_KLEIDIAI OFF CACHE BOOL "" FORCE)
    set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
else()
    message(FATAL_ERROR "Desteklenmeyen ABI: ${ANDROID_ABI}")
endif()

set(LLAMA_SRC ${CMAKE_CURRENT_LIST_DIR}/../../../llama.cpp)
add_subdirectory(${LLAMA_SRC} build-llama)

add_library(mehaz_llm SHARED mehaz_llm.cpp)

target_include_directories(mehaz_llm PRIVATE
        ${LLAMA_SRC}/common
        ${LLAMA_SRC}/include
        ${LLAMA_SRC}/ggml/include)

target_link_libraries(mehaz_llm
        llama
        llama-common
        android
        log)
