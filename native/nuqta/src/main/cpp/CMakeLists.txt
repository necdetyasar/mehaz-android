# Me'haz Nuqta OCR (3.0.0, K76). llama.cpp + mtmd; uyarlama kaynağı: nuqta-ocr apps/core (Apache-2.0).
cmake_minimum_required(VERSION 3.22.1)
project("mehaz_nuqta" LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED true)

if(ANDROID_ABI STREQUAL "arm64-v8a")
    # Telefon: her işlemci kuşağı için ayrı CPU kütüphanesi; açılışta uygun olan yüklenir.
    set(GGML_BACKEND_DL ON CACHE BOOL "" FORCE)
    set(GGML_CPU_ALL_VARIANTS ON CACHE BOOL "" FORCE)
    set(GGML_CPU_KLEIDIAI ON CACHE BOOL "" FORCE)
    set(GGML_OPENMP ON CACHE BOOL "" FORCE)
elseif(ANDROID_ABI STREQUAL "x86_64")
    # Yalnız emülatör testi: tek, genel CPU kütüphanesi.
    set(GGML_BACKEND_DL OFF CACHE BOOL "" FORCE)
    set(GGML_CPU_ALL_VARIANTS OFF CACHE BOOL "" FORCE)
    set(GGML_CPU_KLEIDIAI OFF CACHE BOOL "" FORCE)
    set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
else()
    message(FATAL_ERROR "Desteklenmeyen ABI: ${ANDROID_ABI}")
endif()

set(LLAMA_SRC ${CMAKE_CURRENT_LIST_DIR}/../../../llama.cpp)
add_subdirectory(${LLAMA_SRC} build-llama)

add_library(mehaz_nuqta SHARED mehaz_nuqta.cpp)
target_include_directories(mehaz_nuqta PRIVATE ${LLAMA_SRC}/include ${LLAMA_SRC}/ggml/include ${LLAMA_SRC}/tools/mtmd)
target_link_libraries(mehaz_nuqta mtmd llama android log)

# Modelden bağımsız motor (3.1.0, K81): Anlam (vektör) ve Dil (sohbet şablonu için llama-common).
add_library(mehaz_model SHARED mehaz_model.cpp)
target_include_directories(mehaz_model PRIVATE ${LLAMA_SRC}/common ${LLAMA_SRC}/include ${LLAMA_SRC}/ggml/include)
target_link_libraries(mehaz_model llama-common llama android log)
