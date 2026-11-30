package io.github.itsretropup.boomdroid.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.ui.theme.BoomColors

/**
 * The big banner at the top of the launcher. It always describes the item the
 * cursor is on, so moving along the row changes it.
 *
 * It used to carry "Play" and "Manage" button pills; they repeated the hint bar at the bottom,
 * so they were removed.
 */
@Composable
fun Hero(
    kicker: String,
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .height(236.dp)
            .padding(start = 56.dp, end = 56.dp, top = 34.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BoomText(kicker.uppercase(), size = 15.sp, weight = FontWeight.SemiBold, color = BoomColors.Kicker, letterSpacing = 0.14.em)
        BoomText(title, size = 72.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
        BoomText(summary, size = 19.sp, color = BoomColors.TextDim)
    }
}
