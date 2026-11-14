# host-build.cmake: builds the parts of Raze that run on the BUILD machine, not the phone.
#
# Run as a script:  cmake -DRAZE_DIR=... -DHOST_DIR=... [-DNINJA=...] -P host-build.cmake
# (Gradle's buildRazeHost task does this before the Android build.)
#
# This is the Raze twin of uzdoom/src/main/cpp/host-build.cmake, for the same reason: Raze's
# build uses three small programs it builds itself (lemon and re2c write C++ code, zipdir
# packs raze.pk3). Compiled for Android they couldn't run on the build machine, so we build
# them here first, for the build machine, and the Android build imports them from
# ImportExecutables.cmake. raze.pk3 (Raze's menus, fonts and scripts) is packed here too.

foreach(var RAZE_DIR HOST_DIR SDL_INCLUDE_DIR SHARED_CPP)
    if(NOT DEFINED ${var})
        message(FATAL_ERROR "host-build.cmake needs -D${var}=...")
    endif()
endforeach()

set(generator_args)
if(NINJA)
    set(generator_args -G Ninja -DCMAKE_MAKE_PROGRAM=${NINJA})
endif()

# Never let pkg-config find the build machine's GTK and the like: nothing here needs them.
file(MAKE_DIRECTORY ${HOST_DIR}/no-pkgconfig)
set(ENV{PKG_CONFIG_LIBDIR} ${HOST_DIR}/no-pkgconfig)
set(ENV{PKG_CONFIG_PATH} "")

# Configure Raze for the build machine. We never compile the game itself here, so the
# libraries it asks for (SDL, ZMusic, libvpx) only have to be *found*, not built: a header
# folder and a library name are enough for this step.
execute_process(
    COMMAND ${CMAKE_COMMAND} -S ${RAZE_DIR} -B ${HOST_DIR} ${generator_args}
        -DCMAKE_BUILD_TYPE=Release
        -DHAVE_VULKAN=OFF
        -DNO_OPENAL=ON
        -DNO_GTK=ON
        -DFORCE_NO_LTO=ON
        # Raze's lemon tool is old-style C: it declares functions as "void f();" and defines
        # them later with parameters. Newer compilers (GCC 15, on GitHub's machines) use the
        # 2023 C standard by default, where "()" means "no parameters", so that's an error.
        # gnu17 is the previous standard, where it's still allowed.
        -DCMAKE_C_STANDARD=17
        -DCMAKE_C_FLAGS=-std=gnu17
        -DSDL2_INCLUDE_DIR=${SDL_INCLUDE_DIR}
        -DSDL2_LIBRARY=SDL2
        -DZMUSIC_INCLUDE_DIR=${RAZE_DIR}/../UZDoom/libraries/ZMusic/include   # UZDoom's copy (see boomdroid.cmake)
        -DZMUSIC_LIBRARIES=zmusic
        -DVPX_INCLUDE_DIR=${SHARED_CPP}/vpx-stub/include
        -DVPX_LIBRARIES=vpx
    RESULT_VARIABLE result)
if(NOT result EQUAL 0)
    message(FATAL_ERROR "Configuring Raze's host tools failed")
endif()

# Build only the three tools.
execute_process(
    COMMAND ${CMAKE_COMMAND} --build ${HOST_DIR} --target zipdir lemon re2c
    RESULT_VARIABLE result)
if(NOT result EQUAL 0)
    message(FATAL_ERROR "Building Raze's host tools failed")
endif()

# Pack raze.pk3 with zipdir ourselves. (Raze's own raze_pk3 step also copies the file next to
# the finished game, which would mean compiling the whole game for the build machine first.)
# -udf: only repack when something changed, and keep the files in a fixed order.
execute_process(
    COMMAND ${HOST_DIR}/tools/zipdir/zipdir -udf ${HOST_DIR}/raze.pk3 ${RAZE_DIR}/wadsrc/static
    RESULT_VARIABLE result)
if(NOT result EQUAL 0)
    message(FATAL_ERROR "Packing raze.pk3 failed")
endif()
