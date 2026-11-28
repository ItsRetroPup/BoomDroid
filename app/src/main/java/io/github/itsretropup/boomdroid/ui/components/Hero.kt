package io.github.itsretropup.boomdroid.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.ui.theme.BoomColors

/**
 * The big banner at the top of the Home and Games tabs. It always describes the item the
 * cursor is on, so moving along the row changes it.
 *
 * @param primary the main action, on a white pill (A).
 * @param secondary the second action, on a see-through pill (X), or null for none.
 */
@Composable
fun Hero(
    kicker: String,
    title: String,
    summary: String,
    primary: Hint,
    secondary: Hint?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .height(262.dp)
            .padding(start = 56.dp, end = 56.dp, top = 34.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BoomText(kicker.uppercase(), size = 15.sp, weight = FontWeight.SemiBold, color = BoomColors.Kicker, letterSpacing = 0.14.em)
        BoomText(title, size = 72.sp, weight = FontWeight.ExtraBold, letterSpacing = (-0.02).em)
        BoomText(summary, size = 19.sp, color = BoomColors.TextDim)
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ButtonPill(primary, filled = true)
            if (secondary != null) ButtonPill(secondary, filled = false)
        }
    }
}

/**
 * A pill that shows a button and its action, like "(A) Play". It is a reminder of what the
 * button does, not something you move the cursor onto.
 */
@Composable
private fun ButtonPill(hint: Hint, filled: Boolean) {
    val pill = if (filled) BoomColors.Text else BoomColors.Text.copy(alpha = 0.14f)
    val text = if (filled) BoomColors.OnWhite else BoomColors.Text
    Row(
        Modifier
            .background(pill, RoundedCornerShape(24.dp))
            .padding(horizontal = 22.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The little round button badge: inverted colours of the pill.
        Row(
            Modifier
                .size(22.dp)
                .background(if (filled) BoomColors.OnWhite else Color.White.copy(alpha = 0.9f), CircleShape),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoomText(hint.button, size = 12.sp, weight = FontWeight.Bold, color = if (filled) Color.White else BoomColors.OnWhite)
        }
        BoomText(hint.action, weight = if (filled) FontWeight.Bold else FontWeight.SemiBold, color = text)
    }
}
