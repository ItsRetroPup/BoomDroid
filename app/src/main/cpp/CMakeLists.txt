# CMakeLists.txt: the recipe for the C side of BoomDroid.
#
# Gradle runs CMake once per CPU type (ABI) we ship. CMake then compiles the C code
# into shared libraries (.so files) that Gradle packs into the APK under lib/<abi>/.
#
# What gets built (and loaded by EngineActivity, in this order):
#   libSDL2.so           window, input, sound, threads: the layer between C and Android
#   libSDL2_mixer.so     mixes sound effects and music for SDL
#   libSDL2_net.so       networking for SDL (Chocolate Doom needs it for multiplayer)
#   libchocolate-doom.so the Chocolate Doom engine itself
#   libcrispy-doom.so    the Crispy Doom engine (only one engine is ever loaded at a time)

cmake_minimum_required(VERSION 3.22.1)
project(BoomDroidNative C)

# This folder is app/src/main/cpp, so the repo root is four levels up.
set(BOOMDROID_ROOT ${CMAKE_CURRENT_SOURCE_DIR}/../../../..)
set(THIRD_PARTY ${BOOMDROID_ROOT}/third_party)

# Static helper libraries get copied into .so files, so they must be compiled as
# "position independent code" (code that works wherever in memory it is loaded).
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# --- SDL2 -------------------------------------------------------------------
# We only want the shared library libSDL2.so: no static copy, no test programs.
set(SDL_SHARED ON CACHE BOOL "" FORCE)
set(SDL_STATIC OFF CACHE BOOL "" FORCE)
set(SDL_TEST OFF CACHE BOOL "" FORCE)
# add_subdirectory runs SDL's own CMakeLists.txt as part of our build.
# The second argument says where to put SDL's build files.
add_subdirectory(${THIRD_PARTY}/SDL ${CMAKE_BINARY_DIR}/SDL)

# --- SDL_mixer --------------------------------------------------------------
# SDL_mixer can play many music formats. Each format is extra code, and some need
# extra libraries we don't have. Chocolate Doom plays Doom's music with its own
# OPL (AdLib) synthesizer and only uses SDL_mixer to mix the sound, so we keep just the
# formats that are built in (WAV, Ogg via stb_vorbis, FLAC via dr_flac, MP3 via minimp3)
# for optional music packs, and switch the rest off.
set(SDL2MIXER_VENDORED OFF CACHE BOOL "" FORCE)
set(SDL2MIXER_SAMPLES OFF CACHE BOOL "" FORCE)
set(SDL2MIXER_INSTALL OFF CACHE BOOL "" FORCE)
set(SDL2MIXER_OPUS OFF CACHE BOOL "" FORCE)      # would need libopus
set(SDL2MIXER_MOD OFF CACHE BOOL "" FORCE)       # would need libxmp
set(SDL2MIXER_MIDI OFF CACHE BOOL "" FORCE)      # MIDI needs instrument files we don't ship
set(SDL2MIXER_WAVPACK OFF CACHE BOOL "" FORCE)   # would need libwavpack
set(SDL2MIXER_GME OFF CACHE BOOL "" FORCE)       # would need game-music-emu
add_subdirectory(${THIRD_PARTY}/SDL_mixer ${CMAKE_BINARY_DIR}/SDL_mixer)

# --- SDL_net ----------------------------------------------------------------
set(SDL2NET_SAMPLES OFF CACHE BOOL "" FORCE)
set(SDL2NET_INSTALL OFF CACHE BOOL "" FORCE)
add_subdirectory(${THIRD_PARTY}/SDL_net ${CMAKE_BINARY_DIR}/SDL_net)

# --- Chocolate Doom ---------------------------------------------------------
# Our own recipe for building Chocolate Doom as a library (see that folder's
# CMakeLists.txt for why we don't use Chocolate Doom's own one).
add_subdirectory(chocolate-doom)

# --- Crispy Doom ------------------------------------------------------------
# Chocolate Doom's livelier sibling, built the same way into a library of its own.
add_subdirectory(crispy-doom)
