package io.github.itsretropup.boomdroid.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.library.DataFolder
import io.github.itsretropup.boomdroid.library.formatSize
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.focusOutline
import io.github.itsretropup.boomdroid.ui.components.selectable
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import java.io.File

/**
 * A folder picker you can drive with the D-pad, used by the setup wizard and Settings.
 *
 * Why not Android's own folder picker? Three reasons. It's built for touch and is awkward with
 * a controller. It refuses some folders (the top of internal storage, Download). And it hands
 * back a "content://" address, while the C engines need a plain file path. BoomDroid already
 * has "All files access", so it can simply list folders itself.
 *
 * It starts with the storages (internal, SD card). Choosing one opens it; inside a folder the
 * list is:
 *   Use this folder                    this folder is the one you pick
 *   Make a BoomDroid folder here       a new "BoomDroid" folder inside this one
 *   ...then every folder inside, to open.
 * B goes up a level, and from the storages list, [onCancel] closes the browser.
 *
 * @param onPick called with the chosen folder. It returns null if all went well, or a message
 *   to show if that folder can't be used (it can't be created, say).
 * @param newFolderName the name of the folder the "Make a ... folder here" row creates.
 * @param defaultFolder when set, the storages list starts with "Use the default folder", which
 *   picks this one (the saves and shortcuts folders use it to go back to their place inside the
 *   BoomDroid folder).
 */
@Composable
fun FolderBrowser(
    title: String,
    onPick: (File) -> String?,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    newFolderName: String = "BoomDroid",
    defaultFolder: File? = null,
) {
    val context = LocalContext.current
    val places = remember { DataFolder.places(context) }
    // null = the storages list; otherwise the folder being shown.
    var current by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun goUp() {
        error = null
        val here = current
        current = when {
            here == null -> { onCancel(); return }
            places.any { it.root == here } -> null          // at the top of a storage: back to the storages
            else -> here.parentFile
        }
    }

    Column(
        modifier.onPreviewKeyEvent { event ->
            // B (and Android's back) go up one level. We act on release, and swallow the press too,
            // so nothing behind the browser (the wizard's own "B = back a step") also reacts.
            if (event.key != Key.ButtonB && event.key != Key.Back) return@onPreviewKeyEvent false
            if (event.type == KeyEventType.KeyUp) goUp()
            true
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoomText(title, size = 34.sp, weight = FontWeight.ExtraBold)
        BoomText(
            current?.path ?: "Pick a storage to look in",
            Modifier.padding(top = 8.dp).width(900.dp),
            size = 17.sp,
            color = BoomColors.TextDim,
            align = androidx.compose.ui.text.style.TextAlign.Center,
        )
        error?.let { BoomText(it, Modifier.padding(top = 10.dp), size = 16.sp, color = BoomColors.Kicker, maxLines = 2) }

        // key(current): when you open a folder, the list is built fresh, so the cursor starts at
        // the top of the new list instead of staying at the position of the old one.
        key(current) {
            val entries = remember { entriesFor(current, places, newFolderName, defaultFolder) }
            val first = remember { FocusRequester() }
            var anyFocused by remember { mutableStateOf(false) }
            LazyColumn(
                Modifier.padding(top = 20.dp).width(760.dp).weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                // A little room at the top and bottom, so the white outline (drawn just
                // outside each row) isn't cut off at the list's edges.
                contentPadding = PaddingValues(8.dp),
            ) {
                itemsIndexed(entries) { index, entry ->
                    FolderRow(entry, if (index == 0) first else null, onFocused = { anyFocused = true }) {
                        error = null
                        when (entry) {
                            is Entry.Open -> current = entry.folder
                            is Entry.Use -> error = onPick(entry.folder)
                        }
                    }
                }
            }
            FocusOnStart(first, key = Unit) { anyFocused }
        }
    }
}

/** One row in the browser: either "open this folder" or "use this folder". */
private sealed class Entry(val label: String, val detail: String?) {
    class Open(val folder: File, label: String, detail: String? = null) : Entry(label, detail)
    class Use(val folder: File, label: String, detail: String) : Entry(label, detail)
}

/** The rows for [folder], or for the storages list when it's null. */
private fun entriesFor(folder: File?, places: List<DataFolder.Place>, newFolderName: String, defaultFolder: File?): List<Entry> {
    if (folder == null) {
        val storages = places.map { Entry.Open(it.root, it.name, "${it.root.path} · ${formatSize(it.freeBytes)} free") }
        return listOfNotNull(defaultFolder?.let { Entry.Use(it, "Use the default folder", it.path) }) + storages
    }
    val atTop = places.any { it.root == folder }
    val children = folder.listFiles().orEmpty()
        .filter { it.isDirectory && !it.name.startsWith(".") }  // dot-folders are hidden system folders
        // Android/ at the top of a storage holds other apps' private files, which Android
        // doesn't let us use, so it's no use offering it.
        .filterNot { atTop && it.name == "Android" }
        .sortedBy { it.name.lowercase() }
    return buildList {
        add(Entry.Use(folder, "Use this folder", folder.path))
        if (children.none { it.name == newFolderName }) {
            add(Entry.Use(File(folder, newFolderName), "Make a $newFolderName folder here", File(folder, newFolderName).path))
        }
        children.forEach { add(Entry.Open(it, "${it.name}/")) }
    }
}

@Composable
private fun FolderRow(entry: Entry, requester: FocusRequester?, onFocused: () -> Unit, onSelect: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
    val isUse = entry is Entry.Use
    Column(
        Modifier
            .fillMaxWidth()
            .focusOutline(outline, corner = 12.dp)
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = onSelect, focusRequester = requester)
            // "Use" rows are tinted with the wizard's orange so they stand out from the folders.
            .background(if (isUse) BoomColors.Kicker.copy(alpha = 0.16f) else BoomColors.Surface, RoundedCornerShape(12.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        BoomText(entry.label, size = 20.sp, weight = if (isUse) FontWeight.Bold else FontWeight.SemiBold)
        entry.detail?.let { BoomText(it, Modifier.padding(top = 3.dp), size = 15.sp, color = BoomColors.TextDim) }
    }
}
