package vn.xox.xremote.android.hosts

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import vn.xox.xremote.android.R
import vn.xox.xremote.android.ui.PrimaryButton
import vn.xox.xremote.android.ui.SecondaryButton
import vn.xox.xremote.android.ui.SubScreen
import vn.xox.xremote.android.ui.rememberReduceMotion
import vn.xox.xremote.android.ui.scenes.scanCornersPath
import vn.xox.xremote.android.ui.theme.IosType

/**
 * Scans a QR code with the camera. [onText] receives each decoded text and returns a string resource describing
 * why it was rejected, or null when it was accepted.
 */
@Composable
fun QrScannerScreen(onText: (String) -> Int?, onType: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var refused by remember { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        refused = !it
    }
    LaunchedEffect(hasCamera) { if (hasCamera && !granted) request.launch(Manifest.permission.CAMERA) }

    SubScreen(title = stringResource(R.string.scan_title), onBack = onBack) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                !hasCamera -> Notice(R.string.scan_no_camera, null, onType)
                cameraFailed -> Notice(R.string.scan_camera_failed, null, onType)
                granted -> Viewfinder(onText, onFailure = { cameraFailed = true })
                refused -> PermissionNotice(onAllow = { request.launch(Manifest.permission.CAMERA) }, context = context, onType = onType)
            }
        }
    }
}

@Composable
private fun Viewfinder(onText: (String) -> Int?, onFailure: () -> Unit) {
    var rejected by remember { mutableStateOf<Int?>(null) }
    Box(Modifier.fillMaxSize()) {
        QrCameraPreview(onText = { rejected = onText(it) }, onFailure = onFailure, modifier = Modifier.fillMaxSize())
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp)) {
            ScanFrame()
            Text(
                text = stringResource(rejected ?: R.string.scan_hint),
                modifier = Modifier.background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(horizontal = 16.dp, vertical = 10.dp),
                color = if (rejected != null) Color(0xFFFFB4AB) else Color.White,
                textAlign = TextAlign.Center,
                style = IosType.Subheadline.copy(fontWeight = FontWeight.Medium),
            )
        }
    }
}

/** Where to hold the code: four white corners that breathe slowly. */
@Composable
private fun ScanFrame() {
    val scale = if (rememberReduceMotion()) {
        1f
    } else {
        val value by rememberInfiniteTransition(label = "frame").animateFloat(
            initialValue = 1f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "framePulse",
        )
        value
    }
    Canvas(Modifier.size(240.dp).scale(scale)) {
        val rect = Rect(0f, 0f, size.width, size.height)
        drawPath(scanCornersPath(rect, 46.dp.toPx(), 24.dp.toPx()), Color.White, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun PermissionNotice(onAllow: () -> Unit, context: Context, onType: () -> Unit) {
    Notice(R.string.scan_permission_body, R.string.scan_permission_title, onType) {
        PrimaryButton(stringResource(R.string.scan_allow), onAllow)
        SecondaryButton(stringResource(R.string.scan_open_settings), { openAppSettings(context) })
    }
}

/** A message with its symbol, title and actions, centred like an iOS "content unavailable" screen. */
@Composable
private fun Notice(message: Int, title: Int?, onType: () -> Unit, extra: @Composable () -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(48.dp))
        if (title != null) Text(stringResource(title), style = IosType.Title2, textAlign = TextAlign.Center)
        Text(stringResource(message), style = IosType.Subheadline, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            extra()
            SecondaryButton(stringResource(R.string.scan_type), onType)
        }
    }
}

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}
