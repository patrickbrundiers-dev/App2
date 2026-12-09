cmake_minimum_required(VERSION 3.22.1)
project(vera_llama CXX)

# Vorgebaute llama.cpp-Bibliotheken (scripts/fetch-llama.sh), ADR-034.
set(LLAMA_DIR ${CMAKE_CURRENT_SOURCE_DIR}/../../../third_party/llama)
set(JNI_DIR ${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI})
if(NOT EXISTS ${LLAMA_DIR}/include/llama.h)
    message(FATAL_ERROR "llama.cpp fehlt. Bitte scripts/fetch-llama.sh ausführen.")
endif()

foreach(lib llama ggml ggml-base)
    add_library(${lib} SHARED IMPORTED)
    set_target_properties(${lib} PROPERTIES IMPORTED_LOCATION ${JNI_DIR}/lib${lib}.so)
endforeach()

add_library(vera_llama SHARED vera_llama.cpp)
target_include_directories(vera_llama PRIVATE ${LLAMA_DIR}/include)
target_compile_options(vera_llama PRIVATE -O2 -Wno-deprecated-declarations)
target_link_libraries(vera_llama llama ggml ggml-base android log dl)
# 16-KB-Seiten (Android 15+)
target_link_options(vera_llama PRIVATE "-Wl,-z,max-page-size=16384")
