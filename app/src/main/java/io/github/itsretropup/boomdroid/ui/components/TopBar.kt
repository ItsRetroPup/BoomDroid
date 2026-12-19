package io.github.itsretropup.boomdroid.ui.components

import android.content.Context
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.R
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import java.util.Date
import kotlinx.coroutines.delay

/**
 * The strip across the top: logo on the left, clock and battery on the right.
 *
 * On Home it also has Games and Settings buttons for touch ([onGames], [onSettings]). They
 * answer taps only and never take the controller's cursor: the pad already has Select and
 * Start for them, and a cursor that could wander up here would get lost above the cards.
 */
@Composable
fun TopBar(onGames: (() -> Unit)? = null, onSettings: (() -> Unit)? = null) {
    // A Box lets three things share one space; each is pinned to its own side with align().
    // That keeps the tabs exactly centred however wide the logo or the clock is.
    Box(
        Modifier
            .fillMaxWidth()
            .height(LogoSize.HomeBar)
            .padding(horizontal = 56.dp),
    ) {
        BoomLogo(Modifier.align(Alignment.CenterStart), height = LogoSize.Home)
        Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
            onGames?.let { TapPill("Games", it) }
            onSettings?.let { TapPill("Settings", it) }
            StatusText()
        }
    }
}

/**
 * A small rounded button that only answers taps. pointerInput with detectTapGestures listens
 * for a tap without making the button focusable (clickable would, and the D-pad could land on it).
 */
@Composable
private fun TapPill(label: String, onTap: () -> Unit) {
    BoomText(
        label,
        Modifier
            .background(BoomColors.Surface, RoundedCornerShape(18.dp))
            .pointerInput(onTap) { detectTapGestures { onTap() } }
            .padding(horizontal = 18.dp, vertical = 8.dp),
        weight = FontWeight.SemiBold,
    )
}

/**
 * The top strip inside a game: the logo, then where you are ("Doom II · New profile"), with
 * the clock and battery on the right. The last crumb is white, the rest dim.
 */
@Composable
fun CrumbBar(crumbs: List<String>) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(96.dp)
            .padding(horizontal = 56.dp),
    ) {
        Row(Modifier.align(Alignment.CenterStart), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BoomLogo(height = LogoSize.Editor)
            crumbs.forEachIndexed { index, crumb ->
                val last = index == crumbs.lastIndex
                BoomText("·", color = BoomColors.TextDim)
                BoomText(crumb, weight = if (last) FontWeight.SemiBold else FontWeight.Normal, color = if (last) BoomColors.Text else BoomColors.TextDim)
            }
        }
        StatusText(Modifier.align(Alignment.CenterEnd))
    }
}

/**
 * The BOOMDROID wordmark (a picture: res/drawable-nodpi/boomdroid_wordmark.webp).
 * painterResource loads a picture from the app's resources; setting only the height lets the
 * width follow the picture's own shape. contentDescription is what a screen reader says.
 */
@Composable
fun BoomLogo(modifier: Modifier = Modifier, height: Dp = LogoSize.Home) {
    Image(painterResource(R.drawable.boomdroid_wordmark), contentDescription = "BoomDroid", modifier.height(height))
}

/**
 * The clock and battery level. Both are read again every 20 seconds.
 *
 * LaunchedEffect starts a coroutine (a small background job) when this appears on screen,
 * and cancels it when it disappears, so the loop can't run forever by mistake.
 */
@Composable
private fun StatusText(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var time by remember { mutableStateOf(clockText(context)) }
    var battery by remember { mutableIntStateOf(batteryPercent(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            time = clockText(context)
            battery = batteryPercent(context)
            delay(20_000)
        }
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        BoomText(time, weight = FontWeight.Medium, color = BoomColors.TextDim)
        BoomText("$battery%", weight = FontWeight.Medium, color = BoomColors.TextDim)
    }
}

/** "15:30", or "3:30 PM" if the device is set to a 12-hour clock. */
private fun clockText(context: Context): String =
    DateFormat.getTimeFormat(context).format(Date())

/** The battery charge from 0 to 100, asked from Android's BatteryManager service. */
private fun batteryPercent(context: Context): Int {
    val manager = context.getSystemService(BatteryManager::class.java)
    return manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
}

/**
 * Every size the BOOMDROID logo is drawn at, in one place (milestone T4). They used to be
 * numbers scattered over five files, which is how they drifted apart; now each screen asks for
 * its size by name, and making the logo bigger or smaller is a one-line change here.
 *
 * T4 made them all 50% bigger. Will the picture stay sharp? The wordmark is 900 x 347 pixels,
 * and on the Thor 1 dp is about 1.5 pixels, so even the 220 dp welcome logo is about 330 pixels
 * tall: still just inside the picture's 347. Anything bigger would need a fresh export of the
 * original artwork.
 */
object LogoSize {
    /** Home's top bar (the bar itself grows to [HomeBar] to fit it). */
    val Home = 96.dp
    val HomeBar = 128.dp
    /** The profile editor's bar, next to the crumbs ("Doom II · New profile"). It fits the 96 dp bar. */
    val Editor = 76.dp
    val Settings = 108.dp
    /** The loading screen while a game starts. */
    val Loading = 144.dp
    /** The setup wizard: big on the welcome page, smaller on the steps after it. */
    val WizardWelcome = 220.dp
    val Wizard = 120.dp
    /** The in-game pause menu draws in its own "design units" (see InGameMenu), not dp. */
    const val PAUSE_MENU_UNITS = 84
}
