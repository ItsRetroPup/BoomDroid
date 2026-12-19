package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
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
import io.github.itsretropup.boomdroid.library.formatSize
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.theme.BoomColors

/** How far a game-folder copy has got: bytes done, bytes in all (0 until the folder is read), and the file being copied. */
data class FolderCopyProgress(val done: Long, val total: Long, val file: String)

/**
 * The "Copying your game" panel, drawn over the screen while a game folder is copied in. A Build
 * game is hundreds of megabytes, so it can take a minute from an SD card: a progress bar tells
 * you it's working. The only button is Cancel (also B), which stops the copy and removes the
 * half-copied folder.
 */
@Composable
fun CopyProgress(
    progress: FolderCopyProgress,
    onCancel: () -> Unit,
    title: String = "Adding your game folder",
    waiting: String = "Looking through the folder…",
    cancelDetail: String = "Stops copying and removes what was copied so far",
) {
    val cancel = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xE6000000))
            // B cancels. "Preview" means we see the button before whatever has the cursor does.
            .onPreviewKeyEvent { event ->
                if (event.key == Key.ButtonB) {
                    if (event.type == KeyEventType.KeyUp) onCancel()
                    true
                } else false
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.width(720.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BoomText(title, size = 40.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
            val reading = progress.total <= 0
            BoomText(
                if (reading) waiting else "${formatSize(progress.done)} of ${formatSize(progress.total)} · ${progress.file}",
                size = 18.sp, color = BoomColors.TextDim, maxLines = 1,
            )
            // The bar: a track, and a bar on it as wide as the share copied so far.
            Box(Modifier.fillMaxWidth().height(10.dp).background(BoomColors.Surface, RoundedCornerShape(5.dp))) {
                val share = if (reading) 0f else (progress.done.toFloat() / progress.total).coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth(share).height(10.dp).background(BoomColors.Text, RoundedCornerShape(5.dp)))
            }
            ListRow(
                title = "Cancel",
                detail = cancelDetail,
                requester = cancel,
                onFocused = { focused = true },
                onSelect = onCancel,
            )
        }
    }
    FocusOnStart(cancel, key = Unit) { focused }
}
