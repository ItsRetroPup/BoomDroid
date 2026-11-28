package io.github.itsretropup.boomdroid.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.ui.components.HintBar
import io.github.itsretropup.boomdroid.ui.components.Toast
import io.github.itsretropup.boomdroid.ui.components.ToastState
import io.github.itsretropup.boomdroid.ui.components.TopBar
import io.github.itsretropup.boomdroid.ui.theme.BoomColors

/**
 * The whole launcher: background, top bar, the current tab, the hint bar and the toast.
 *
 * It owns the things that are shared by both tabs:
 *  - which tab is showing (LB and RB change it, B goes back to Home),
 *  - the background glow colour (the tabs report the colour of whatever the cursor is on),
 *  - the toast.
 */
@Composable
fun BoomDroidApp() {
    var tab by remember { mutableStateOf(Tab.Home) }
    var glow by remember { mutableStateOf(BoomColors.Background) }
    val toast = remember { ToastState() }
    val play = rememberPlay(toast)

    // Fade between glow colours instead of jumping, as the cursor moves.
    val glowNow by animateColorAsState(glow, tween(400), label = "glow")

    Box(
        Modifier
            .fillMaxSize()
            .heroGlow(glowNow)
            // onPreviewKeyEvent sees every button press BEFORE the focused card does.
            // That's where buttons that work anywhere on the screen belong.
            // Returning true means "handled": the card underneath never sees it.
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.ButtonL1 -> { tab = tab.previous(); true }
                    Key.ButtonR1 -> { tab = tab.next(); true }
                    Key.ButtonB -> if (tab != Tab.Home) { tab = Tab.Home; true } else false
                    Key.ButtonStart -> { toast.show("Settings arrive in milestone 7"); true }
                    else -> false
                }
            },
    ) {
        Column(Modifier.fillMaxSize()) {
            TopBar(selected = tab)
            // `when` picks which screen to build. Switching tab throws the old screen away and
            // builds the new one, which puts the cursor on its first card (FocusOnStart).
            Box(Modifier.weight(1f)) {
                when (tab) {
                    Tab.Home -> HomeScreen(onGlow = { glow = it }, toast = toast, onPlay = play)
                    Tab.Games -> GamesScreen(onGlow = { glow = it }, toast = toast)
                }
            }
            HintBar(if (tab == Tab.Home) HomeHints else GamesHints)
        }
        Toast(toast, Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
    }
}

/**
 * Paints the background: near-black, with a soft glow of [color] coming from the top left,
 * behind the hero title. drawBehind gives us the real size, so the glow's centre and
 * reach scale with the screen.
 *
 * The glow is the item's colour, then a darker mix of it, then the plain background:
 * three stops of a radial (circular) gradient.
 */
private fun Modifier.heroGlow(color: Color): Modifier = drawBehind {
    drawRect(BoomColors.Background)
    drawRect(
        Brush.radialGradient(
            0.0f to lerp(color, BoomColors.Background, 0.15f),
            0.45f to lerp(color, BoomColors.Background, 0.7f),
            1.0f to BoomColors.Background,
            center = Offset(size.width * 0.22f, size.height * 0.18f),
            radius = size.width * 0.62f,
        ),
    )
}
