/*
 * Lyra - Open Source Music Client
 * Licensed Under GPL-3.0
 */

package com.nikhil.yt.ui.screens.settings

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import com.nikhil.yt.BuildConfig
import com.nikhil.yt.R
import com.nikhil.yt.constants.EnableUpdateNotificationKey
import com.nikhil.yt.constants.UpdateDownloadIdKey
import com.nikhil.yt.ui.component.IconButton
import com.nikhil.yt.ui.component.PreferenceGroupTitle
import com.nikhil.yt.ui.component.SwitchPreference
import com.nikhil.yt.ui.component.VeluneLoader
import com.nikhil.yt.ui.utils.backToMain
import com.nikhil.yt.utils.UpdateNotificationManager
import com.nikhil.yt.utils.Updater
import com.nikhil.yt.utils.normalizeVersion
import com.nikhil.yt.utils.rememberPreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private enum class DownloadStatus {
    IDLE, DOWNLOADING, DOWNLOADED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val downloadManager = remember { context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager }

    val (enableUpdateNotification, onEnableUpdateNotificationChange) = rememberPreference(
        EnableUpdateNotificationKey,
        defaultValue = false
    )
    val (persistedDownloadId, setPersistedDownloadId) = rememberPreference(
        UpdateDownloadIdKey,
        defaultValue = -1L
    )

    var latestVersion by remember { mutableStateOf<String?>(null) }
    var releaseNotes by remember { mutableStateOf<String?>(null) }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var downloadId by remember { mutableLongStateOf(persistedDownloadId) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadStatus by remember { mutableStateOf(DownloadStatus.IDLE) }
    var latestReleaseInfo by remember { mutableStateOf<com.nikhil.yt.utils.ReleaseInfo?>(null) }

    LaunchedEffect(persistedDownloadId) {
        if (downloadId == -1L && persistedDownloadId != -1L) {
            downloadId = persistedDownloadId
        }
    }

    val currentVersion = BuildConfig.VERSION_NAME

    fun checkUpdates(forceRefresh: Boolean = false) {
        coroutineScope.launch {
            isCheckingUpdates = true
            Updater.checkForUpdate(force = forceRefresh)
                .onSuccess { result ->
                    latestVersion = result.latestVersion
                    releaseNotes = result.latestRelease?.body
                    latestReleaseInfo = result.latestRelease
                }
                .onFailure { exception ->
                    android.widget.Toast.makeText(
                        context,
                        "Failed to check updates: ${exception.localizedMessage}",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            isCheckingUpdates = false
        }
    }

    fun startDownload() {
        val file = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Lyra-Update.apk")
        if (file.exists()) {
            file.delete()
        }

        val url = Updater.getLatestDownloadUrl()
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("Lyra Update")
            .setDescription("Downloading Lyra $latestVersion")
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Lyra-Update.apk")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        downloadId = downloadManager.enqueue(request)
        setPersistedDownloadId(downloadId)
        downloadStatus = DownloadStatus.DOWNLOADING
    }

    fun installUpdate() {
        try {
            val uri = downloadManager.getUriForDownloadedFile(downloadId) ?: run {
                val file = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Lyra-Update.apk")
                if (file.exists()) {
                    FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
                } else {
                    null
                }
            }

            if (uri != null) {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } else {
                android.widget.Toast.makeText(context, "Update APK not found", android.widget.Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            android.widget.Toast.makeText(context, "Failed to open installer: ${e.localizedMessage}", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    // Restore and Monitor download progress
    LaunchedEffect(downloadId) {
        if (downloadId != -1L) {
            var isMonitoring = true
            while (isMonitoring) {
                val query = DownloadManager.Query().setFilterById(downloadId)
                val cursor = downloadManager.query(query)
                if (cursor.moveToFirst()) {
                    val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        downloadStatus = DownloadStatus.DOWNLOADED
                        downloadProgress = 1f
                        isMonitoring = false
                    } else if (status == DownloadManager.STATUS_FAILED) {
                        downloadStatus = DownloadStatus.IDLE
                        downloadId = -1L
                        setPersistedDownloadId(-1L)
                        isMonitoring = false
                    } else {
                        downloadStatus = DownloadStatus.DOWNLOADING
                        val downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                        if (total > 0) {
                            downloadProgress = downloaded.toFloat() / total
                        }
                    }
                } else {
                    // Task not found in DownloadManager (e.g. cancelled by user from notifications)
                    downloadStatus = DownloadStatus.IDLE
                    downloadId = -1L
                    setPersistedDownloadId(-1L)
                    isMonitoring = false
                }
                cursor.close()
                if (isMonitoring) delay(500)
            }
        }
    }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
                if (id == downloadId) {
                    downloadStatus = DownloadStatus.DOWNLOADED
                }
            }
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Context.RECEIVER_NOT_EXPORTED
        } else {
            0
        }
        context.registerReceiver(receiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), flags)
        onDispose {
            context.unregisterReceiver(receiver)
        }
    }

    LaunchedEffect(Unit) {
        checkUpdates(forceRefresh = true)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.updates)) },
                navigationIcon = {
                    IconButton(
                        onClick = navController::navigateUp,
                        onLongClick = navController::backToMain
                    ) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.launcher_foreground),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Version $currentVersion",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            val isUpToDate = latestVersion == null || normalizeVersion(latestVersion!!) == normalizeVersion(currentVersion)
                            Text(
                                text = if (isUpToDate) "Up to date" else "Update available: $latestVersion",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isUpToDate) Color(0xFF43B581) else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val animatedProgress by animateFloatAsState(
                                targetValue = downloadProgress,
                                label = "downloadProgress"
                            )

                            Button(
                                onClick = {
                                    val latestNormalized = latestVersion?.let { normalizeVersion(it) }
                                    val currentNormalized = normalizeVersion(currentVersion)
                                    when {
                                        downloadStatus == DownloadStatus.DOWNLOADED -> installUpdate()
                                        latestNormalized != null && latestNormalized != currentNormalized && downloadStatus == DownloadStatus.IDLE -> startDownload()
                                        downloadStatus == DownloadStatus.DOWNLOADING -> {}
                                        else -> checkUpdates(forceRefresh = true)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(16.dp),
                                enabled = !isCheckingUpdates,
                                contentPadding = if (downloadStatus == DownloadStatus.DOWNLOADING) PaddingValues(0.dp) else ButtonDefaults.ContentPadding,
                                colors = if (downloadStatus == DownloadStatus.DOWNLOADING) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                } else ButtonDefaults.buttonColors()
                            ) {
                                val latestNormalized = latestVersion?.let { normalizeVersion(it) }
                                val currentNormalized = normalizeVersion(currentVersion)
                                
                                if (downloadStatus == DownloadStatus.DOWNLOADING) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(animatedProgress)
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.24f))
                                        )
                                        Text(
                                            text = "Downloading... ${(downloadProgress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    }
                                } else {
                                    when {
                                        isCheckingUpdates -> VeluneLoader(size = 20.dp)
                                        downloadStatus == DownloadStatus.DOWNLOADED -> Text("Install Update")
                                        latestNormalized != null && latestNormalized != currentNormalized -> Text("Download Update")
                                        latestNormalized == currentNormalized -> Text("Check Again")
                                        else -> Text("Check for Updates")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                SwitchPreference(
                    title = { Text("Automatically check for updates") },
                    description = stringResource(R.string.enable_update_notification_desc),
                    icon = { Icon(painterResource(R.drawable.new_release), null) },
                    checked = enableUpdateNotification,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            onEnableUpdateNotificationChange(true)
                            UpdateNotificationManager.schedulePeriodicUpdateCheck(context)
                        } else {
                            onEnableUpdateNotificationChange(false)
                            UpdateNotificationManager.cancelPeriodicUpdateCheck(context)
                        }
                    }
                )
            }

            if (!releaseNotes.isNullOrBlank()) {
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    PreferenceGroupTitle(title = "What's New")
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = releaseNotes!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
