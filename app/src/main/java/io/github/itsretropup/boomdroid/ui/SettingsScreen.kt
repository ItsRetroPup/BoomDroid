package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.itsretropup.boomdroid.library.SteamGridDb
import io.github.itsretropup.boomdroid.library.SteamGridKey
import io.github.itsretropup.boomdroid.settings.AccentChoice
import io.github.itsretropup.boomdroid.settings.LibraryView
import io.github.itsretropup.boomdroid.settings.UiSettings
import io.github.itsretropup.boomdroid.ui.theme.Accent

/**
 * Settings:
 *
 *   ACCENT COLOUR    (o) (o) (o) (o) ...      Game colours, or one colour for everything
 *   GAME LIST VIEW   [List] [Cards] [Grid]
 *   SOUND            Menu sounds: On
 *   STORAGE          Data folder
 *   ABOUT            version and licences
 *
 * Every change is saved as soon as you make it, like the profile editor.
 */
@Composable
fun SettingsScreen(
    settings: UiSettings,
    dataFolder: String,
    steamGridKey: String,
    onChange: (UiSettings) -> Unit,
    onChangeFolder: () -> Unit,
    onSaveKey: (String) -> Unit,
) {
    var editingKey by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionLabel("Accent colour")
        Text(
            if (settings.accent == AccentChoice.GAME) "Game colours: each game has its own colour, like Doom red and Heretic green."
            else "${settings.accent.label}, everywhere.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // A sideways row of colour circles. The padding leaves room for the focused one to grow.
        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(AccentChoice.entries) { choice ->
                ColorSwatch(
                    color = choice.argb?.let { Color(it) },
                    selected = choice == settings.accent,
                    focusFirst = choice == settings.accent,
                    onSelect = { onChange(settings.copy(accent = choice)) },
                )
            }
        }

        SectionLabel("Game list view")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (view in LibraryView.entries) {
                SmallButton(
                    label = view.label,
                    selected = view == settings.view,
                    onSelect = { onChange(settings.copy(view = view)) },
                )
            }
        }
        Text(
            settings.view.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SectionLabel("Sound")
        ListCard(
            title = "Menu sounds",
            subtitle = "Clicks and beeps as you move around the menus",
            badge = if (settings.sounds) "On" else "Off",
            badgeColor = if (settings.sounds) Accent else Grey,
            onSelect = { onChange(settings.copy(sounds = !settings.sounds)) },
        )

        SectionLabel("Storage")
        ListCard(
            title = "Data folder",
            subtitle = dataFolder,
            badge = "Change",
            onSelect = onChangeFolder,
        )

        SectionLabel("Artwork")
        Text(
            "Tiles show each game's own title screen. Build games, which have none we can read, " +
                "get artwork from SteamGridDB once you add a key below. To use your own picture, put it in " +
                "$dataFolder/art, named after the game's file (doom2.png, tnt.jpg, heretic.png) " +
                "or after a profile (Brutal Doom.png).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SectionLabel("SteamGridDB")
        if (editingKey) {
            TextEntry("SteamGridDB API key", steamGridKey) { key ->
                editingKey = false
                onSaveKey(key)
            }
        } else {
            ListCard(
                title = "API key",
                subtitle = if (steamGridKey.isBlank()) {
                    "Not set. Make a free one at ${SteamGridDb.KEY_PAGE}, then enter it here " +
                        "to choose artwork from a game's or profile's page, and to fetch artwork by " +
                        "itself for games with no title screen (the Build games)."
                } else {
                    "${SteamGridKey.masked(steamGridKey)}, kept on this device only. Save it empty to remove it."
                },
                badge = if (steamGridKey.isBlank()) "Add" else "Change",
                onSelect = { editingKey = true },
            )
        }

        SectionLabel("About")
        val context = LocalContext.current
        // The version from build.gradle.kts (versionName), as Android installed it.
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "?"
        Text(
            "BoomDroid $version. Free software under the GNU GPL version 3.\n" +
                "Fonts: New Rocker by Pablo Impallari, Brenda Gallo and Rodrigo Fuenzalida, and " +
                "Barlow by Jeremy Tribby, both under the SIL Open Font License 1.1.\n" +
                "Engines: Chocolate Doom and UZDoom. Freedoom by the Freedoom project.\n" +
                "Sound files: libsndfile and mpg123 (GNU LGPL), Ogg, Vorbis, FLAC and Opus (BSD).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
