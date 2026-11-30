package io.github.itsretropup.boomdroid.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.focusOutline
import io.github.itsretropup.boomdroid.ui.components.selectable
import io.github.itsretropup.boomdroid.ui.theme.BoomColors

/** One plain row in a list: a title and a line of detail, with a focus outline. */
@Composable
internal fun ListRow(
    title: String,
    detail: String,
    requester: FocusRequester?,
    onFocused: () -> Unit,
    onSelect: () -> Unit,
    dashed: Boolean = false,
    value: String = "",
    onX: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
    Column(
        Modifier
            .fillMaxWidth()
            .focusOutline(outline, corner = 12.dp)
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = onSelect, focusRequester = requester, onX = onX)
            .then(
                if (dashed) Modifier.border(2.dp, BoomColors.Text.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                else Modifier.background(BoomColors.Surface, RoundedCornerShape(12.dp)),
            )
            .padding(horizontal = 20.dp, vertical = 13.dp),
    ) {
        if (value.isEmpty()) {
            BoomText(title, size = 18.sp, weight = FontWeight.SemiBold)
        } else {
            // A setting-style row: the title on the left, its current value on the right.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                BoomText(title, size = 18.sp, weight = FontWeight.SemiBold)
                BoomText(value, size = 18.sp, weight = FontWeight.Bold)
            }
        }
        BoomText(detail, Modifier.padding(top = 2.dp), size = 14.sp, color = BoomColors.TextDim, maxLines = 2)
    }
}
