cmake_minimum_required(VERSION 3.22.1)
project(dted_native LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

find_library(log-lib log)

# 1. Qualcomm Hexagon HTP V79 NPU Whisper engine (ONNX Runtime QNN EP via dlopen — zero link-time ORT dep)
add_library(dted_htp_whisper SHARED
    htp_whisper.cpp
    whisper_mel.cpp
)

target_include_directories(dted_htp_whisper PRIVATE
    "${CMAKE_CURRENT_SOURCE_DIR}/ort/include"
)

target_compile_options(dted_htp_whisper PRIVATE -O3)

target_link_libraries(dted_htp_whisper PRIVATE
    ${log-lib}
    dl
    m
)

# 2. Optional: whisper.cpp CPU fallback JNI (built when -DWHISPER_CPP_DIR=... is passed)
if(DEFINED WHISPER_CPP_DIR)
    set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
    set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
    set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
    set(WHISPER_BUILD_SERVER OFF CACHE BOOL "" FORCE)
    set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
    set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)

    add_subdirectory("${WHISPER_CPP_DIR}" "${CMAKE_BINARY_DIR}/whisper_cpp_build")

    add_library(dted_whisper SHARED whisper_jni.cpp)
    target_include_directories(dted_whisper PRIVATE
        "${WHISPER_CPP_DIR}/include"
        "${WHISPER_CPP_DIR}/ggml/include"
    )
    target_compile_options(dted_whisper PRIVATE -O3)
    target_link_libraries(dted_whisper PRIVATE
        whisper
        ${log-lib}
    )
endif()
