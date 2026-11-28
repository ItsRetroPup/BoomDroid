package io.github.itsretropup.boomdroid.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.itsretropup.boomdroid.library.Art
import io.github.itsretropup.boomdroid.library.KnownGame
import io.github.itsretropup.boomdroid.library.SteamGridDb
import io.github.itsretropup.boomdroid.ui.components.BoomText
import io.github.itsretropup.boomdroid.ui.components.CardRow
import io.github.itsretropup.boomdroid.ui.components.FocusOnStart
import io.github.itsretropup.boomdroid.ui.components.Hint
import io.github.itsretropup.boomdroid.ui.components.focusOutline
import io.github.itsretropup.boomdroid.ui.components.selectable
import io.github.itsretropup.boomdroid.ui.theme.BoomColors
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the picker is doing, shown in one line under the search box. */
private sealed interface Look {
    data object Searching : Look
    data class Found(val games: List<SteamGridDb.GameHit>, val covers: List<SteamGridDb.CoverChoice>) : Look
    data class Problem(val message: String) : Look
}

/**
 * The hub's "Box art" section: pick this game's cover from the ones people have made on
 * SteamGridDB. It searches for the game's usual name first; the search box lets you look for
 * something else, and A on "Showing covers for" steps through the other games the site found.
 *
 * Picking a cover downloads it into art/steamgriddb/ (the same place automatic downloads go),
 * and "Back to the default" deletes that file. Your own image in art/ always wins, so when you
 * have one the section says so, because a picked cover would otherwise seem to do nothing.
 *
 * @param onTyping the hub must know when the keyboard has B, so B types instead of leaving the hub.
 * @param onChanged the cover changed on disk: the app should read the art again.
 */
@Composable
fun BoxArtSection(
    game: KnownGame,
    root: File,
    onChanged: () -> Unit,
    onTyping: (Boolean) -> Unit,
    setHints: (List<Hint>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf(SteamGridDb.savedKey(context)) }
    var draft by remember { mutableStateOf(SteamGridDb.searchTerm(game)) }
    var term by remember { mutableStateOf(draft) }      // what was last searched for
    var which by remember { mutableIntStateOf(0) }      // which of the found games' covers to show
    var loadedFor by remember { mutableIntStateOf(0) }  // which game's covers [look] holds
    var look by remember { mutableStateOf<Look>(Look.Searching) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableIntStateOf(0) }     // bumps after a change, so "yours" is checked again
    val yours = remember(picked) { Art.yours(root, game) }
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    val focus = { anyFocused = true }

    LaunchedEffect(Unit) { setHints(listOf(Hint("A", "Choose"))) }

    // Asks the site whenever the search words change (and once a key exists).
    // runCatching would swallow a cancellation, so the failure is caught as Failure only.
    LaunchedEffect(apiKey, term) {
        if (apiKey.isBlank()) return@LaunchedEffect
        look = Look.Searching
        which = 0
        loadedFor = 0
        look = try {
            val games = withContext(Dispatchers.IO) { SteamGridDb.searchGames(apiKey, term) }
            if (games.isEmpty()) Look.Problem("SteamGridDB doesn't know \"$term\". Try other words.")
            else Look.Found(games, withContext(Dispatchers.IO) { SteamGridDb.covers(apiKey, games[0].id) })
        } catch (e: SteamGridDb.Failure) {
            Look.Problem(e.message ?: "Something went wrong")
        }
    }
    // Stepping to another matching game loads its covers.
    LaunchedEffect(which) {
        val now = look as? Look.Found ?: return@LaunchedEffect
        if (which == loadedFor) return@LaunchedEffect  // already holds this game's covers
        val hit = now.games.getOrNull(which) ?: return@LaunchedEffect
        look = try {
            now.copy(covers = withContext(Dispatchers.IO) { SteamGridDb.covers(apiKey, hit.id) }).also { loadedFor = which }
        } catch (e: SteamGridDb.Failure) {
            Look.Problem(e.message ?: "Something went wrong")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (apiKey.isBlank()) {
            BoomText("Covers come from steamgriddb.com. Paste your free API key (Preferences, then API) to browse them.", size = 16.sp, color = BoomColors.TextDim, maxLines = 3)
            TextOption(
                "SteamGridDB key", apiKey, placeholder = "Paste your key", secret = true,
                onChange = { apiKey = it.trim(); SteamGridDb.saveKey(context, apiKey) },
                onTyping = onTyping, onFocused = focus, requester = first,
            )
        } else {
            TextOption(
                "Search SteamGridDB", draft, placeholder = "A game's name",
                onChange = { draft = it },
                onTyping = { typing ->
                    onTyping(typing)
                    if (!typing && draft.isNotBlank() && draft != term) term = draft.trim()
                },
                onFocused = focus, requester = first,
            )
            val now = look
            when (now) {
                Look.Searching -> BoomText("Looking…", size = 16.sp, color = BoomColors.TextDim)
                is Look.Problem -> BoomText(now.message, size = 16.sp, color = BoomColors.TextDim, maxLines = 2)
                is Look.Found -> {
                    val hit = now.games.getOrElse(which) { now.games[0] }
                    if (now.games.size > 1) {
                        ListRow(
                            title = "Showing covers for: ${hit.name}",
                            detail = "A for the next match (${which + 1} of ${now.games.size})",
                            requester = null, onFocused = focus,
                            onSelect = { which = (which + 1) % now.games.size },
                        )
                    }
                    if (now.covers.isEmpty()) BoomText("No portrait covers for ${hit.name}.", size = 16.sp, color = BoomColors.TextDim)
                    CardRow(topRoom = 4.dp, verticalAlignment = Alignment.Top, start = 0.dp) {
                        itemsIndexed(now.covers, key = { _, c -> c.url }) { index, cover ->
                            CoverChoiceCard(cover, enabled = !saving, onFocused = focus) {
                                saving = true
                                message = "Saving…"
                                scope.launch {
                                    message = try {
                                        withContext(Dispatchers.IO) { SteamGridDb.download(cover.url, Art.fetchedFile(root, game)) }
                                        picked++
                                        onChanged()
                                        if (Art.yours(root, game) != null) "Saved, but your own image still wins." else "Cover saved."
                                    } catch (e: SteamGridDb.Failure) {
                                        e.message
                                    }
                                    saving = false
                                }
                            }
                        }
                    }
                }
            }
        }
        if (yours != null) {
            BoomText("Your own image (art/${yours.name}) is in use. Remove it to use a SteamGridDB cover.", size = 15.sp, color = BoomColors.Kicker, maxLines = 2)
        }
        if (Art.fetchedFile(root, game).isFile && apiKey.isNotBlank()) {
            ListRow(
                title = "Back to the default",
                detail = "Removes the picked cover",
                requester = null, onFocused = focus,
                onSelect = { Art.fetchedFile(root, game).delete(); picked++; message = "Back to the default."; onChanged() },
            )
        }
        message?.let { BoomText(it, size = 15.sp, color = BoomColors.TextDim) }
    }
    FocusOnStart(first, key = Unit) { anyFocused }
}

/** One cover to choose, 2:3 with a small preview loaded from the site. */
@Composable
private fun CoverChoiceCard(cover: SteamGridDb.CoverChoice, enabled: Boolean, onFocused: () -> Unit, onSelect: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val outline by animateFloatAsState(if (focused) 1f else 0f, tween(160), label = "outline")
    val image: ImageBitmap? by produceState<ImageBitmap?>(null, cover.thumb) {
        value = withContext(Dispatchers.IO) { SteamGridDb.thumbnail(cover.thumb)?.asImageBitmap() }
    }
    Box(
        Modifier
            .width(130.dp)
            .aspectRatio(2f / 3f)
            .focusOutline(outline, corner = 10.dp)
            .selectable(onFocusChange = { focused = it; if (it) onFocused() }, onSelect = { if (enabled) onSelect() })
            .clip(RoundedCornerShape(10.dp))
            .background(BoomColors.Surface),
    ) {
        image?.let { Image(it, contentDescription = null, Modifier.fillMaxWidth(), contentScale = ContentScale.Crop) }
    }
}
