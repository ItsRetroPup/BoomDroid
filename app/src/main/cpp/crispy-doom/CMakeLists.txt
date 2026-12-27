# Builds Crispy Doom (third_party/crispy-doom) as libcrispy-doom.so.
#
# Crispy Doom is Chocolate Doom with improvements on top (widescreen, double resolution, smooth
# motion, bigger limits), so this recipe is close to ../chocolate-doom/CMakeLists.txt, and
# that file explains why we don't use the engine's own recipe.
#
# One thing is different. Chocolate Doom's recipe reuses the engine's own sub-recipes with
# add_subdirectory, which create targets called "doom", "textscreen", "opl" and "pcsound".
# Crispy Doom's sub-recipes use the very same names, and CMake allows each name only once in a
# project. So here we compile all of Crispy Doom's files straight into one library instead.

set(CRISPY ${THIRD_PARTY}/crispy-doom)
set(CRISPY_BIN ${CMAKE_CURRENT_BINARY_DIR})

# --- config.h ----------------------------------------------------------------
# Filled in by us with the answers for Android (see Chocolate Doom's recipe).
set(PACKAGE_NAME "Crispy Doom")
set(PACKAGE_TARNAME "crispy-doom")
set(PACKAGE_VERSION "7.2.0")
set(PACKAGE_STRING "Crispy Doom 7.2.0")
set(PROGRAM_PREFIX "crispy-")
set(HAVE_DIRENT_H TRUE)
set(HAVE_DECL_STRCASECMP TRUE)
set(HAVE_DECL_STRNCASECMP TRUE)
# CRISPY_TRUECOLOR stays off, as in Crispy Doom's own releases: it's experimental.
configure_file(${CRISPY}/cmake/config.h.cin ${CRISPY_BIN}/config.h)

# --- Source files --------------------------------------------------------------
# In these four folders Crispy Doom's own recipe compiles every .c file, so we ask CMake to
# list them ("glob") rather than copying 100 names. The submodule is pinned to one version, so
# the list can't change behind our back.
file(GLOB CRISPY_PARTS
    ${CRISPY}/src/doom/*.c     # the Doom game code itself
    ${CRISPY}/textscreen/*.c   # text-mode UI (startup/ENDOOM)
    ${CRISPY}/opl/*.c          # OPL (AdLib) music synthesizer
    ${CRISPY}/pcsound/*.c)     # PC speaker sound effects
# ...except this one: it's the window icon, which i_video.c pulls in with #include.
list(REMOVE_ITEM CRISPY_PARTS ${CRISPY}/src/doom/doom_icon.c)

# The shared engine files. src/ also holds files for other programs (the dedicated server),
# so these are listed by name, from COMMON_, GAME_ and DEHACKED_SOURCE_FILES in Crispy Doom's
# src/CMakeLists.txt.
set(S ${CRISPY}/src)
add_library(crispy-doom SHARED
    ${CRISPY_PARTS}
    ${S}/crispy.c ${S}/i_main.c ${S}/i_system.c ${S}/m_argv.c ${S}/m_misc.c
    ${S}/a11y.c ${S}/aes_prng.c ${S}/d_event.c ${S}/d_iwad.c ${S}/d_loop.c ${S}/d_mode.c
    ${S}/deh_str.c ${S}/gusconf.c ${S}/i_cdmus.c ${S}/i_endoom.c ${S}/i_flmusic.c
    ${S}/i_glob.c ${S}/i_input.c ${S}/i_joystick.c ${S}/i_musicpack.c ${S}/i_oplmusic.c
    ${S}/i_pcsound.c ${S}/i_sdlmusic.c ${S}/i_sdlsound.c ${S}/i_sound.c ${S}/i_timer.c
    ${S}/i_truecolor.c ${S}/i_video.c ${S}/i_videohr.c ${S}/i_winmusic.c ${S}/midifallback.c
    ${S}/midifile.c ${S}/mus2mid.c ${S}/m_bbox.c ${S}/m_cheat.c ${S}/m_config.c
    ${S}/m_controls.c ${S}/m_fixed.c ${S}/net_client.c ${S}/net_common.c
    ${S}/net_dedicated.c ${S}/net_gui.c ${S}/net_io.c ${S}/net_loop.c ${S}/net_packet.c
    ${S}/net_petname.c ${S}/net_query.c ${S}/net_sdl.c ${S}/net_server.c ${S}/net_structrw.c
    ${S}/p_mapformat.c ${S}/p_rejectpad.c ${S}/sha1.c ${S}/memio.c ${S}/tables.c
    ${S}/v_diskicon.c ${S}/v_trans.c ${S}/v_video.c ${S}/w_checksum.c ${S}/w_main.c
    ${S}/w_wad.c ${S}/w_file.c ${S}/w_file_stdc.c ${S}/w_file_posix.c ${S}/w_file_win32.c
    ${S}/w_merge.c ${S}/z_zone.c
    ${S}/deh_io.c ${S}/deh_main.c ${S}/deh_mapping.c ${S}/deh_text.c
    # BoomDroid's own additions, the same files Chocolate Doom gets: the two engines keep the
    # same names for everything these files touch, so one copy serves both. They're compiled
    # again here, against Crispy Doom's own headers.
    ../chocolate-doom/boomdroid_input.c
    ../chocolate-doom/boomdroid_stats.c)
    # Not boomdroid_video.c: Crispy Doom draws extra-wide pictures by itself.

target_include_directories(crispy-doom PRIVATE
    ${S} ${CRISPY_BIN} ${CRISPY}/textscreen ${CRISPY}/opl ${CRISPY}/pcsound)

set_target_properties(crispy-doom PROPERTIES C_STANDARD 99)

target_link_libraries(crispy-doom PRIVATE
    SDL2_mixer::SDL2_mixer SDL2_net::SDL2_net SDL2::SDL2
    m)

# The same redirections as Chocolate Doom's (explained in boomdroid_input.c and
# boomdroid_stats.c), without the V_DrawPatch one.
target_link_options(crispy-doom PRIVATE
    "-Wl,--wrap=SDL_GameControllerGetAxis"
    "-Wl,--wrap=M_Responder"
    "-Wl,--wrap=exit")
