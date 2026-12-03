cmake_minimum_required(VERSION 3.22.1)
project(dted_whisper LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# WHISPER_CPP_DIR must point to a checkout of ggml-org/whisper.cpp (v1.9.6+)
if(NOT DEFINED WHISPER_CPP_DIR)
    message(FATAL_ERROR "Set -DWHISPER_CPP_DIR=/path/to/whisper.cpp")
endif()

option(DTED_ENABLE_HEXAGON "Enable native Qualcomm Hexagon HTP NPU backend (ggml-hexagon)" OFF)

set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_BACKEND_DL OFF CACHE BOOL "" FORCE)

if(DTED_ENABLE_HEXAGON)
    set(GGML_HEXAGON ON CACHE BOOL "" FORCE)
    message(STATUS "D&TED: Building whisper.cpp with native Qualcomm Hexagon HTP NPU (GGML_HEXAGON=ON)")
else()
    set(GGML_HEXAGON OFF CACHE BOOL "" FORCE)
endif()

add_subdirectory("${WHISPER_CPP_DIR}" "${CMAKE_BINARY_DIR}/whisper_cpp_build")

add_library(dted_whisper SHARED whisper_jni.cpp)

target_include_directories(dted_whisper PRIVATE
    "${WHISPER_CPP_DIR}/include"
    "${WHISPER_CPP_DIR}/ggml/include"
)

target_compile_options(dted_whisper PRIVATE -O3)

find_library(log-lib log)

target_link_libraries(dted_whisper PRIVATE
    whisper
    ${log-lib}
)
