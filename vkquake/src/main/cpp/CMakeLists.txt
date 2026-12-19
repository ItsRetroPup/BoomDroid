# CMakeLists.txt: builds vkQuake (the Quake engine with a Vulkan renderer) as libvkquake.so.
#
# vkQuake builds with Meson, which Android's Gradle can't run. So this file does Meson's job
# itself. It's short because vkQuake is plain C in one folder: we list the same source files
# vkQuake's meson.build lists for Linux, and compile them the Android way. We never edit
# vkQuake's own files (third_party/vkQuake), so moving to a newer vkQuake is just moving the
# submodule and re-running tools/generate-sources.sh.
#
# The parts Meson would make with build-machine tools (the compiled shaders and vkQuake's own
# vkquake.pak) are made ahead of time by vkquake/tools/generate-sources.sh, into generated/.
cmake_minimum_required(VERSION 3.22)
project(vkquake C)

get_filename_component(BOOMDROID_ROOT ${CMAKE_CURRENT_SOURCE_DIR}/../../../.. ABSOLUTE)
set(THIRD_PARTY ${BOOMDROID_ROOT}/third_party)
set(VKQ ${THIRD_PARTY}/vkQuake/Quake)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
set(CMAKE_C_STANDARD 11)

# --- SDL2 ------------------------------------------------------------------------------------
# Built exactly as the app and the other engine modules build it, so the APK keeps one
# libSDL2.so for every engine (app/build.gradle.kts keeps the first copy).
set(SDL_SHARED ON CACHE BOOL "" FORCE)
set(SDL_STATIC OFF CACHE BOOL "" FORCE)
set(SDL_TEST OFF CACHE BOOL "" FORCE)
add_subdirectory(${THIRD_PARTY}/SDL ${CMAKE_BINARY_DIR}/SDL)

# --- vkQuake ---------------------------------------------------------------------------------
# The list from vkQuake 1.37's meson.build for Linux. The SDL3 files (in_sdl3.c, snd_sdl3.c) are
# listed there too: without USE_SDL3 they compile to nothing, and the SDL2 ones are used.
set(SOURCES
    bgmusic.c cd_null.c cfgfile.c chase.c cl_demo.c cl_input.c cl_main.c cl_parse.c cl_tent.c
    cmd.c common.c console.c crc.c cvar.c gl_draw.c gl_fog.c gl_heap.c gl_mesh.c gl_model.c
    gl_refrag.c gl_rlight.c gl_rmain.c gl_rmisc.c r_passes.c r_ssao.c gl_screen.c gl_sky.c
    gl_texmgr.c gl_vidsdl.c gl_warp.c host.c host_cmd.c image.c json.c in_sdl.c in_sdl2.c
    in_sdl3.c keys.c main_sdl.c mathlib.c mdfour.c mem.c menu.c net_dgrm.c net_loop.c net_main.c
    palette.c pr_cmds.c pr_edict.c pr_exec.c pr_ext.c r_alias.c r_brush.c r_part.c r_part_fte.c
    r_sprite.c r_world.c sbar.c snd_codec.c snd_dma.c snd_mem.c snd_mix.c snd_sdl.c snd_sdl3.c
    snd_umx.c snd_vorbis.c snd_wave.c steam.c strlcat.c strlcpy.c sv_main.c sv_move.c sv_phys.c sv_user.c
    sys_sdl.c tasks.c view.c wad.c world.c hash_map.c
    net_bsd.c net_udp.c pl_linux.c sys_sdl_unix.c
)
list(TRANSFORM SOURCES PREPEND ${VKQ}/)
file(GLOB SHADERS ${CMAKE_CURRENT_SOURCE_DIR}/generated/shaders/*.c)

add_library(vkquake SHARED
    ${SOURCES}
    ${SHADERS}
    ${CMAKE_CURRENT_SOURCE_DIR}/generated/embedded_pak.c
    ${CMAKE_CURRENT_SOURCE_DIR}/compat/boomdroid_mkdir.c
    ${CMAKE_CURRENT_SOURCE_DIR}/compat/boomdroid_stdout.c
    ${CMAKE_CURRENT_SOURCE_DIR}/compat/boomdroid_console.c
    ${CMAKE_CURRENT_SOURCE_DIR}/compat/boomdroid_stats.c
    ${CMAKE_CURRENT_SOURCE_DIR}/compat/boomdroid_events.c
    ${CMAKE_CURRENT_SOURCE_DIR}/compat/boomdroid_pipelines.c
    ${CMAKE_CURRENT_SOURCE_DIR}/compat/boomdroid_vulkan.c
    ${CMAKE_CURRENT_SOURCE_DIR}/compat/boomdroid_vorbisfile.c
)
target_include_directories(vkquake PRIVATE
    # Our stand-ins first (see compat/execinfo.h), then vkQuake's own folders.
    ${CMAKE_CURRENT_SOURCE_DIR}/compat
    ${VKQ}
    ${VKQ}/mimalloc
    # Newer Vulkan headers than the NDK's: vkQuake 1.37 asks for 1.4.341.
    ${THIRD_PARTY}/Vulkan-Headers/include
    # stb_vorbis (one-file Ogg decoder) from SDL_mixer, for music: see compat/vorbis/vorbisfile.h.
    ${THIRD_PARTY}/SDL_mixer/src/codecs
)
target_compile_definitions(vkquake PRIVATE
    USE_CODEC_WAVE              # Quake's sound effects are WAV files
    USE_CODEC_VORBIS            # music/track02.ogg ... (Steam, GOG and 2021 editions)
    _FILE_OFFSET_BITS=64
    _GNU_SOURCE
    # Android's C library has no pthread_setaffinity_np (pinning a thread to one CPU core);
    # this is the switch meson.build sets on systems without it.
    TASK_AFFINITY_NOT_AVAILABLE
    # vkQuake brings its own fast memory allocator (mimalloc) on Linux. Android counts as Linux,
    # but we use the system's allocator: one fewer thing that could behave differently there.
    USE_CRT_MALLOC
    # Lets BoomDroid pass -userdir: each profile's saves and settings go in its own folder
    # instead of inside the shared game folder.
    DO_USERDIRS=1
)
target_compile_options(vkquake PRIVATE
    -fno-omit-frame-pointer -fno-common
    -Wno-trigraphs -Wno-unused-function
)
# vkQuake's calls to mkdir go through compat/boomdroid_mkdir.c, which steps over folders Android
# hides from apps, like /storage/emulated (else -userdir under /storage/emulated/0 fails).
target_link_options(vkquake PRIVATE -Wl,--wrap=mkdir)
# vkQuake's Vulkan function lookup goes through compat/boomdroid_vulkan.c, which reports a
# sideways-mounted screen (the Thor's) the way the player holds it, so vkQuake can draw.
target_link_options(vkquake PRIVATE -Wl,--wrap=SDL_Vulkan_GetVkGetInstanceProcAddr)
# compat/boomdroid_events.c: drops the same-size "size changed" SDL sends when BoomDroid's menu
# pauses the game, which made vkQuake rebuild its renderer (a 5 s freeze).
target_link_options(vkquake PRIVATE -Wl,--wrap=SDL_PollEvent)
# compat/boomdroid_pipelines.c: gives vkQuake's pipelines a cache saved on disk, so rebuilds
# and later starts don't compile them all again.
target_link_options(vkquake PRIVATE -Wl,--wrap=vkCreateGraphicsPipelines -Wl,--wrap=vkCreateComputePipelines)
target_link_libraries(vkquake PRIVATE
    SDL2
    vulkan        # Android's own Vulkan library (part of the system since Android 7)
    android log m dl
)
