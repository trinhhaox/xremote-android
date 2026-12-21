package vn.xox.xremote.android.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.R
import vn.xox.xremote.android.settings.AppSettings
import vn.xox.xremote.android.settings.PointerMode
import vn.xox.xremote.android.ui.PrimaryButton
import vn.xox.xremote.android.ui.SegmentedPicker
import vn.xox.xremote.android.ui.SubScreen
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.android.ui.theme.Radius
import vn.xox.xremote.android.ui.theme.card

/**
 * The gestures that work on the remote screen, for the chosen pointer mode, each with a moving picture. With
 * [isFirstRun] the screen offers "Skip" and "Got it" under the list; both end in [onDone].
 */
@Composable
fun GestureGuideScreen(isFirstRun: Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { AppSettings.from(context) }
    var mode by remember { mutableStateOf(settings.pointerMode) }
    val gestures = ScreenGesture.available(mode, settings.showsMouse)
    SubScreen(title = stringResource(R.string.guide_title), onBack = onDone) { padding ->
        Column(Modifier.padding(padding).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(300.dp),
                modifier = Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        SegmentedPicker(
                            options = listOf(PointerMode.TRACKPAD to stringResource(R.string.mode_trackpad), PointerMode.TOUCH to stringResource(R.string.mode_touch)),
                            selected = mode,
                            onSelect = { mode = it; settings.pointerMode = it },
                        )
                        Text(
                            stringResource(if (mode == PointerMode.TRACKPAD) R.string.guide_mode_trackpad else R.string.guide_mode_touch),
                            style = IosType.Subheadline,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(gestures, key = { it.name }) { GestureCard(it) }
            }
            if (isFirstRun) {
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PrimaryButton(stringResource(R.string.guide_start), onDone)
                    TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.guide_skip), style = IosType.Subheadline) }
                }
            }
        }
    }
}

@Composable
private fun GestureCard(gesture: ScreenGesture) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.card, RoundedCornerShape(Radius.Card)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GestureScene(gesture, height = 150.dp)
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(gesture.title), style = IosType.Headline)
            Text(stringResource(gesture.detail), style = IosType.Subheadline, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
