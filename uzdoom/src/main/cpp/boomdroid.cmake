# boomdroid.cmake: BoomDroid's additions to UZDoom's own build.
#
# The uzdoom module's Gradle file points CMake straight at UZDoom's CMakeLists.txt, and passes
#   -DCMAKE_PROJECT_UZDoom_INCLUDE=<this file>
# CMake then runs this file right after UZDoom's `project(UZDoom)` line, before the rest of
# UZDoom's build. That's our one chance to set options and add libraries, and we never have
# to edit UZDoom's files. (Same idea as the --wrap trick: change behaviour from the outside.)
#
# What's done here, in order:
#   1. Point UZDoom at the build-machine tools from host-build.cmake.
#   2. Choose features: OpenGL ES renderer, no Vulkan, OpenAL linked in.
#   3. Add SDL2 (shared, the same library the game screen loads), OpenAL Soft, the sound file
#      readers (audio-codecs.cmake) and the vpx stand-in.
#   4. Turn UZDoom's program into a shared library, which is what Android apps load.
#   5. After everything is defined: Android-specific fixes on the finished target.

set(BOOMDROID_CPP ${CMAKE_CURRENT_LIST_DIR})
get_filename_component(BOOMDROID_ROOT ${BOOMDROID_CPP}/../../../.. ABSOLUTE)
set(THIRD_PARTY ${BOOMDROID_ROOT}/third_party)

# --- 1. Build-machine tools ----------------------------------------------------------------
# BOOMDROID_HOST_DIR comes from Gradle. Gradle's buildUzdoomHost task fills it before this
# build; if it's empty anyway (say, Android Studio set up the project before building it),
# build the tools now.
if(NOT BOOMDROID_HOST_DIR)
    message(FATAL_ERROR "BOOMDROID_HOST_DIR is not set (it comes from uzdoom/build.gradle.kts)")
endif()
if(NOT EXISTS ${BOOMDROID_HOST_DIR}/ImportExecutables.cmake)
    execute_process(COMMAND ${CMAKE_COMMAND}
        -DUZDOOM_DIR=${CMAKE_SOURCE_DIR}
        -DHOST_DIR=${BOOMDROID_HOST_DIR}
        -DNINJA=${CMAKE_MAKE_PROGRAM}
        -DSDL_INCLUDE_DIR=${THIRD_PARTY}/SDL/include
        -DVPX_INCLUDE_DIR=${BOOMDROID_CPP}/vpx-stub/include
        -P ${BOOMDROID_CPP}/host-build.cmake
        RESULT_VARIABLE result)
    if(NOT result EQUAL 0)
        message(FATAL_ERROR "Building UZDoom's host tools failed")
    endif()
endif()
set(FORCE_CROSSCOMPILE ON CACHE BOOL "" FORCE)
set(IMPORT_EXECUTABLES ${BOOMDROID_HOST_DIR}/ImportExecutables.cmake CACHE FILEPATH "" FORCE)

# pkg-config would find the BUILD machine's libraries (like D-Bus) and try to use them in
# an Android build. Point it at an empty folder so it finds nothing.
#
# The one thing it should find there is GLib, which the MIDI synth (FluidSynth) asks for with
# pkg_search_module(GLIB REQUIRED glib-2.0). We answer with a description file (.pc) for our
# small stand-in in glib-stub/ (see glib-stub/include/glib.h). It only adds an include folder;
# there's no library to link, because the stand-in is all in the header.
set(ENV{PKG_CONFIG_LIBDIR} ${CMAKE_BINARY_DIR}/no-pkgconfig)
set(ENV{PKG_CONFIG_PATH} "")
file(WRITE ${CMAKE_BINARY_DIR}/no-pkgconfig/glib-2.0.pc
"Name: glib-2.0
Description: BoomDroid's POSIX stand-in for GLib (threads, locks, atomics)
Version: 2.56.0
Cflags: -I${BOOMDROID_CPP}/glib-stub/include
Libs:
")

# --- 2. Features -----------------------------------------------------------------------------
set(HAVE_VULKAN OFF CACHE BOOL "" FORCE)   # handheld GPUs do have Vulkan, but GLES is simpler to start with
set(HAVE_GLES2 ON CACHE BOOL "" FORCE)     # the OpenGL ES renderer, which every Android GPU supports
set(DYN_OPENAL OFF CACHE BOOL "" FORCE)    # link OpenAL in, rather than loading it at run time
# The default renderer: 2 = OpenGL ES (0 is desktop OpenGL, 1 Vulkan). Players can still
# change it in UZDoom's menu, though only OpenGL ES works on Android.
add_compile_definitions(VID_BACKEND=2)
# All code goes into shared libraries, which needs "position independent" machine code.
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# --- 3. Libraries ----------------------------------------------------------------------------
# SDL2: built as a shared library with the same settings as the app module's build, so the
# libSDL2.so in the APK works for both Chocolate Doom and UZDoom (see app/build.gradle.kts,
# jniLibs.pickFirsts).
set(SDL_SHARED ON CACHE BOOL "" FORCE)
set(SDL_STATIC OFF CACHE BOOL "" FORCE)
set(SDL_TEST OFF CACHE BOOL "" FORCE)
add_subdirectory(${THIRD_PARTY}/SDL ${CMAKE_BINARY_DIR}/SDL)
# UZDoom writes #include <SDL2/SDL.h>, but SDL's own folder is just include/SDL.h. A folder
# with a link named SDL2 pointing at SDL's include folder makes both spellings work.
file(MAKE_DIRECTORY ${CMAKE_BINARY_DIR}/sdl-include)
if(NOT EXISTS ${CMAKE_BINARY_DIR}/sdl-include/SDL2)
    file(CREATE_LINK ${THIRD_PARTY}/SDL/include ${CMAKE_BINARY_DIR}/sdl-include/SDL2 SYMBOLIC)
endif()
# Setting these "cache variables" answers UZDoom's find_package(SDL2) in advance. Code that
# writes <SDL.h> still finds it: linking the SDL2 target adds SDL's own include folder.
set(SDL2_INCLUDE_DIR ${CMAKE_BINARY_DIR}/sdl-include CACHE PATH "" FORCE)
set(SDL2_LIBRARY SDL2 CACHE STRING "" FORCE)

# OpenAL Soft: plays UZDoom's sound effects, through Android's OpenSL ES audio system.
# Built as a static library, so it ends up inside libuzdoom.so (one less file to load).
set(LIBTYPE STATIC)
set(ALSOFT_UTILS OFF CACHE BOOL "" FORCE)
set(ALSOFT_EXAMPLES OFF CACHE BOOL "" FORCE)
set(ALSOFT_TESTS OFF CACHE BOOL "" FORCE)
set(ALSOFT_INSTALL OFF CACHE BOOL "" FORCE)
set(ALSOFT_INSTALL_CONFIG OFF CACHE BOOL "" FORCE)
set(ALSOFT_INSTALL_HRTF_DATA OFF CACHE BOOL "" FORCE)
set(ALSOFT_INSTALL_AMBDEC_PRESETS OFF CACHE BOOL "" FORCE)
set(ALSOFT_INSTALL_EXAMPLES OFF CACHE BOOL "" FORCE)
set(ALSOFT_INSTALL_UTILS OFF CACHE BOOL "" FORCE)
set(ALSOFT_UPDATE_BUILD_VERSION OFF CACHE BOOL "" FORCE)
set(ALSOFT_ENABLE_MODULES OFF CACHE BOOL "" FORCE)
set(ALSOFT_EAX OFF CACHE BOOL "" FORCE)
set(ALSOFT_BACKEND_OBOE OFF CACHE BOOL "" FORCE)
if(ANDROID)
    set(ALSOFT_REQUIRE_OPENSL ON CACHE BOOL "" FORCE)  # stop the build if Android's audio isn't found
endif()
add_subdirectory(${THIRD_PARTY}/openal-soft ${CMAKE_BINARY_DIR}/openal-soft EXCLUDE_FROM_ALL)
# Answer UZDoom's find_package(OpenAL). UZDoom includes "al.h", so point at the AL folder.
set(OPENAL_INCLUDE_DIR ${THIRD_PARTY}/openal-soft/include/AL CACHE PATH "" FORCE)
set(OPENAL_LIBRARY OpenAL CACHE STRING "" FORCE)

# Sound file readers (WAV, OGG, FLAC, Opus, MP3) for mods' sounds and music; see that file.
include(${BOOMDROID_CPP}/audio-codecs.cmake)

# The libvpx stand-in (see vpx-stub/vpx_stub.c for why).
add_library(vpx STATIC ${BOOMDROID_CPP}/vpx-stub/vpx_stub.c)
target_include_directories(vpx PUBLIC ${BOOMDROID_CPP}/vpx-stub/include)
set(VPX_INCLUDE_DIR ${BOOMDROID_CPP}/vpx-stub/include CACHE PATH "" FORCE)
set(VPX_LIBRARIES vpx CACHE STRING "" FORCE)

# --- 4. A library, not a program -------------------------------------------------------------
# On a PC, UZDoom is a program (add_executable). An Android app can't start programs; its
# Java/Kotlin code loads shared libraries (.so files) and calls into them. SDLActivity loads
# libuzdoom.so and calls its SDL_main, which SDL's headers make out of UZDoom's main().
#
# CMake lets us *replace a command*: after this function is defined, every add_executable()
# in UZDoom's build calls ours. Ours turns the game target "zdoom" into a shared library and
# passes everything else to the real command, which CMake keeps as _add_executable.
function(add_executable name)
    if(name STREQUAL "zdoom")
        set(sources ${ARGN})
        list(REMOVE_ITEM sources WIN32 MACOSX_BUNDLE)  # program-only keywords
        add_library(${name} SHARED ${sources})
    else()
        _add_executable(${ARGV})
    endif()
endfunction()

# --- 5. Finishing touches --------------------------------------------------------------------
# cmake_language(DEFER ...) runs a function at the very end of the configure step, once
# UZDoom's build has created the zdoom target.
function(boomdroid_finish_uzdoom)
    # Our fixes for running Linux code in an Android app (explained in the file).
    target_sources(zdoom PRIVATE ${BOOMDROID_CPP}/boomdroid_uzdoom.c)
    # UZDoom speeds up its build with a "precompiled header" of C++ headers. Our file is C,
    # which can't use it, so leave it out (UZDoom does the same for its own C files).
    set_source_files_properties(${BOOMDROID_CPP}/boomdroid_uzdoom.c TARGET_DIRECTORY zdoom
        PROPERTIES SKIP_PRECOMPILE_HEADERS ON)
    # Lets BoomDroid ask whether the console is open (explained in the file). C++, because the
    # engine's ConsoleState variable has C++ linkage. No precompiled header: it needs none.
    target_sources(zdoom PRIVATE ${BOOMDROID_CPP}/boomdroid_console.cpp)
    set_source_files_properties(${BOOMDROID_CPP}/boomdroid_console.cpp TARGET_DIRECTORY zdoom
        PROPERTIES SKIP_PRECOMPILE_HEADERS ON)
    # Pauses OpenAL's sound stream while the game is in the background, so Android can let the
    # device sleep with the lid closed (explained in the file). Shared with Raze.
    # Kills, items, secrets and time for the bottom screen and pause menu (milestone S1).
    target_sources(zdoom PRIVATE ${BOOMDROID_CPP}/boomdroid_stats.cpp)
    set_source_files_properties(${BOOMDROID_CPP}/boomdroid_stats.cpp TARGET_DIRECTORY zdoom
        PROPERTIES SKIP_PRECOMPILE_HEADERS ON)
    target_sources(zdoom PRIVATE ${BOOMDROID_CPP}/boomdroid_audio.cpp)
    set_source_files_properties(${BOOMDROID_CPP}/boomdroid_audio.cpp TARGET_DIRECTORY zdoom
        PROPERTIES SKIP_PRECOMPILE_HEADERS ON
        INCLUDE_DIRECTORIES ${THIRD_PARTY}/openal-soft/include)
    target_link_options(zdoom PRIVATE "-Wl,--wrap=seteuid")
    # UZDoom finds OpenMP (a library that spreads loops over several CPU cores) and uses it.
    # The NDK links OpenMP as a separate libomp.so by default, and that file isn't in the APK,
    # so the game failed to start. -static-openmp copies OpenMP into libuzdoom.so instead.
    if(ANDROID)
        target_link_options(zdoom PRIVATE -static-openmp)
    endif()
    # Read boomdroid_compat.h before every source file (Linux functions Android 8 lacks).
    # "SHELL:" keeps "-include <file>" together as one option with two parts.
    target_compile_options(zdoom PRIVATE "SHELL:-include ${BOOMDROID_CPP}/boomdroid_compat.h")
    # Android's logging library (for crash messages in logcat).
    # (UZDoom's own file uses the older form without PRIVATE for this target, and CMake
    # doesn't allow mixing the two forms on one target.)
    target_link_libraries(zdoom log)
endfunction()
cmake_language(DEFER DIRECTORY ${CMAKE_SOURCE_DIR} CALL boomdroid_finish_uzdoom)
