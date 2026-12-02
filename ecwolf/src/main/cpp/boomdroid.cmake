# boomdroid.cmake: BoomDroid's additions to ECWolf's own build.
#
# The ECWolf twin of raze/src/main/cpp/boomdroid.cmake. The ecwolf module's Gradle file points
# CMake straight at ECWolf's CMakeLists.txt and passes
#   -DCMAKE_PROJECT_ECWolf_INCLUDE=<this file>
# so CMake runs this file right after ECWolf's `project(ECWolf)` line. We never edit ECWolf's files.
#
# ECWolf already knows how to build for Android: it makes libecwolf.so instead of a program.
# But its Android version was a whole app of its own, with its own launcher, touch controls and
# JNI glue (the bridge between Java and C) made for a different front end. We only want the
# engine. So, in order:
#   1. Point ECWolf at the build-machine tool (zipdir) from host-build.cmake.
#   2. Add SDL2, SDL_mixer and SDL_net: the same copies, built the same way, as the app module.
#   3. Answer ECWolf's search for SDL with those (so it doesn't build its own older copies).
#   4. Skip ECWolf's Android extras (its launcher, touch controls and their helper libraries).
#   5. Swap its Android glue for ours, boomdroid_ecwolf.cpp.

set(BOOMDROID_CPP ${CMAKE_CURRENT_LIST_DIR})
get_filename_component(BOOMDROID_ROOT ${BOOMDROID_CPP}/../../../.. ABSOLUTE)
set(THIRD_PARTY ${BOOMDROID_ROOT}/third_party)

# --- 1. Build-machine tool -------------------------------------------------------------------
# ECWolf has cross-compiling built in: when CMake builds for another machine (Android), ECWolf
# reads IMPORT_EXECUTABLES to find the zipdir that was built for this computer.
if(NOT BOOMDROID_HOST_DIR)
    message(FATAL_ERROR "BOOMDROID_HOST_DIR is not set (it comes from ecwolf/build.gradle.kts)")
endif()
if(NOT EXISTS ${BOOMDROID_HOST_DIR}/ImportExecutables.cmake)
    execute_process(COMMAND ${CMAKE_COMMAND}
        -DECWOLF_DIR=${CMAKE_SOURCE_DIR}
        -DHOST_DIR=${BOOMDROID_HOST_DIR}
        -DNINJA=${CMAKE_MAKE_PROGRAM}
        -P ${BOOMDROID_CPP}/host-build.cmake
        RESULT_VARIABLE result)
    if(NOT result EQUAL 0)
        message(FATAL_ERROR "Building ECWolf's host tool failed")
    endif()
endif()
set(FORCE_CROSSCOMPILE ON CACHE BOOL "" FORCE)
set(IMPORT_EXECUTABLES ${BOOMDROID_HOST_DIR}/ImportExecutables.cmake CACHE FILEPATH "" FORCE)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# --- 2. SDL2, SDL_mixer, SDL_net -------------------------------------------------------------
# Exactly the settings app/src/main/cpp/CMakeLists.txt uses, so the libSDL2*.so files this module
# makes are the same as the app's, and the APK keeps one copy of each (see app/build.gradle.kts).
set(SDL_SHARED ON CACHE BOOL "" FORCE)
set(SDL_STATIC OFF CACHE BOOL "" FORCE)
set(SDL_TEST OFF CACHE BOOL "" FORCE)
add_subdirectory(${THIRD_PARTY}/SDL ${CMAKE_BINARY_DIR}/SDL)

set(SDL2MIXER_VENDORED OFF CACHE BOOL "" FORCE)
set(SDL2MIXER_SAMPLES OFF CACHE BOOL "" FORCE)
set(SDL2MIXER_INSTALL OFF CACHE BOOL "" FORCE)
set(SDL2MIXER_OPUS OFF CACHE BOOL "" FORCE)
set(SDL2MIXER_MOD OFF CACHE BOOL "" FORCE)
set(SDL2MIXER_MIDI OFF CACHE BOOL "" FORCE)
set(SDL2MIXER_WAVPACK OFF CACHE BOOL "" FORCE)
set(SDL2MIXER_GME OFF CACHE BOOL "" FORCE)
add_subdirectory(${THIRD_PARTY}/SDL_mixer ${CMAKE_BINARY_DIR}/SDL_mixer)

set(SDL2NET_SAMPLES OFF CACHE BOOL "" FORCE)
set(SDL2NET_INSTALL OFF CACHE BOOL "" FORCE)
add_subdirectory(${THIRD_PARTY}/SDL_net ${CMAKE_BINARY_DIR}/SDL_net)

# --- 3. Answer ECWolf's SDL search ------------------------------------------------------------
# ECWolf links to the names SDL2::SDL2, SDL2_mixer::SDL2_mixer and SDL2_net::SDL2_net. Make sure
# those names point at the libraries above. (An ALIAS is just a second name for a target.)
foreach(lib SDL2 SDL2_mixer SDL2_net)
    if(NOT TARGET ${lib}::${lib})
        add_library(${lib}::${lib} ALIAS ${lib})
    endif()
endforeach()
# LocateSDL2.cmake (ECWolf's SDL search) first looks for installed copies, then falls back to
# building the copies in its deps/ folder. Filling in its answers ahead of time (a library name
# and a header folder for each) makes it take ours and skip both.
set(SDL2_LIBRARIES SDL2 CACHE STRING "" FORCE)
set(SDL2_INCLUDE_DIRS ${THIRD_PARTY}/SDL/include CACHE PATH "" FORCE)
set(SDL2_mixer_LIBRARIES SDL2_mixer CACHE STRING "" FORCE)
set(SDL2_mixer_INCLUDE_DIRS ${THIRD_PARTY}/SDL_mixer/include CACHE PATH "" FORCE)
set(SDL2_net_LIBRARIES SDL2_net CACHE STRING "" FORCE)
set(SDL2_net_INCLUDE_DIRS ${THIRD_PARTY}/SDL_net CACHE PATH "" FORCE)

# --- 4. Skip ECWolf's Android extras ----------------------------------------------------------
# On Android, ECWolf's top CMakeLists.txt adds five folders from android-libs/ (its launcher,
# touch controls, and the libraries they use). BoomDroid has its own of each. A *macro* (not a
# function) replaces add_subdirectory, so folders that pass settings back up with PARENT_SCOPE
# still work; the real command stays available as _add_subdirectory.
macro(add_subdirectory)
    if("${ARGV0}" MATCHES "^android-libs/")
        message(STATUS "BoomDroid: skipping ECWolf's ${ARGV0}")
    else()
        _add_subdirectory(${ARGV})
    endif()
endmacro()
# The game still asks to link "touchcontrols" by name. An empty INTERFACE target with that name
# makes the request link nothing (the same trick the raze module uses for "pthread").
add_library(touchcontrols INTERFACE)

# --- 5. Our Android glue -----------------------------------------------------------------------
# ECWolf's src/CMakeLists.txt adds three Android files to the game. They talk to ECWolf's own
# Java app, which isn't there. We drop them, and add boomdroid_ecwolf.cpp, which gives SDL the
# SDL_main() it calls and quietly stands in for the things those files used to provide.
function(target_sources target)
    set(args ${ARGN})
    if(target STREQUAL "engine")
        list(TRANSFORM args REPLACE "^android/android-jni\\.cpp$" "${BOOMDROID_CPP}/boomdroid_ecwolf.cpp")
        list(FILTER args EXCLUDE REGEX "^android/")
    endif()
    _target_sources(${target} ${args})
endfunction()
