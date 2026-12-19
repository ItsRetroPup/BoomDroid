# Builds Chocolate Doom (third_party/chocolate-doom) as libchocolate-doom.so.
#
# Why our own recipe instead of add_subdirectory(chocolate-doom)?
# Chocolate Doom's top-level CMakeLists.txt builds desktop *programs* (chocolate-doom,
# -heretic, -hexen, -strife, -setup, -server...). Android can't run a program; it loads a
# shared library and calls its main() (that's what SDLActivity does). So we build just the
# Doom game, as a library, and reuse Chocolate Doom's own recipes for its helper libraries.

set(CHOCO ${THIRD_PARTY}/chocolate-doom)
# Where generated files (config.h) go. Chocolate Doom's sub-recipes look for config.h
# one folder above their own build folder, so we build them all under this folder.
set(CHOCO_BIN ${CMAKE_CURRENT_BINARY_DIR})

# --- config.h ----------------------------------------------------------------
# On desktop, a "configure" step checks the computer and writes config.h with the answers.
# We fill in the same template ourselves with the answers for Android.
set(PACKAGE_NAME "Chocolate Doom")
set(PACKAGE_TARNAME "chocolate-doom")
set(PACKAGE_VERSION "3.1.1")
set(PACKAGE_STRING "Chocolate Doom 3.1.1")
set(PROGRAM_PREFIX "chocolate-")
set(HAVE_DIRENT_H TRUE)          # Android's C library has <dirent.h> (directory listing)
set(HAVE_DECL_STRCASECMP TRUE)   # ...and strcasecmp / strncasecmp
set(HAVE_DECL_STRNCASECMP TRUE)
# Optional extras we don't build yet: libsamplerate, libpng (PNG screenshots), FluidSynth.
configure_file(${CHOCO}/cmake/config.h.cin ${CHOCO_BIN}/config.h)

# Chocolate Doom's sub-recipes check these to decide whether to link SDL_mixer and SDL_net.
set(ENABLE_SDL2_MIXER ON)
set(ENABLE_SDL2_NET ON)

# --- Helper libraries, using Chocolate Doom's own recipes ----------------------
# Each becomes a static library (.a): a bundle of compiled code that gets copied into
# libchocolate-doom.so at the end, rather than being a separate .so to load.
add_subdirectory(${CHOCO}/textscreen ${CHOCO_BIN}/textscreen)  # text-mode UI (startup/ENDOOM)
add_subdirectory(${CHOCO}/opl        ${CHOCO_BIN}/opl)         # OPL (AdLib) music synthesizer
add_subdirectory(${CHOCO}/pcsound    ${CHOCO_BIN}/pcsound)     # PC speaker sound effects
add_subdirectory(${CHOCO}/src/doom   ${CHOCO_BIN}/src/doom)    # the Doom game code itself

# --- The engine library --------------------------------------------------------
# These are the shared engine files from Chocolate Doom's src/CMakeLists.txt
# (COMMON_SOURCE_FILES + GAME_SOURCE_FILES + DEHACKED_SOURCE_FILES), minus headers.
# Files for other systems (like w_file_win32.c) are listed too: their code is wrapped in
# #ifdef _WIN32 and similar, so on Android they compile to nothing.
set(S ${CHOCO}/src)
add_library(chocolate-doom SHARED
    ${S}/i_main.c ${S}/i_system.c ${S}/m_argv.c ${S}/m_misc.c
    ${S}/aes_prng.c ${S}/d_event.c ${S}/d_iwad.c ${S}/d_loop.c ${S}/d_mode.c
    ${S}/deh_str.c ${S}/gusconf.c ${S}/i_cdmus.c ${S}/i_endoom.c ${S}/i_flmusic.c
    ${S}/i_glob.c ${S}/i_input.c ${S}/i_joystick.c ${S}/i_musicpack.c ${S}/i_oplmusic.c
    ${S}/i_pcsound.c ${S}/i_sdlmusic.c ${S}/i_sdlsound.c ${S}/i_sound.c ${S}/i_timer.c
    ${S}/i_video.c ${S}/i_videohr.c ${S}/i_winmusic.c ${S}/midifallback.c ${S}/midifile.c
    ${S}/mus2mid.c ${S}/m_bbox.c ${S}/m_cheat.c ${S}/m_config.c ${S}/m_controls.c
    ${S}/m_fixed.c ${S}/net_client.c ${S}/net_common.c ${S}/net_dedicated.c ${S}/net_gui.c
    ${S}/net_io.c ${S}/net_loop.c ${S}/net_packet.c ${S}/net_petname.c ${S}/net_query.c
    ${S}/net_sdl.c ${S}/net_server.c ${S}/net_structrw.c ${S}/sha1.c ${S}/memio.c
    ${S}/tables.c ${S}/v_diskicon.c ${S}/v_video.c ${S}/w_checksum.c ${S}/w_main.c
    ${S}/w_wad.c ${S}/w_file.c ${S}/w_file_stdc.c ${S}/w_file_posix.c ${S}/w_file_win32.c
    ${S}/w_merge.c ${S}/z_zone.c
    # Dehacked: loads .deh patch files, which many classic mods use.
    ${S}/deh_io.c ${S}/deh_main.c ${S}/deh_mapping.c ${S}/deh_text.c
    # BoomDroid's own additions: A also fires, Y answers yes (see the file).
    boomdroid_input.c
    # Draws extra-wide (widescreen) WAD pictures instead of quitting (see the file).
    boomdroid_video.c
    # Kills, items, secrets and time for the bottom screen and pause menu (see the file).
    boomdroid_stats.c)

# Where #include "..." looks: Chocolate Doom's src folder and our generated config.h.
target_include_directories(chocolate-doom PRIVATE ${S} ${CHOCO_BIN})

# Chocolate Doom is written in C99 and assumes these warnings are fine.
set_target_properties(chocolate-doom PROPERTIES C_STANDARD 99)

# Link order: the Doom game code first, then the helpers, then the SDL libraries,
# then the C maths library (m). The SDL ones are .so files, loaded at run time.
target_link_libraries(chocolate-doom PRIVATE
    doom textscreen pcsound opl
    SDL2_mixer::SDL2_mixer SDL2_net::SDL2_net SDL2::SDL2
    m)

# Redirect Chocolate Doom's trigger reads and menu input through boomdroid_input.c
# (explained there).
target_link_options(chocolate-doom PRIVATE
    "-Wl,--wrap=SDL_GameControllerGetAxis"
    "-Wl,--wrap=M_Responder"
    # Pictures wider than the screen go through boomdroid_video.c (GitHub issue 34).
    "-Wl,--wrap=V_DrawPatch"
    # Quitting ends the process with _exit instead of exit (see boomdroid_stats.c, at the end).
    "-Wl,--wrap=exit")
