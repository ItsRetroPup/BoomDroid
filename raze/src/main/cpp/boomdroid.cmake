# boomdroid.cmake: BoomDroid's additions to Raze's own build.
#
# The Raze twin of uzdoom/src/main/cpp/boomdroid.cmake; read that one first, it explains each
# idea in more detail. The raze module's Gradle file points CMake straight at Raze's
# CMakeLists.txt and passes
#   -DCMAKE_PROJECT_Raze_INCLUDE=<this file>
# so CMake runs this file right after Raze's `project(Raze)` line. We never edit Raze's files.
#
# What's done here, in order:
#   1. Point Raze at the build-machine tools from host-build.cmake.
#   2. Choose features: OpenGL ES renderer, no Vulkan, OpenAL linked in.
#   3. Add SDL2, OpenAL Soft, the sound file readers, the vpx stand-in, and ZMusic.
#   4. Skip Raze's own copy of miniz (ZMusic brings the same one).
#   5. Turn Raze's program into a shared library, which is what Android apps load.
#   6. After everything is defined: Android-specific fixes on the finished target.

set(BOOMDROID_CPP ${CMAKE_CURRENT_LIST_DIR})
get_filename_component(BOOMDROID_ROOT ${BOOMDROID_CPP}/../../../.. ABSOLUTE)
set(THIRD_PARTY ${BOOMDROID_ROOT}/third_party)
# The files we share with the UZDoom port: the GLib and libvpx stand-ins, the sound readers.
set(SHARED_CPP ${BOOMDROID_ROOT}/uzdoom/src/main/cpp)

# --- 1. Build-machine tools ----------------------------------------------------------------
if(NOT BOOMDROID_HOST_DIR)
    message(FATAL_ERROR "BOOMDROID_HOST_DIR is not set (it comes from raze/build.gradle.kts)")
endif()
if(NOT EXISTS ${BOOMDROID_HOST_DIR}/ImportExecutables.cmake)
    execute_process(COMMAND ${CMAKE_COMMAND}
        -DRAZE_DIR=${CMAKE_SOURCE_DIR}
        -DHOST_DIR=${BOOMDROID_HOST_DIR}
        -DNINJA=${CMAKE_MAKE_PROGRAM}
        -DSDL_INCLUDE_DIR=${THIRD_PARTY}/SDL/include
        -DSHARED_CPP=${SHARED_CPP}
        -P ${BOOMDROID_CPP}/host-build.cmake
        RESULT_VARIABLE result)
    if(NOT result EQUAL 0)
        message(FATAL_ERROR "Building Raze's host tools failed")
    endif()
endif()
set(FORCE_CROSSCOMPILE ON CACHE BOOL "" FORCE)
set(IMPORT_EXECUTABLES ${BOOMDROID_HOST_DIR}/ImportExecutables.cmake CACHE FILEPATH "" FORCE)

# pkg-config must not find the build machine's libraries. The one thing it should find is
# GLib, for ZMusic's MIDI synth (FluidSynth): our header-only stand-in (see glib-stub/).
set(ENV{PKG_CONFIG_LIBDIR} ${CMAKE_BINARY_DIR}/no-pkgconfig)
set(ENV{PKG_CONFIG_PATH} "")
file(WRITE ${CMAKE_BINARY_DIR}/no-pkgconfig/glib-2.0.pc
"Name: glib-2.0
Description: BoomDroid's POSIX stand-in for GLib (threads, locks, atomics)
Version: 2.56.0
Cflags: -I${SHARED_CPP}/glib-stub/include
Libs:
")

# --- 2. Features -----------------------------------------------------------------------------
set(HAVE_VULKAN OFF CACHE BOOL "" FORCE)   # OpenGL ES only, like UZDoom
set(HAVE_GLES2 ON CACHE BOOL "" FORCE)
set(DYN_OPENAL OFF CACHE BOOL "" FORCE)    # link OpenAL in, rather than loading it at run time
set(NO_GTK ON CACHE BOOL "" FORCE)         # GTK makes PC pop-up windows; Android has none
# The default renderer: 2 = OpenGL ES.
add_compile_definitions(VID_BACKEND=2)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# --- 3. Libraries ----------------------------------------------------------------------------
# SDL2, built exactly like the other two modules build it, so one libSDL2.so in the APK
# serves all three engines (app/build.gradle.kts keeps the first copy).
set(SDL_SHARED ON CACHE BOOL "" FORCE)
set(SDL_STATIC OFF CACHE BOOL "" FORCE)
set(SDL_TEST OFF CACHE BOOL "" FORCE)
add_subdirectory(${THIRD_PARTY}/SDL ${CMAKE_BINARY_DIR}/SDL)
# Raze writes #include <SDL2/SDL.h>; a link named SDL2 makes that spelling work.
file(MAKE_DIRECTORY ${CMAKE_BINARY_DIR}/sdl-include)
if(NOT EXISTS ${CMAKE_BINARY_DIR}/sdl-include/SDL2)
    file(CREATE_LINK ${THIRD_PARTY}/SDL/include ${CMAKE_BINARY_DIR}/sdl-include/SDL2 SYMBOLIC)
endif()
set(SDL2_INCLUDE_DIR ${CMAKE_BINARY_DIR}/sdl-include CACHE PATH "" FORCE)
set(SDL2_LIBRARY SDL2 CACHE STRING "" FORCE)

# OpenAL Soft for sound effects, static, inside libraze.so. Same settings as UZDoom's.
set(LIBTYPE STATIC)
foreach(option ALSOFT_UTILS ALSOFT_EXAMPLES ALSOFT_TESTS ALSOFT_INSTALL ALSOFT_INSTALL_CONFIG
        ALSOFT_INSTALL_HRTF_DATA ALSOFT_INSTALL_AMBDEC_PRESETS ALSOFT_INSTALL_EXAMPLES
        ALSOFT_INSTALL_UTILS ALSOFT_UPDATE_BUILD_VERSION ALSOFT_ENABLE_MODULES ALSOFT_EAX
        ALSOFT_BACKEND_OBOE)
    set(${option} OFF CACHE BOOL "" FORCE)
endforeach()
if(ANDROID)
    set(ALSOFT_REQUIRE_OPENSL ON CACHE BOOL "" FORCE)
endif()
add_subdirectory(${THIRD_PARTY}/openal-soft ${CMAKE_BINARY_DIR}/openal-soft EXCLUDE_FROM_ALL)
set(OPENAL_INCLUDE_DIR ${THIRD_PARTY}/openal-soft/include/AL CACHE PATH "" FORCE)
set(OPENAL_LIBRARY OpenAL CACHE STRING "" FORCE)

# Sound file readers (WAV, OGG, FLAC, Opus, MP3): mods and some game versions use them.
include(${SHARED_CPP}/audio-codecs.cmake)

# The libvpx stand-in (see uzdoom/src/main/cpp/vpx-stub/vpx_stub.c for why).
add_library(vpx STATIC ${SHARED_CPP}/vpx-stub/vpx_stub.c)
target_include_directories(vpx PUBLIC ${SHARED_CPP}/vpx-stub/include)
set(VPX_INCLUDE_DIR ${SHARED_CPP}/vpx-stub/include CACHE PATH "" FORCE)
set(VPX_LIBRARIES vpx CACHE STRING "" FORCE)

# ZMusic plays music (MIDI, tracker modules, CD audio files). UZDoom keeps its own copy inside
# its source tree, but Raze expects one installed on the computer. So we build UZDoom's copy
# here and answer Raze's find_package(ZMusic) with it. One copy of the code in the repo, and a
# version we already know works on Android. (Raze 1.11 was written for a slightly older
# ZMusic; every function it calls is still there.)
set(ZMUSIC_DIR ${THIRD_PARTY}/UZDoom/libraries/ZMusic)
set(BUILD_SHARED_LIBS OFF)   # a static library, linked into libraze.so
add_subdirectory(${ZMUSIC_DIR} ${CMAKE_BINARY_DIR}/zmusic EXCLUDE_FROM_ALL)
unset(BUILD_SHARED_LIBS)
set(ZMUSIC_INCLUDE_DIR ${ZMUSIC_DIR}/include CACHE PATH "" FORCE)
set(ZMUSIC_LIBRARIES zmusic CACHE STRING "" FORCE)

# --- 4. One miniz, not two -------------------------------------------------------------------
# miniz is a small zip library. ZMusic (above) brings a copy, and Raze adds its own, the same
# version (11.0.2), later with add_subdirectory(libraries/miniz). Two libraries both called
# "miniz" is an error in CMake, so we skip Raze's: both halves then share ZMusic's.
#
# How? Like add_executable below, we replace a command. A *macro* (not a function), because a
# function would give the folder its own variable scope, and some of Raze's folders hand
# settings back to the caller with PARENT_SCOPE. The real command is kept as _add_subdirectory.
macro(add_subdirectory)
    if("${ARGV0}" STREQUAL "libraries/miniz" AND TARGET miniz)
        message(STATUS "BoomDroid: Raze uses ZMusic's copy of miniz")
    else()
        _add_subdirectory(${ARGV})
    endif()
endmacro()

# --- 4b. No libpthread on Android -----------------------------------------------------------
# Raze's Discord status library asks to link "pthread" (the threads library) by name. On Linux
# that's a real file, libpthread.so. On Android, threads are part of the main C library, and
# there's no libpthread to find, so linking failed. A CMake *target* with the same name wins
# over a file name, so an empty "INTERFACE" target called pthread makes the request link nothing.
if(ANDROID)
    add_library(pthread INTERFACE)
endif()

# --- 5. A library, not a program -------------------------------------------------------------
# SDLActivity loads libraze.so and calls its SDL_main (Raze's main()). The game target is "raze".
function(add_executable name)
    if(name STREQUAL "raze")
        set(sources ${ARGN})
        list(REMOVE_ITEM sources WIN32 MACOSX_BUNDLE)
        # Our own controller code in place of Raze's (why: see the top of sdl_joystick.cpp).
        list(TRANSFORM sources REPLACE "^common/platform/posix/sdl/i_joystick\\.cpp$"
            "${BOOMDROID_CPP}/sdl_joystick.cpp")
        if(NOT "${BOOMDROID_CPP}/sdl_joystick.cpp" IN_LIST sources)
            message(FATAL_ERROR "BoomDroid: Raze's i_joystick.cpp wasn't in the source list")
        endif()
        add_library(${name} SHARED ${sources})
    else()
        _add_executable(${ARGV})
    endif()
endfunction()

# --- 6. Finishing touches --------------------------------------------------------------------
function(boomdroid_finish_raze)
    # ZWidget (Raze's small windowing toolkit, for its start-up window) includes <SDL2/SDL.h>
    # but never asks CMake for SDL: on a Linux PC the header is simply installed. Give it our
    # SDL headers (both spellings, see section 3). PRIVATE: only zwidget's own files need them.
    target_include_directories(zwidget PRIVATE ${CMAKE_BINARY_DIR}/sdl-include ${THIRD_PARTY}/SDL/include)
    # Our fixes for running Linux code in an Android app (explained in the file).
    target_sources(raze PRIVATE ${BOOMDROID_CPP}/boomdroid_raze.c)
    set_source_files_properties(${BOOMDROID_CPP}/boomdroid_raze.c TARGET_DIRECTORY raze
        PROPERTIES SKIP_PRECOMPILE_HEADERS ON)
    # Lets BoomDroid ask whether the console is open. Shared with UZDoom (same console code);
    # explained at the top of the file.
    target_sources(raze PRIVATE ${SHARED_CPP}/boomdroid_console.cpp)
    set_source_files_properties(${SHARED_CPP}/boomdroid_console.cpp TARGET_DIRECTORY raze
        PROPERTIES SKIP_PRECOMPILE_HEADERS ON)
    # Pauses OpenAL's sound stream while the game is in the background, so Android can let the
    # device sleep with the lid closed. Shared with UZDoom; explained at the top of the file.
    # Kills, secrets and time for the bottom screen and pause menu (milestone S1).
    target_sources(raze PRIVATE ${SHARED_CPP}/boomdroid_stats_raze.cpp)
    set_source_files_properties(${SHARED_CPP}/boomdroid_stats_raze.cpp TARGET_DIRECTORY raze
        PROPERTIES SKIP_PRECOMPILE_HEADERS ON)
    target_sources(raze PRIVATE ${SHARED_CPP}/boomdroid_audio.cpp)
    set_source_files_properties(${SHARED_CPP}/boomdroid_audio.cpp TARGET_DIRECTORY raze
        PROPERTIES SKIP_PRECOMPILE_HEADERS ON
        INCLUDE_DIRECTORIES ${THIRD_PARTY}/openal-soft/include)
    target_link_options(raze PRIVATE "-Wl,--wrap=seteuid")
    if(ANDROID)
        # OpenMP copied into libraze.so (libomp.so isn't in the APK; see the UZDoom notes).
        target_link_options(raze PRIVATE -static-openmp)
    endif()
    # Android's logging library, for crash messages in logcat. Raze's file uses the older
    # form without PRIVATE for this target, so we must too.
    target_link_libraries(raze log)
endfunction()
cmake_language(DEFER DIRECTORY ${CMAKE_SOURCE_DIR} CALL boomdroid_finish_raze)
