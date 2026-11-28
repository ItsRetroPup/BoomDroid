package io.github.itsretropup.boomdroid.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.Hero
import io.github.itsretropup.boomdroid.ui.components.Hint
import io.github.itsretropup.boomdroid.ui.components.PinCard
import io.github.itsretropup.boomdroid.ui.components.ToastState

val HomeHints = listOf(Hint("A", "Play"), Hint("X", "Open hub"), Hint("LB / RB", "Tabs"), Hint("Start", "Settings"))

/**
 * The Home tab: your pinned profiles. The hero shows the one under the cursor, so pressing A
 * starts exactly what the banner says.
 * Works the same way as [GamesScreen]; see the comments there.
 */
@Composable
fun HomeScreen(onGlow: (Color) -> Unit, toast: ToastState) {
    val pins = SampleData.pins
    var current by remember { mutableIntStateOf(0) }
    var anyFocused by remember { mutableStateOf(false) }
    val pin = pins[current]

    LaunchedEffect(current) { onGlow(pin.artTop) }

    Column {
        Hero(
            kicker = "${pin.game} · ${pin.details}",
            title = pin.name,
            summary = "Last played ${pin.lastPlayed}",
            primary = Hint("A", "Play"),
            secondary = Hint("X", "Open ${pin.game} hub"),
        )
        BoomText("Pinned", Modifier.padding(start = 56.dp, top = 28.dp), weight = FontWeight.Bold)
        val first = remember { FocusRequester() }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 56.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.Top,
        ) {
            itemsIndexed(pins) { index, item ->
                PinCard(
                    pin = item,
                    focusRequester = if (index == 0) first else null,
                    onFocused = { current = index; anyFocused = true },
                    onSelect = { toast.show("Playing arrives in milestone 2") },
                    onX = { toast.show("The ${item.game} hub arrives in milestone 5") },
                )
            }
        }
        FocusOnStart(first, key = Unit) { anyFocused }
    }
}
