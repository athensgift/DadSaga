package app.dadsaga.presentation.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.presentation.shared.text
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * What TalkBack hears of home's news (ADR-0100 §9): one node, a polite live region, always there while home is loaded
 * and outside the list, so a title card scrolled away is still heard. 600 ms after [news] arrives (the sheet has gone
 * by then) its text becomes the node's and [onSpoke] marks it heard; 3 s later the node is empty again, so TalkBack
 * reads one change and has nothing to stop on. No `announceForAccessibility`, which Android 16 deprecates.
 */
@Composable
internal fun HomeNews(
    news: SpokenNews?,
    onSpoke: (SpokenNews) -> Unit,
    modifier: Modifier = Modifier,
) {
    var spoken by remember { mutableStateOf<String?>(null) }
    val text by rememberUpdatedState(news?.text?.text())
    val spoke by rememberUpdatedState(onSpoke)
    LaunchedEffect(news) {
        val current = news ?: return@LaunchedEffect
        // Empty first, so the same text twice is still a change TalkBack reads.
        spoken = null
        delay(SPEAK_AFTER)
        spoken = text
        spoke(current)
    }
    LaunchedEffect(spoken) {
        if (spoken == null) return@LaunchedEffect
        delay(KEEP_FOR)
        spoken = null
    }
    // A point, not nothing: TalkBack passes over a node no one can see.
    Box(
        modifier.size(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            spoken?.let { contentDescription = it }
        },
    )
}

/** iOS's wait: a sheet closing has gone, and the news isn't read over its departure. */
private val SPEAK_AFTER = 600.milliseconds

/** Long enough for TalkBack to read the change, short enough that nothing stays for the dad to land on. */
private val KEEP_FOR = 3.seconds
