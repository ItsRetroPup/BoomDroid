package io.github.itsretropup.boomdroid.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
/** How many matching games' covers are mixed into one row. */
private const val MAX_GAMES = 5

private sealed interface Look {
    data object Searching : Look
    data class Found(val games: List<SteamGridDb.GameHit>, val covers: List<SteamGridDb.CoverChoice>) : Look
    data class Problem(val message: String) : Look
}

/**
 * The box art step of the profile wizard: pick the profile's cover from the ones people have
 * made on SteamGridDB, or use an image from this device. The search box starts empty and looks
 * for [usual] (the game's usual name) until you type something; covers from every game the
 * words match are shown together.
 *
 * A pick is saved to [target] (art/profiles/<id>.jpg), and "Back to the default" deletes that
 * file, so the profile shows its game's art again.
 *
 * @param onTyping the wizard must know when the keyboard has B, so B types instead of going back a step.
 * @param onChanged the cover file changed: the wizard shows the new preview and the app reads the art again.
 */
@Composable
fun BoxArtSection(
    usual: String,
    target: File,
    onChanged: () -> Unit,
    onTyping: (Boolean) -> Unit,
    setHints: (List<Hint>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf(SteamGridDb.savedKey(context)) }
    var draft by remember { mutableStateOf("") }        // the box starts empty
    var term by remember { mutableStateOf(usual) }      // what is searched: the usual name until you type something
    var look by remember { mutableStateOf<Look>(Look.Searching) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableIntStateOf(0) }     // bumps after a change, so "Back to the default" appears or goes
    val hasOwn = remember(picked) { target.isFile }
    // "Use an image from this device": Android's file picker hands back an address (a Uri) only it
    // can open, so we copy what it points at into the cover file.
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            message = try {
                withContext(Dispatchers.IO) {
                    target.parentFile?.mkdirs()
                    val partial = File(target.parentFile, "${target.name}.partial")
                    val input = context.contentResolver.openInputStream(uri) ?: error("can't open it")
                    input.use { source -> partial.outputStream().use { source.copyTo(it) } }
                    // Check it really is a picture before it replaces anything.
                    val ok = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        .also { android.graphics.BitmapFactory.decodeFile(partial.path, it) }.outWidth > 0
                    if (!ok) { partial.delete(); error("that isn't a picture") }
                    if (!partial.renameTo(target)) { partial.delete(); error("couldn't save it") }
                }
                picked++
                onChanged()
                "Image saved."
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                "Couldn't use that image: ${e.message}"
            }
        }
    }
    val first = remember { FocusRequester() }
    var anyFocused by remember { mutableStateOf(false) }
    val focus = { anyFocused = true }

    LaunchedEffect(Unit) { setHints(listOf(Hint("A", "Choose"))) }

    // Asks the site whenever the search words change (and once a key exists). Covers from every
    // game the words match are shown together, like a normal search: the site files covers under
    // games, so "plutonia" gives the covers of every game with that name in it.
    // Only Failure is caught: catching everything would swallow the cancellation that
    // LaunchedEffect uses when the words change again.
    LaunchedEffect(apiKey, term) {
        if (apiKey.isBlank()) return@LaunchedEffect
        look = Look.Searching
        look = try {
            val (games, covers) = withContext(Dispatchers.IO) {
                val games = SteamGridDb.exactFirst(SteamGridDb.searchGames(apiKey, term), term).take(MAX_GAMES)
                games to games.flatMap { SteamGridDb.covers(apiKey, it.id) }.distinctBy { it.url }
            }
            if (games.isEmpty()) Look.Problem("SteamGridDB found nothing for \"$term\". Try other words.")
            else Look.Found(games, covers)
        } catch (e: SteamGridDb.Failure) {
            Look.Problem(e.message ?: "Something went wrong")
        }
    }

    // Scrolls up and down, because the search, the covers and the two rows can be taller than the screen.
    Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (apiKey.isBlank()) {
            BoomText("Covers come from steamgriddb.com. Paste your free API key (Preferences, then API) to browse them.", size = 16.sp, color = BoomColors.TextDim, maxLines = 3)
            TextOption(
                "SteamGridDB key", apiKey, placeholder = "Paste your key", secret = true,
                onChange = { apiKey = it.trim(); SteamGridDb.saveKey(context, apiKey) },
                onTyping = onTyping, onFocused = focus, requester = first,
            )
        } else {
            TextOption(
                "Search SteamGridDB", draft, placeholder = "Searching for $usual. Type to look for something else",
                onChange = { draft = it },
                onTyping = { typing ->
                    onTyping(typing)
                    // Finished typing: search for the words, or go back to the usual name if the box is empty.
                    if (!typing) (draft.trim().ifEmpty { usual }).let { if (it != term) term = it }
                },
                onFocused = focus, requester = first,
            )
            val now = look
            when (now) {
                Look.Searching -> BoomText("Looking…", size = 16.sp, color = BoomColors.TextDim)
                is Look.Problem -> BoomText(now.message, size = 16.sp, color = BoomColors.TextDim, maxLines = 2)
                is Look.Found -> {
                    BoomText(
                        "Covers from: " + now.games.joinToString(", ") { it.name },
                        size = 15.sp, color = BoomColors.TextDim, maxLines = 2,
                    )
                    if (now.covers.isEmpty()) BoomText("No portrait covers found.", size = 16.sp, color = BoomColors.TextDim)
                    CardRow(topRoom = 4.dp, verticalAlignment = Alignment.Top, start = 0.dp) {
                        itemsIndexed(now.covers, key = { _, c -> c.url }) { index, cover ->
                            CoverChoiceCard(cover, enabled = !saving, onFocused = focus) {
                                saving = true
                                message = "Saving…"
                                scope.launch {
                                    message = try {
                                        withContext(Dispatchers.IO) { SteamGridDb.download(cover.url, target) }
                                        picked++
                                        onChanged()
                                        "Cover saved."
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
        ListRow(
            title = "Use an image from this device",
            detail = "A PNG, JPG or WEBP. Tall (2:3) pictures fit best",
            requester = null, onFocused = focus,
            onSelect = { pickImage.launch(arrayOf("image/*")) },
        )
        if (hasOwn) {
            ListRow(
                title = "Back to the default",
                detail = "Uses the game's art again",
                requester = null, onFocused = focus,
                onSelect = { target.delete(); picked++; message = "Back to the default."; onChanged() },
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
