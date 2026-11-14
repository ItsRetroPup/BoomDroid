# host-build.cmake: builds the parts of UZDoom that run on the BUILD machine, not the phone.
#
# Run as a script:  cmake -DUZDOOM_DIR=... -DHOST_DIR=... [-DNINJA=...] -P host-build.cmake
# (Gradle's buildUzdoomHost task does this before the Android build.)
#
# Why? UZDoom's build uses three small programs it builds itself:
#   lemon and re2c  generate C++ source code (parsers) during the build,
#   zipdir          packs folders of game data into .pk3 files.
# When we compile UZDoom for Android, the compiler makes ARM code that can't run on the build
# machine. So those three are built first for the build machine ("host"), and the Android build
# is told where they are (ImportExecutables.cmake, a file UZDoom's own build writes for exactly
# this). While we're here we also pack UZDoom's .pk3 files, which are the same on every device.

foreach(var UZDOOM_DIR HOST_DIR VPX_INCLUDE_DIR SDL_INCLUDE_DIR)
    if(NOT DEFINED ${var})
        message(FATAL_ERROR "host-build.cmake needs -D${var}=...")
    endif()
endforeach()

set(generator_args)
if(NINJA)
    set(generator_args -G Ninja -DCMAKE_MAKE_PROGRAM=${NINJA})
endif()

# The MIDI synth (FluidSynth) asks pkg-config for GLib even here, and build machines like
# GitHub's don't have it installed. Answer with our stand-in (see glib-stub/include/glib.h),
# the same way boomdroid.cmake does for the Android build. Nothing here compiles FluidSynth,
# so this only has to get past the check. Setting ENV{...} in a script also sets it for the
# programs the script runs with execute_process.
file(WRITE ${HOST_DIR}/pkgconfig/glib-2.0.pc
"Name: glib-2.0
Description: BoomDroid's POSIX stand-in for GLib
Version: 2.56.0
Cflags: -I${CMAKE_CURRENT_LIST_DIR}/glib-stub/include
Libs:
")
set(ENV{PKG_CONFIG_LIBDIR} ${HOST_DIR}/pkgconfig)
set(ENV{PKG_CONFIG_PATH} "")

# Configure UZDoom for the build machine. We never compile the game itself here, so the
# libraries it would need (SDL, libvpx) only have to be *found*, not built: pointing at
# header folders and a library name is enough for this step.
execute_process(
    COMMAND ${CMAKE_COMMAND} -S ${UZDOOM_DIR} -B ${HOST_DIR} ${generator_args}
        -DCMAKE_BUILD_TYPE=Release
        -DHAVE_VULKAN=OFF
        -DNO_OPENAL=ON
        -DFORCE_NO_LTO=ON
        -DSDL2_INCLUDE_DIR=${SDL_INCLUDE_DIR}
        -DSDL2_LIBRARY=SDL2
        -DVPX_INCLUDE_DIR=${VPX_INCLUDE_DIR}
        -DVPX_LIBRARIES=vpx
    RESULT_VARIABLE result)
if(NOT result EQUAL 0)
    message(FATAL_ERROR "Configuring UZDoom's host tools failed")
endif()

# Build only the tools and the .pk3 files.
execute_process(
    COMMAND ${CMAKE_COMMAND} --build ${HOST_DIR} --target
        zipdir lemon re2c
        uzdoom_pk3 game_support_pk3 brightmaps_pk3 lights_pk3 game_widescreen_gfx_pk3
    RESULT_VARIABLE result)
if(NOT result EQUAL 0)
    message(FATAL_ERROR "Building UZDoom's host tools failed")
endif()
