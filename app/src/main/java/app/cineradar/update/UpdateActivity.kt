package app.cineradar.update

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.cineradar.ui.CinePalette as P
import app.cineradar.ui.CineShapes as S
import app.cineradar.ui.CineType
import kotlinx.coroutines.launch

class UpdateActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { UpdateScreen(resumeTick) { finish() } }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}

@Composable
private fun UpdateScreen(resumeTick: Int, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("Checking GitHub for a newer build...") }
    var release by remember { mutableStateOf<UpdateChecker.Release?>(null) }
    var progress by remember { mutableFloatStateOf(-1f) }
    var busy by remember { mutableStateOf(false) }
    var auto by remember { mutableStateOf(UpdateChecker.autoEnabled(ctx)) }
    val canInstall = remember(resumeTick) { ctx.packageManager.canRequestPackageInstalls() }
    val lastResult = remember(resumeTick) { UpdateChecker.status(ctx) }

    LaunchedEffect(Unit) {
        when (val o = UpdateChecker.check(ctx)) {
            is UpdateChecker.Outcome.Available -> {
                release = o.release
                status = "Build " + o.release.versionCode + " is ready (" + (o.release.sizeBytes / 1_000_000) +
                    " MB). You have build " + UpdateChecker.installedCode(ctx) + "."
            }
            is UpdateChecker.Outcome.UpToDate ->
                status = "You are on the latest build (" + UpdateChecker.installedCode(ctx) + ")."
            is UpdateChecker.Outcome.Error -> status = o.message
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(background = P.Background, surface = P.Surface, primary = P.Magenta), typography = CineType.Typography) {
        Box(Modifier.fillMaxSize().background(P.Background)) {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("APP UPDATE", color = P.Saffron, style = MaterialTheme.typography.labelLarge)
                Text(
                    "CineRadar " + UpdateChecker.installedName(ctx) + " (build " + UpdateChecker.installedCode(ctx) + ")",
                    color = P.TextPrimary, style = MaterialTheme.typography.titleLarge
                )
                Text(status, color = P.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                if (progress >= 0f) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())

                val rel = release
                if (!canInstall) {
                    Text(
                        "Allow CineRadar to install app updates. Android asks you to grant this permission once, even when no update is pending.",
                        color = P.TextPrimary, style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = {
                        ctx.startActivity(
                            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName))
                        )
                    }) { Text("ALLOW INSTALLS") }
                }
                if (rel != null && canInstall) {
                    Button(enabled = !busy, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                status = "Downloading build " + rel.versionCode + "..."
                                val apk = UpdateInstaller.download(ctx, rel) { d, t ->
                                    progress = if (t > 0) d.toFloat() / t else -1f
                                }
                                progress = -1f
                                status = "Installing... If Android asks, tap Update."
                                UpdateInstaller.install(ctx, apk)
                            } catch (e: Exception) {
                                status = "Failed: " + (e.message ?: e.javaClass.simpleName)
                            }
                            busy = false
                        }
                    }) { Text(if (busy) "WORKING..." else "UPDATE NOW") }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = auto, onCheckedChange = { auto = it; UpdateChecker.setAuto(ctx, it) })
                    Spacer(Modifier.width(10.dp))
                    Text("Install new builds automatically on Wi-Fi", color = P.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                }
                if (lastResult.isNotBlank()) Text(lastResult, color = P.TextSecondary, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onClose) { Text("BACK", color = P.Magenta) }
            }
        }
    }
}

/** Small card for the main screen: shows the version and opens the update screen. */
@Composable
fun UpdateCard(tick: Int) {
    val ctx = LocalContext.current
    val pending = remember(tick) { UpdateChecker.pending(ctx) }
    val status = remember(tick) { UpdateChecker.status(ctx) }
    Card(shape = S.Card, colors = CardDefaults.cardColors(containerColor = P.Surface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("APP UPDATES", color = P.Saffron, style = MaterialTheme.typography.labelLarge)
            Text(
                "Version " + UpdateChecker.installedName(ctx) + " · build " + UpdateChecker.installedCode(ctx),
                color = P.TextPrimary, style = MaterialTheme.typography.titleMedium
            )
            Text(
                if (pending != null) "New build " + pending.versionCode + " is ready to install."
                else "CineRadar checks GitHub every few hours and can install new builds by itself.",
                color = if (pending != null) P.Magenta else P.TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            if (status.isNotBlank()) Text(status, color = P.TextSecondary, style = MaterialTheme.typography.bodySmall)
            Button(onClick = { ctx.startActivity(Intent(ctx, UpdateActivity::class.java)) }) {
                Text(if (pending != null) "UPDATE NOW" else "CHECK FOR UPDATES")
            }
        }
    }
}
