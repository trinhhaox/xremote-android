package vn.xox.xremote.android.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.R
import vn.xox.xremote.android.tailscale.TailscaleControl
import vn.xox.xremote.android.tailscale.TailscaleState
import vn.xox.xremote.android.ui.SegmentedPicker
import vn.xox.xremote.android.ui.SubScreen

private const val SUPPORT_URL = "https://zalo.me/3972600953931944918"

@Composable
fun SettingsScreen(
    settings: AppSettings,
    tailscale: TailscaleControl,
    onGuide: () -> Unit,
    onTailscaleHelp: () -> Unit,
    onBack: () -> Unit,
) {
    SubScreen(title = stringResource(R.string.settings_title), onBack = onBack) { padding ->
        Row(Modifier.padding(padding).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalArrangement = Arrangement.Center) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(bottom = 24.dp)) {
                ControlSection(settings, onGuide)
                ConnectionSection(tailscale, onTailscaleHelp)
                VideoSection(settings)
                ClipboardSection(settings)
                LanguageSection()
                AboutSection()
            }
        }
    }
}

@Composable
private fun ControlSection(settings: AppSettings, onGuide: () -> Unit) {
    var mode by remember { mutableStateOf(settings.pointerMode) }
    var speed by remember { mutableFloatStateOf(settings.pointerSpeed) }
    var showsMouse by remember { mutableStateOf(settings.showsMouse) }
    val colors = MaterialTheme.colorScheme
    val rows = buildList<@Composable () -> Unit> {
        add {
            ContentRow {
                SegmentedPicker(
                    listOf(PointerMode.TRACKPAD to stringResource(R.string.mode_trackpad), PointerMode.TOUCH to stringResource(R.string.mode_touch)),
                    mode,
                    { mode = it; settings.pointerMode = it },
                )
            }
        }
        if (mode == PointerMode.TRACKPAD) {
            add {
                ContentRow {
                    IconLabel(stringResource(R.string.pointer_speed), Icons.Default.Speed)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, tint = colors.onSurfaceVariant)
                        Slider(
                            value = speed,
                            onValueChange = { speed = it },
                            onValueChangeFinished = { settings.pointerSpeed = speed },
                            valueRange = AppSettings.SPEED_RANGE,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = colors.primary),
                        )
                        Icon(Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = null, tint = colors.onSurfaceVariant)
                    }
                }
            }
        }
        add { SwitchRow(stringResource(R.string.virtual_mouse), Icons.Default.Mouse, showsMouse) { showsMouse = it; settings.showsMouse = it } }
        add { LinkRow(stringResource(R.string.guide_title), Icons.Default.PanTool, chevron = true, onClick = onGuide) }
    }
    SettingsSection(stringResource(R.string.section_control), null, *rows.toTypedArray())
}

@Composable
private fun ConnectionSection(tailscale: TailscaleControl, onHelp: () -> Unit) {
    val title = if (tailscale.state == TailscaleState.MISSING) R.string.tailscale_install else R.string.tailscale_toggle
    SettingsSection(
        stringResource(R.string.section_connection), null,
        { LinkRow(stringResource(title), Icons.Default.Hub, onClick = onHelp) },
    )
}

@Composable
private fun VideoSection(settings: AppSettings) {
    var quality by remember { mutableStateOf(settings.quality) }
    var fps by remember { mutableIntStateOf(settings.fps) }
    var codec by remember { mutableStateOf(settings.codec) }
    var sound by remember { mutableStateOf(settings.isSoundOn) }
    val automatic = stringResource(R.string.common_automatic)
    SettingsSection(
        stringResource(R.string.section_video), stringResource(R.string.video_footer),
        {
            PickerRow(
                stringResource(R.string.quality), Icons.Default.HighQuality,
                listOf(QualityChoice.AUTOMATIC to automatic, QualityChoice.HIGH to stringResource(R.string.quality_high), QualityChoice.DATA_SAVER to stringResource(R.string.quality_saver)),
                quality,
            ) { quality = it; settings.quality = it }
        },
        {
            PickerRow(stringResource(R.string.fps), Icons.Default.Movie, AppSettings.FPS_CHOICES.map { it to it.toString() }, fps) { fps = it; settings.fps = it }
        },
        {
            PickerRow(
                stringResource(R.string.codec), Icons.Default.Memory,
                listOf(CodecChoice.AUTOMATIC to automatic, CodecChoice.H264 to "H.264", CodecChoice.H265 to "H.265"),
                codec,
            ) { codec = it; settings.codec = it }
        },
        { SwitchRow(stringResource(R.string.sound), Icons.AutoMirrored.Filled.VolumeUp, sound) { sound = it; settings.isSoundOn = it } },
    )
}

@Composable
private fun ClipboardSection(settings: AppSettings) {
    var copies by remember { mutableStateOf(settings.copiesClipboard) }
    SettingsSection(
        stringResource(R.string.section_clipboard), stringResource(R.string.clipboard_footer),
        { SwitchRow(stringResource(R.string.clipboard_toggle), Icons.Default.ContentPaste, copies) { copies = it; settings.copiesClipboard = it } },
    )
}

@Composable
private fun LanguageSection() {
    var language by remember { mutableStateOf(AppLanguage.current()) }
    SettingsSection(
        stringResource(R.string.section_language), null,
        {
            PickerRow(
                stringResource(R.string.section_language), Icons.Default.Public,
                listOf(
                    AppLanguage.SYSTEM to stringResource(R.string.language_system),
                    AppLanguage.VIETNAMESE to stringResource(R.string.language_vietnamese),
                    AppLanguage.ENGLISH to stringResource(R.string.language_english),
                ),
                language,
            ) { language = it; it.apply() }
        },
    )
}

@Composable
private fun AboutSection() {
    val context = LocalContext.current
    SettingsSection(
        null, null,
        { LinkRow(stringResource(R.string.support_zalo), Icons.Default.Forum, onClick = { openUrl(context, SUPPORT_URL) }) },
        { LinkRow(stringResource(R.string.version), Icons.Default.Info, detail = versionName(context)) },
    )
}

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // No browser installed; there is nothing else to open the link with.
    }
}

private fun versionName(context: Context): String =
    try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    } catch (_: PackageManager.NameNotFoundException) {
        ""
    }
