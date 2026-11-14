# audio-codecs.cmake: the sound file readers UZDoom needs, built into the app.
#
# Why? Doom's own sounds are in the original game's simple format, which UZDoom reads itself.
# Anything else (WAV, OGG, FLAC, MP3: what most mods use) UZDoom hands to two libraries:
#   libsndfile  reads WAV, OGG Vorbis, FLAC and Opus (with help from the Xiph libraries below);
#   mpg123      reads MP3.
# A PC has those installed, so UZDoom normally loads them at run time. Android doesn't, so
# without this file those sounds are silently skipped (Brutal Doom had music, which is MIDI,
# but no sound effects). So we compile them ourselves and link them in.
#
# The Xiph libraries (Ogg, Vorbis, FLAC, Opus) and mpg123 are the copies SDL_mixer already
# keeps in third_party/SDL_mixer/external; libsndfile has its own folder.
#
# How they find each other: each library's build asks for the ones it needs with
# find_package(...), which normally searches the computer. FetchContent's
# OVERRIDE_FIND_PACKAGE answers those questions with "it's this folder we're building",
# so every find_package(Ogg) etc. (in libsndfile and in UZDoom's ZMusic) gets our copy.

include(FetchContent)

# A function, so the settings below (like "build static libraries") only apply to these
# libraries and not to the rest of UZDoom. Targets (the libraries themselves) are global.
function(boomdroid_add_audio_codecs THIRD_PARTY)
    set(EXTERNAL ${THIRD_PARTY}/SDL_mixer/external)
    if(NOT LIBSNDFILE_DIR)
        set(LIBSNDFILE_DIR ${THIRD_PARTY}/libsndfile)
    endif()

    # Static libraries, compiled to fit inside a shared one (libuzdoom.so).
    set(BUILD_SHARED_LIBS OFF)
    set(CMAKE_POSITION_INDEPENDENT_CODE ON)
    # Only the libraries: no programs, examples, tests, manuals or install files.
    set(BUILD_PROGRAMS OFF)
    set(BUILD_EXAMPLES OFF)
    set(BUILD_TESTING OFF)
    set(BUILD_DOCS OFF)
    set(BUILD_CXXLIBS OFF)        # FLAC's C++ version
    set(INSTALL_DOCS OFF)
    set(INSTALL_MANPAGES OFF)
    set(INSTALL_PKG_CONFIG_MODULE OFF)
    set(INSTALL_PKGCONFIG_MODULES OFF)
    # (Ogg's and Vorbis's install description stays on: FLAC's refers to it. Nothing is
    # installed anyway; the Android build only compiles.)
    set(INSTALL_CMAKE_CONFIG_MODULE OFF)
    set(OPUS_INSTALL_PKG_CONFIG_MODULE OFF)
    set(OPUS_INSTALL_CMAKE_CONFIG_MODULE OFF)
    set(BUILD_LIBOUT123 OFF)      # mpg123's audio output part; UZDoom does its own output
    set(ENABLE_CPACK OFF)         # libsndfile's packaging
    set(ENABLE_PACKAGE_CONFIG OFF)
    set(INSTALL_PKGCONFIG_MODULE OFF)
    set(ENABLE_EXTERNAL_LIBS ON)  # libsndfile: use Vorbis, FLAC and Opus
    set(ENABLE_MPEG OFF)          # libsndfile's MP3 needs an encoder too; UZDoom uses mpg123 directly
    # Some of these libraries are old enough that their option() would ignore the settings
    # above; policy CMP0077 "NEW" tells option() to respect them.
    set(CMAKE_POLICY_DEFAULT_CMP0077 NEW)
    # And some say they need a CMake older than 3.5, which new CMakes refuse; this lets them build.
    set(CMAKE_POLICY_VERSION_MINIMUM 3.5)

    # Order matters: each one can only find the ones declared before it.
    FetchContent_Declare(Ogg SOURCE_DIR ${EXTERNAL}/ogg EXCLUDE_FROM_ALL OVERRIDE_FIND_PACKAGE)
    FetchContent_Declare(Vorbis SOURCE_DIR ${EXTERNAL}/vorbis EXCLUDE_FROM_ALL OVERRIDE_FIND_PACKAGE)
    FetchContent_Declare(FLAC SOURCE_DIR ${EXTERNAL}/flac EXCLUDE_FROM_ALL OVERRIDE_FIND_PACKAGE)
    FetchContent_Declare(Opus SOURCE_DIR ${EXTERNAL}/opus EXCLUDE_FROM_ALL OVERRIDE_FIND_PACKAGE)
    FetchContent_Declare(mpg123 SOURCE_DIR ${EXTERNAL}/mpg123 SOURCE_SUBDIR ports/cmake
        EXCLUDE_FROM_ALL OVERRIDE_FIND_PACKAGE)
    FetchContent_MakeAvailable(Ogg Vorbis FLAC Opus mpg123)
    # libsndfile writes #include <opus/opus.h>, the installed layout, but in Opus's source
    # folder the headers sit directly in include/. A folder holding a link named "opus" to
    # that include folder makes the installed spelling work (the same trick as SDL2 in
    # boomdroid.cmake).
    set(opus_include ${CMAKE_BINARY_DIR}/opus-include)
    file(MAKE_DIRECTORY ${opus_include})
    if(NOT EXISTS ${opus_include}/opus)
        file(CREATE_LINK ${EXTERNAL}/opus/include ${opus_include}/opus SYMBOLIC)
    endif()
    target_include_directories(opus INTERFACE ${opus_include})
    FetchContent_Declare(SndFile SOURCE_DIR ${LIBSNDFILE_DIR} EXCLUDE_FROM_ALL OVERRIDE_FIND_PACKAGE)
    FetchContent_MakeAvailable(SndFile)

    # The names UZDoom's ZMusic uses. It links "mpg123" (mpg123's own build calls it libmpg123),
    # and it checks SNDFILE_FOUND, all capitals, where find_package sets SndFile_FOUND. An
    # "-extra.cmake" file next to the override is read whenever find_package(SndFile) runs.
    # "INTERFACE" library: no code of its own, just "link libmpg123, and look for headers in
    # its source folder too" (mpg123.h includes fmt123.h, which its build forgets to share).
    add_library(mpg123 INTERFACE)
    target_link_libraries(mpg123 INTERFACE libmpg123)
    target_include_directories(mpg123 INTERFACE ${EXTERNAL}/mpg123/src/libmpg123)
    file(WRITE ${CMAKE_FIND_PACKAGE_REDIRECTS_DIR}/sndfile-extra.cmake "set(SNDFILE_FOUND TRUE)\n")
endfunction()

boomdroid_add_audio_codecs(${THIRD_PARTY})

# Tell ZMusic to link them in rather than look for them at run time.
set(DYN_SNDFILE OFF CACHE BOOL "" FORCE)
set(DYN_MPG123 OFF CACHE BOOL "" FORCE)
