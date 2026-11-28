package io.github.itsretropup.boomdroid.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.ui.theme.BoomColors

/** One entry in the hint bar: a button name and what it does here, e.g. "A" + "Play". */
data class Hint(val button: String, val action: String)

/**
 * The bar along the bottom that says what each button does on THIS screen.
 * Each screen passes its own list, so the hints are always true.
 */
@Composable
fun HintBar(hints: List<Hint>, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(horizontal = 56.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (hint in hints) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BoomText(hint.button, size = 16.sp, weight = FontWeight.Bold)
                BoomText(hint.action, size = 16.sp, color = BoomColors.TextDim)
            }
        }
    }
}
