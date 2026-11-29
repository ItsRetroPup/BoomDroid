package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.library.Profile
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.HintBar
import io.github.itsretropup.boomdroid.ui.components.Hint
import io.github.itsretropup.boomdroid.ui.theme.BoomColors

/**
 * What X on a profile card opens: the profile's name and three buttons, Edit, Duplicate and Delete.
 * It's drawn over the home page. B closes it.
 *
 * Why a menu and not the wizard straight away? The wizard is the way to change a profile, but to
 * delete one you had to open it, go to the Options step and press A twice. Now it's X, Delete,
 * A again. Delete still asks a second time ("Press A again to delete"), because a profile's mods,
 * order and box art can't be brought back.
 */
@Composable
fun ProfileMenu(
    profile: Profile,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    // The first press on Delete turns the button into "Press A again to delete".
    var confirmDelete by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxSize()
            // Fully dark, so the home page's own hint bar can't show through under ours.
            .background(Color(0xFF0A0A0A))
            // Keep the cursor inside the menu: without this, Down from Edit could jump to the
            // profile card drawn behind it, and A then started that game.
            .focusProperties { onExit = { cancelFocusChange() } }
            .focusGroup()
            // B closes. "Preview" means we see the button before whatever has the cursor does.
            .onPreviewKeyEvent { event ->
                if (event.key == Key.ButtonB) {
                    if (event.type == KeyEventType.KeyUp) onClose()
                    true
                } else false
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.width(640.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BoomText(profile.name, size = 40.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em, maxLines = 1)
            BoomText("${profile.game.title} · ${profile.engine.displayName}", size = 18.sp, color = BoomColors.TextDim, maxLines = 1)
            Column(Modifier.width(640.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ListRow(
                    title = "Edit", detail = "Change the game, mods, options, box art or name",
                    requester = first, onFocused = { anyFocused = true; confirmDelete = false }, onSelect = onEdit,
                )
                ListRow(
                    title = "Duplicate", detail = "Makes a copy you can change without touching this one",
                    requester = null, onFocused = { confirmDelete = false }, onSelect = onDuplicate,
                )
                ListRow(
                    title = if (confirmDelete) "Press A again to delete" else "Delete",
                    detail = "Its saves stay in the saves folder",
                    requester = null, onFocused = {},
                    onSelect = { if (confirmDelete) onDelete() else confirmDelete = true },
                )
            }
        }
        HintBar(listOf(Hint("A", "Choose"), Hint("B", "Back")), Modifier.align(Alignment.BottomCenter))
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}
