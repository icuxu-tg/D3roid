cmake_minimum_required(VERSION 3.22)

project(D3roid C CXX)

if(NOT ANDROID)
    message(FATAL_ERROR "D3roid is an Android-only native build. Configure with the NDK toolchain (see app/build.gradle).")
endif()

message(STATUS "D3roid native build: ${CMAKE_ANDROID_ARCH_ABI}, API ${CMAKE_ANDROID_API}")

set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# Android 15+ requires 16 KiB page compatible shared libraries.
add_link_options("-Wl,-z,max-page-size=16384")

# ---------------------------------------------------------------------------
# SDL2 (windowing, GL/GLES context, audio, input, Android Java glue)
# ---------------------------------------------------------------------------
set(SDL_SHARED ON  CACHE BOOL "" FORCE)
set(SDL_STATIC OFF CACHE BOOL "" FORCE)
set(SDL_TEST   OFF CACHE BOOL "" FORCE)
set(SDL_TESTS  OFF CACHE BOOL "" FORCE)
set(SDL_INSTALL OFF CACHE BOOL "" FORCE)
add_subdirectory(external/SDL2 EXCLUDE_FROM_ALL)

# ---------------------------------------------------------------------------
# OpenAL-Soft (OpenSL ES backend on Android)
# ---------------------------------------------------------------------------
set(LIBTYPE SHARED CACHE STRING "" FORCE)
set(ALSOFT_UTILS               OFF CACHE BOOL "" FORCE)
set(ALSOFT_EXAMPLES            OFF CACHE BOOL "" FORCE)
set(ALSOFT_TESTS               OFF CACHE BOOL "" FORCE)
set(ALSOFT_INSTALL             OFF CACHE BOOL "" FORCE)
set(ALSOFT_UPDATE_BUILD_VERSION OFF CACHE BOOL "" FORCE)
set(ALSOFT_EMBED_HRTF_DATA     ON  CACHE BOOL "" FORCE)
set(ALSOFT_BACKEND_OPENSL      ON  CACHE BOOL "" FORCE)
add_subdirectory(external/openal-soft EXCLUDE_FROM_ALL)

# ---------------------------------------------------------------------------
# Engine
#
# Stage 2 scaffold: libdhewm3.so only contains the JNI bridge and a stub
# SDL_main so the APK is installable and the Java <-> native contract can be
# verified end to end. Stage 3 replaces this source list with the real id Tech
# 4 core (neo/), the base/d3xp game libraries and the GLES3 renderer.
# ---------------------------------------------------------------------------
add_library(dhewm3 SHARED
    app/src/main/cpp/d3roid_stub.cpp
)

target_include_directories(dhewm3 PRIVATE external/SDL2/include)
target_link_libraries(dhewm3 PRIVATE SDL2::SDL2 OpenAL log android)
target_compile_options(dhewm3 PRIVATE -Wall -Wextra -Wno-unused-parameter)
set_target_properties(dhewm3 PROPERTIES OUTPUT_NAME dhewm3)

# Game code shared libraries (wired up in stage 3 - keep the expected names).
# add_library(base SHARED ${src_game})
# add_library(d3xp SHARED ${src_d3xp})
