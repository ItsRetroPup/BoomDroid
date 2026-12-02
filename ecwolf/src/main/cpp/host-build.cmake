# host-build.cmake: builds the part of ECWolf that runs on the BUILD machine, not the phone.
#
# Run as a script:  cmake -DECWOLF_DIR=... -DHOST_DIR=... [-DNINJA=...] -P host-build.cmake
# (Gradle's buildEcwolfHost task does this before the Android build.)
#
# The ECWolf twin of raze/src/main/cpp/host-build.cmake, and simpler. ECWolf's build uses one
# small program it builds itself: zipdir, which packs the wadsrc/static folder into ecwolf.pk3.
# Compiled for Android it couldn't run on the build machine, so we build it here first, for the
# build machine. ECWolf then writes ImportExecutables.cmake, which tells the Android build
# "zipdir already exists, here it is" (ECWolf's own cross-compiling support).

foreach(var ECWOLF_DIR HOST_DIR)
    if(NOT DEFINED ${var})
        message(FATAL_ERROR "host-build.cmake needs -D${var}=...")
    endif()
endforeach()

set(generator_args)
if(NINJA)
    set(generator_args -G Ninja -DCMAKE_MAKE_PROGRAM=${NINJA})
endif()

# Configure ECWolf for the build machine. TOOLS_ONLY is ECWolf's own switch for exactly this:
# it skips the game (and its search for SDL) and sets up only the tools.
execute_process(
    COMMAND ${CMAKE_COMMAND} -S ${ECWOLF_DIR} -B ${HOST_DIR} ${generator_args}
        -DCMAKE_BUILD_TYPE=Release
        -DTOOLS_ONLY=ON
    RESULT_VARIABLE result)
if(NOT result EQUAL 0)
    message(FATAL_ERROR "Configuring ECWolf's host tools failed")
endif()

execute_process(
    COMMAND ${CMAKE_COMMAND} --build ${HOST_DIR} --target zipdir
    RESULT_VARIABLE result)
if(NOT result EQUAL 0)
    message(FATAL_ERROR "Building ECWolf's zipdir failed")
endif()

# Pack ecwolf.pk3 with zipdir. -udf: only repack when something changed, keep a fixed order.
execute_process(
    COMMAND ${HOST_DIR}/tools/zipdir/zipdir -udf ${HOST_DIR}/ecwolf.pk3 ${ECWOLF_DIR}/wadsrc/static
    RESULT_VARIABLE result)
if(NOT result EQUAL 0)
    message(FATAL_ERROR "Packing ecwolf.pk3 failed")
endif()
