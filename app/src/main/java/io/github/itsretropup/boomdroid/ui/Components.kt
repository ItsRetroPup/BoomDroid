package io.github.itsretropup.boomdroid.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.SystemClock
import io.github.itsretropup.boomdroid.library.Engine
import io.github.itsretropup.boomdroid.ui.theme.Accent
import io.github.itsretropup.boomdroid.ui.theme.DoomFont
import io.github.itsretropup.boomdroid.R
import kotlinx.coroutines.delay

/*
 * The building blocks every screen uses, so all screens look and behave the same.
 */

// A step lighter than it was (8A817A), so small grey text passes the 4.5:1 contrast rule on cards.
val Grey = Color(0xFF9A918A)

/**
 * The focus-and-select behaviour shared by cards and buttons. With no touch screen, the
 * *focused* item is the player's cursor, so it must be obvious, and the A button must work.
 *
 * Returns a Modifier (a list of "how this element behaves" instructions) and tells the caller,
 * through [onFocus], when the item gains or loses focus so it can draw itself highlighted.
 * It also plays the menu sounds: a tick when the cursor arrives, a chirp on A.
 */
// combinedClickable (tap and long press) is marked "experimental" in some Compose versions:
// OptIn says we accept that its details might change.
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.selectable(
    focusFirst: Boolean,
    /** What the item says, for the focus log (see [PlayerInput.log]). */
    debugName: String,
    onFocus: (Boolean) -> Unit,
    onSelect: () -> Unit,
    /** What A does, for the button bar: "Play", "Open"... */
    actionLabel: String = "Select",
    /** What the other face buttons do to this item, e.g. X to Edit and Y to Pin. */
    extra: Map<PadButton, PadAction> = emptyMap(),
): Modifier {
    val focusRequester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    val sounds = LocalMenuSounds.current
    val select = {
        sounds?.select()
        onSelect()
    }
    // Tell the button bar what this item's buttons do while the cursor is on it. `me` is an
    // object that stands for this item (see HintBoard.clear). SideEffect runs after every
    // redraw, so the bar also updates when a label changes under the cursor (Pin -> Unpin).
    val hints = LocalHints.current
    val me = remember { Any() }
    val myHints = mapOf(PadButton.A to PadAction(actionLabel, select)) + extra
    SideEffect { if (hasFocus) hints?.show(me, myHints) }
    DisposableEffect(Unit) { onDispose { hints?.clear(me) } }
    // When the screen opens, put the cursor here. Without this, nothing is focused and the
    // first D-pad press is "wasted" just to get focus onto the screen.
    //
    // For the first three seconds, keep it here until the player presses something:
    //  - While the app is starting, the window may not be ready to take focus yet, and a
    //    request is quietly ignored, so we ask again every 50 ms. A cold start on a handheld
    //    can take a couple of seconds, hence three.
    //  - Two levels of focus are involved. Android gives focus to one *view* (our whole
    //    Compose screen is a single view), and Compose then focuses one item inside it. If the
    //    view itself doesn't have Android's focus, the item's focus doesn't count, and nothing
    //    is highlighted. So we make sure the view has it first. requestFocusFromTouch also
    //    takes Android out of "touch mode", which a launcher driven by buttons wants anyway.
    //  - On the Duo, the cursor wandered off by itself as the app started. If anything moves
    //    it before the player has pressed a button, it comes back.
    // "Since the screen opened" matters for scrolling lists: they rebuild the first item when
    // you scroll back to it, and it mustn't grab the cursor from you then.
    val screenOpenedAt = LocalScreenOpenedAt.current ?: remember { SystemClock.uptimeMillis() }
    val view = LocalView.current
    if (focusFirst) {
        LaunchedEffect(Unit) {
            PlayerInput.log("first focus: start on $debugName (window focused=${view.hasWindowFocus()})")
            // The first launch after installing is the slowest (Android is still preparing the
            // app's code), and until our window is showing, no request can work. So first wait
            // for that, however long it takes, then keep trying for three seconds.
            while (!view.hasWindowFocus()) {
                if (PlayerInput.lastPressAt > screenOpenedAt) {
                    PlayerInput.log("first focus: $debugName stops, the player pressed a button")
                    return@LaunchedEffect
                }
                delay(50)
            }
            PlayerInput.log("first focus: window ready for $debugName")
            repeat(60) { attempt ->
                if (PlayerInput.lastPressAt > screenOpenedAt) {
                    PlayerInput.log("first focus: $debugName stops, the player pressed a button")
                    return@LaunchedEffect
                }
                if (!hasFocus || !view.hasFocus()) {
                    if (!view.hasFocus()) view.requestFocusFromTouch()
                    // runCatching: a request before the item is fully attached throws; just retry.
                    val result = runCatching { focusRequester.requestFocus() }
                    PlayerInput.log(
                        "first focus: try ${attempt + 1} on $debugName: view focused=${view.hasFocus()}, " +
                            "request ${result.exceptionOrNull()?.let { "failed ($it)" } ?: "sent"}",
                    )
                }
                delay(50)
            }
            PlayerInput.log("first focus: $debugName done, focused=$hasFocus")
        }
    }
    return this
        .focusRequester(focusRequester)            // lets the code above move focus here
        .onFocusChanged {                          // must come BEFORE clickable to observe it
            if (it.isFocused && !hasFocus) {
                sounds?.move()
                PlayerInput.log("focus -> $debugName")
            }
            if (it.isFocused) hints?.show(me, myHints) else if (hasFocus) hints?.clear(me)
            hasFocus = it.isFocused
            onFocus(it.isFocused)
        }
        // Gamepad A button. Compose's clickable reacts to Enter and D-pad centre, but
        // handheld A buttons send their own key code (BUTTON_A), so we handle it ourselves.
        .onKeyEvent { event ->
            // X and Y do this item's extra jobs, if it has them (see the button bar).
            val pad = when (event.key) {
                Key.ButtonX -> extra[PadButton.X]
                Key.ButtonY -> extra[PadButton.Y]
                else -> null
            }
            when {
                event.key == Key.ButtonA -> {
                    if (event.type == KeyEventType.KeyUp) select()
                    true   // "consumed": stops Android from also treating it as another key
                }
                pad != null -> {
                    if (event.type == KeyEventType.KeyUp) {
                        sounds?.select()
                        pad.run()
                    }
                    true
                }
                else -> false  // not ours: let other handlers (like D-pad movement) see it
            }
        }
        // Makes it focusable and work with touch. A long press puts the cursor on it without
        // selecting it, so a touch player can then tap X or Y in the button bar.
        .combinedClickable(
            onClick = select,
            onLongClick = if (extra.isEmpty()) null else {
                {
                    view.requestFocusFromTouch()
                    runCatching { focusRequester.requestFocus() }
                    Unit
                }
            },
        )
}

/**
 * The animated highlight on the focused item. Three things move together:
 *  - it grows a little, smoothly, without bouncing past its size;
 *  - its background fades towards the accent colour;
 *  - its border fades in, solid and bright.
 * animate...AsState: give it a target, and it smoothly moves its value there over a few frames
 * whenever the target changes, redrawing each frame.
 *
 * It used to bounce and pulse forever too. A design review (Impeccable) flagged both: a
 * cursor that never stops moving pulls your eye back to it while you're reading something
 * else. Now it animates when it moves and is still when it rests.
 */
private class Highlight(val scale: Float, val background: Color, val border: Color)

@Composable
private fun highlight(focused: Boolean, grow: Float = 1.03f): Highlight {
    val accent = Accent
    val surface = MaterialTheme.colorScheme.surface
    val scale by animateFloatAsState(
        targetValue = if (focused) grow else 1f,
        // DampingRatioNoBouncy: settle on the size without overshooting it.
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 600f),
        label = "scale",
    )
    val background by animateColorAsState(
        targetValue = if (focused) accent.copy(alpha = 0.16f).compositeOver(surface) else surface,
        animationSpec = tween(150),
        label = "background",
    )
    val border by animateColorAsState(
        targetValue = if (focused) accent else accent.copy(alpha = 0f),
        animationSpec = tween(150),
        label = "border",
    )
    return Highlight(scale, background, border)
}

/**
 * A soft glow in the accent colour under the focused item (Android 9+ colours shadows).
 * Always there, at height 0 when not focused, so focusing an item doesn't change the shape of
 * its modifier list (adding and removing pieces of it is slower and can disturb focus).
 */
private fun Modifier.glow(focused: Boolean, color: Color, shape: Shape): Modifier =
    shadow(if (focused) 16.dp else 0.dp, shape, ambientColor = color, spotColor = color)

/** One row in a list: a title, an optional grey line under it, and an optional badge. */
@Composable
fun ListCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badge: String? = null,
    badgeColor: Color = Accent,
    /** A small picture on the left (a game's title screen), or none. */
    picture: ImageBitmap? = null,
    focusFirst: Boolean = false,
    /** What A does, shown in the button bar. */
    actionLabel: String = "Select",
    /** Jobs for X and Y, shown in the button bar. */
    extra: Map<PadButton, PadAction> = emptyMap(),
    onSelect: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val look = highlight(focused, grow = 1.02f)
    val shape = RoundedCornerShape(12.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .scale(look.scale)
            .glow(focused, Accent, shape)
            .selectable(focusFirst, title, { focused = it }, onSelect, actionLabel, extra),
        shape = shape,
        border = BorderStroke(3.dp, look.border),
        colors = CardDefaults.cardColors(containerColor = look.background),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (picture != null) {
                Image(
                    bitmap = picture,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 80.dp, height = 60.dp).clip(RoundedCornerShape(8.dp)),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (badge != null) {
                // A small outlined chip ("PINNED", "FREE", "ON"): only for news, not for what A does.
                Text(
                    text = badge.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                    color = badgeColor,
                    modifier = Modifier
                        .border(1.5.dp, badgeColor.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

/**
 * A small button, such as Edit, Pin, or the ▲ ▼ ✕ next to a mod. [selected] marks the current
 * choice in a group (like the chosen view in Settings) with an accent outline.
 */
@Composable
fun SmallButton(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    focusFirst: Boolean = false,
    actionLabel: String = "Select",
    onSelect: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val look = highlight(focused, grow = 1.06f)
    val accent = Accent
    Card(
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)  // at least a thumb-sized square
            .scale(look.scale)
            .selectable(focusFirst, label, { focused = it }, onSelect, actionLabel),
        border = when {
            focused -> BorderStroke(3.dp, accent)
            selected -> BorderStroke(2.dp, accent.copy(alpha = 0.7f))
            else -> null
        },
        colors = CardDefaults.cardColors(
            containerColor = if (focused) accent else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Box(
            Modifier
                .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    focused -> Color.Black
                    selected -> accent
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

/** A small heading inside a screen, e.g. "LOAD ORDER": spaced-out capitals, like a console menu. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp),
        color = Accent,
        modifier = modifier.padding(top = 8.dp),
    )
}

/**
 * Text in the Doom-style font: screen titles and the names on tiles. Solid white with a soft
 * shadow, which keeps it readable on any picture. (The fiery look belongs to the logo alone:
 * see [BoomLogo].)
 */
@Composable
fun BoomTitle(text: String, modifier: Modifier = Modifier, size: TextUnit = 32.sp) {
    Text(
        text = text,
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            fontFamily = DoomFont,
            fontSize = size,
            color = Color.White,
            shadow = Shadow(color = Color.Black.copy(alpha = 0.6f), offset = Offset(0f, 2f), blurRadius = 8f),
        ),
    )
}

/**
 * The BoomDroid logo: Alex's artwork (branding/boomdroid-logo.png, made smaller by
 * tools/make_logo_assets.py). painterResource loads a picture from res/drawable-nodpi; "nodpi"
 * tells Android not to rescale it per screen density, because we give it a size here.
 * Fit: the whole logo shows, as large as fits in [height], with its shape kept.
 */
@Composable
fun BoomLogo(height: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.boomdroid_wordmark),
        contentDescription = "BoomDroid",
        contentScale = ContentScale.Fit,
        alignment = Alignment.CenterStart,
        modifier = modifier.height(height),
    )
}

/**
 * A game tile for the Cards and Grid views, and for pinned profiles: box-art style, with the
 * name in the Doom font over a gradient in the accent colour. [over] is a small line above
 * the name ("Final Doom"), [footer] one below ("2 profiles"). [dimmed] greys out a game that
 * isn't imported yet.
 */
@Composable
fun GameTile(
    name: String,
    modifier: Modifier = Modifier,
    /** The game's picture (see rememberArt), or null for the plain colour. */
    picture: ImageBitmap? = null,
    over: String? = null,
    footer: String? = null,
    badge: String? = null,
    dimmed: Boolean = false,
    nameSize: TextUnit = 30.sp,
    focusFirst: Boolean = false,
    actionLabel: String = "Open",
    extra: Map<PadButton, PadAction> = emptyMap(),
    onSelect: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val look = highlight(focused, grow = 1.05f)
    val accent = if (dimmed) Grey else Accent
    val shape = RoundedCornerShape(14.dp)
    // With no picture: the accent colour at the top fading to near-black, like a lit wall.
    val plain = Brush.verticalGradient(
        listOf(
            lerp(accent, Color.Black, 0.35f),
            lerp(accent, Color.Black, 0.75f),
            Color(0xFF0E0B09),
        ),
    )
    Box(
        modifier = modifier
            .scale(look.scale)
            // A layer drawn see-through: locked games fade back until the cursor is on them.
            .graphicsLayer { alpha = if (dimmed && !focused) 0.6f else 1f }
            .glow(focused, accent, shape)
            .clip(shape)
            .background(plain)
            .border(BorderStroke(3.dp, if (focused) look.border else accent.copy(alpha = 0.25f)), shape)
            .selectable(focusFirst, name, { focused = it }, onSelect, actionLabel, extra),
    ) {
        if (picture != null) {
            // The picture fills the tile. Crop: scale it to cover the whole tile and cut off
            // what sticks out, so there are no empty bars.
            Image(
                bitmap = picture,
                contentDescription = null,   // decoration: the name is written on the tile
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            // A "scrim": a see-through dark gradient over the bottom of the picture, so the
            // name stays readable on any picture, light or dark.
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.45f to Color.Black.copy(alpha = 0.15f),
                            1f to Color.Black.copy(alpha = 0.9f),
                        ),
                    ),
            )
        }
        // The writing, inset from the edges. matchParentSize: the same size as the tile.
        Box(Modifier.matchParentSize().padding(14.dp)) {
            Column(modifier = Modifier.align(Alignment.BottomStart)) {
                if (over != null) {
                    Text(
                        over.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.5.sp),
                        color = Color.White.copy(alpha = 0.75f),
                    )
                }
                // An empty name (a picture choice in the artwork picker) shows the picture only.
                if (name.isNotEmpty()) BoomTitle(name, size = nameSize)
                if (footer != null) {
                    Text(
                        footer,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (badge != null) {
                Text(
                    badge.uppercase(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dimmed) Color.White else lerp(accent, Color.White, 0.3f),
                )
            }
        }
    }
}

/**
 * A round colour button for the accent picker. [color] null means "Game colours", drawn as a
 * ring of several game colours. [selected] is the current choice.
 */
@Composable
fun ColorSwatch(
    color: Color?,
    selected: Boolean,
    size: Dp = 48.dp,
    focusFirst: Boolean = false,
    onSelect: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val look = highlight(focused, grow = 1.18f)
    val fill = if (color != null) Brush.linearGradient(listOf(color, color))
    else Brush.sweepGradient(listOf(Color(0xFFE5342B), Color(0xFFFFC22E), Color(0xFF6CCB3E), Color(0xFF3D9BFF), Color(0xFFA66CFF), Color(0xFFE5342B)))
    Box(
        modifier = Modifier
            .size(size)
            .scale(look.scale)
            .clip(CircleShape)
            .background(fill)
            .border(
                width = if (focused || selected) 4.dp else 0.dp,
                color = if (focused) Color.White else if (selected) Color.White.copy(alpha = 0.6f) else Color.Transparent,
                shape = CircleShape,
            )
            .selectable(focusFirst, "colour " + (color?.toString() ?: "game"), { focused = it }, onSelect),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Text("✓", style = MaterialTheme.typography.titleLarge, color = Color.Black, fontWeight = FontWeight.Bold)
    }
}

/** How an engine's name appears in the launcher. */
fun engineName(engine: Engine): String = when (engine) {
    Engine.CHOCOLATE_DOOM -> "Chocolate Doom"
    Engine.UZDOOM -> "UZDoom"
    Engine.RAZE -> "Raze"
}
