package app.cineradar.update

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { UpdateScreen { finish() } }
    }
}

@Composable
private fun UpdateScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("Checking GitHub for a newer build...") }
    var release by remember { mutableStateOf<UpdateChecker.Release?>(null) }
    var checking by remember { mutableStateOf(true) }

    fun downloadAndInstall(item: UpdateChecker.Release) {
        scope.launch {
            checking = true
            try {
                status = "Downloading update into temporary app storage..."
                val apk = UpdateChecker.downloadApk(context, item)
                UpdateChecker.openInstaller(context, apk)
                status = "Download complete. Confirm Install on Android's screen."
            } catch (error: Exception) {
                status = error.message ?: "Could not prepare the update. Please try again."
                UpdateChecker.cleanupStagedApks(context)
            } finally {
                checking = false
            }
        }
    }

    val installPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (UpdateChecker.canRequestInstallPermission(context)) {
            release?.let(::downloadAndInstall)
        } else {
            status = "Allow CineRadar to install updates from this source, then try again."
        }
    }

    fun beginUpdate(item: UpdateChecker.Release) {
        if (!UpdateChecker.canRequestInstallPermission(context)) {
            status = "Allow CineRadar to install updates. This is a one-time Android setting."
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
            installPermissionLauncher.launch(intent)
        } else {
            downloadAndInstall(item)
        }
    }

    fun checkForUpdates() {
        UpdateChecker.cleanupStagedApks(context)
        scope.launch {
            checking = true
            release = null
            when (val outcome = UpdateChecker.check(context)) {
                is UpdateChecker.Outcome.Available -> {
                    val item = outcome.release
                    status = "Build " + item.versionCode + " is available (" +
                        (item.sizeBytes / 1_000_000) + " MB). You have build " +
                        UpdateChecker.installedCode(context) + "."
                    release = item
                }
                is UpdateChecker.Outcome.UpToDate -> {
                    status = "You are using the latest build (" +
                        UpdateChecker.installedCode(context) + ")."
                }
                is UpdateChecker.Outcome.Error -> {
                    status = outcome.message
                }
            }
            checking = false
        }
    }

    LaunchedEffect(Unit) { checkForUpdates() }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = P.Background,
            surface = P.Surface,
            primary = P.Magenta
        ),
        typography = CineType.Typography
    ) {
        Box(Modifier.fillMaxSize().background(P.Background)) {
            Column(
                Modifier.fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "APP UPDATES",
                    color = P.Saffron,
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    "CineRadar " + UpdateChecker.installedName(context) +
                        " · build " + UpdateChecker.installedCode(context),
                    color = P.TextPrimary,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    status,
                    color = P.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )

                if (checking) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                val latest = release
                if (latest != null) {
                    Button(
                        enabled = !checking,
                        onClick = { beginUpdate(latest) }
                    ) {
                        Text("DOWNLOAD AND INSTALL UPDATE")
                    }
                }

                Text(
                    "The update is stored temporarily inside CineRadar, not in Downloads. Android will ask you to confirm the update. The temporary APK is removed after a successful update.",
                    color = P.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )

                OutlinedButton(
                    enabled = !checking,
                    onClick = { checkForUpdates() }
                ) {
                    Text("CHECK AGAIN")
                }

                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClose) {
                    Text("BACK", color = P.Magenta)
                }
            }
        }
    }
}

/** Main-screen card: shows update status and opens the safe update-check screen. */
@Composable
fun UpdateCard(tick: Int) {
    val context = LocalContext.current
    val pending = remember(tick) { UpdateChecker.pending(context) }
    val status = remember(tick) { UpdateChecker.status(context) }

    Card(
        shape = S.Card,
        colors = CardDefaults.cardColors(containerColor = P.Surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "APP UPDATES",
                color = P.Saffron,
                style = MaterialTheme.typography.labelLarge
            )
            Text(
                "Version " + UpdateChecker.installedName(context) +
                    " · build " + UpdateChecker.installedCode(context),
                color = P.TextPrimary,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                if (pending != null) {
                    "New build " + pending.versionCode + " is available."
                } else {
                    "CineRadar checks for new builds and notifies you when one is available."
                },
                color = if (pending != null) P.Magenta else P.TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            if (status.isNotBlank()) {
                Text(
                    status,
                    color = P.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Button(
                onClick = {
                    context.startActivity(Intent(context, UpdateActivity::class.java))
                }
            ) {
                Text(if (pending != null) "VIEW UPDATE" else "CHECK FOR UPDATES")
            }
        }
    }
}
