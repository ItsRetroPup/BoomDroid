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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.itsretropup.boomdroid.R
import io.github.itsretropup.boomdroid.ui.Tab
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import java.util.Date
import kotlinx.coroutines.delay

/** The strip across the top: logo on the left, tabs in the middle, clock and battery on the right. */
@Composable
fun TopBar(selected: Tab) {
    // A Box lets three things share one space; each is pinned to its own side with align().
    // That keeps the tabs exactly centred however wide the logo or the clock is.
    Box(
        Modifier
            .fillMaxWidth()
            .height(72.dp)
            .padding(horizontal = 56.dp),
    ) {
        BoomLogo(Modifier.align(Alignment.CenterStart))
        TabSwitcher(selected, Modifier.align(Alignment.Center))
        StatusText(Modifier.align(Alignment.CenterEnd))
    }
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
            .height(72.dp)
            .padding(horizontal = 56.dp),
    ) {
        Row(Modifier.align(Alignment.CenterStart), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BoomLogo(height = 34.dp)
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
fun BoomLogo(modifier: Modifier = Modifier, height: Dp = 40.dp) {
    Image(painterResource(R.drawable.boomdroid_wordmark), contentDescription = "BoomDroid", modifier.height(height))
}

/**
 * The "Home | Games" pill. The selected tab is a white pill with dark text.
 * It only SHOWS the tab; LB and RB change it (see BoomDroidApp), so it never takes focus.
 */
@Composable
private fun TabSwitcher(selected: Tab, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(BoomColors.Surface, RoundedCornerShape(24.dp))
            .padding(5.dp),
    ) {
        // Tab.entries: every value of the enum, in order.
        for (tab in Tab.entries) {
            val isSelected = tab == selected
            BoomText(
                tab.label,
                Modifier
                    .background(if (isSelected) BoomColors.Text else Color.Transparent, RoundedCornerShape(20.dp))
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                weight = FontWeight.SemiBold,
                color = if (isSelected) BoomColors.OnWhite else BoomColors.TextDim,
            )
        }
    }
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
