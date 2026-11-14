# CMakeLists.txt: the recipe for the C side of BoomDroid.
#
# Gradle runs CMake once per CPU type (ABI) we ship. CMake then compiles the C code
# into shared libraries (.so files) that Gradle packs into the APK under lib/<abi>/.

cmake_minimum_required(VERSION 3.22.1)
project(BoomDroidNative C)

# --- SDL2 -------------------------------------------------------------------
# SDL2 lives in third_party/SDL as a git submodule (a pinned copy of SDL's own repo).
# We only want the shared library libSDL2.so: no static copy, no test programs.
set(SDL_SHARED ON CACHE BOOL "" FORCE)
set(SDL_STATIC OFF CACHE BOOL "" FORCE)
set(SDL_TEST OFF CACHE BOOL "" FORCE)

# This folder is app/src/main/cpp, so the repo root is four levels up.
set(BOOMDROID_ROOT ${CMAKE_CURRENT_SOURCE_DIR}/../../../..)

# add_subdirectory runs SDL's own CMakeLists.txt as part of our build.
# The second argument says where to put SDL's build files.
add_subdirectory(${BOOMDROID_ROOT}/third_party/SDL ${CMAKE_BINARY_DIR}/SDL)

# --- Our "native hello" -----------------------------------------------------
# libboomhello.so: a tiny SDL program that fills the screen with a colour.
# Milestone 3 adds Chocolate Doom next to it as another library.
add_library(boomhello SHARED hello.c)

# Linking to SDL2::SDL2 gives us SDL's headers and makes libboomhello.so
# depend on libSDL2.so, so Android loads them together.
target_link_libraries(boomhello PRIVATE SDL2::SDL2)

# Turn on the compiler's warnings: they catch mistakes for free.
target_compile_options(boomhello PRIVATE -Wall -Wextra)
