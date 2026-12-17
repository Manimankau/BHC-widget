package com.bhc.displayboard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            BhcPrefs.setLiveModeEnabled(this, true)
            LiveRefreshService.start(this)
        } else {
            Toast.makeText(
                this,
                "Notification permission is required for 15-second background sync.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BhcBoardWorker.schedulePeriodic(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF121317),
                    surface = Color(0xFF1A1B20),
                    primary = Color(0xFF4A5272),
                    secondary = Color(0xFF9CA3AF)
                )
            ) {
                BhcDashboardScreen(
                    onEnableLiveMode = { enableLiveModeWithPermission() },
                    onDisableLiveMode = {
                        BhcPrefs.setLiveModeEnabled(this, false)
                        LiveRefreshService.stop(this)
                    }
                )
            }
        }
    }

    private fun enableLiveModeWithPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            BhcPrefs.setLiveModeEnabled(this, true)
            LiveRefreshService.start(this)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BhcDashboardScreen(
    onEnableLiveMode: () -> Unit,
    onDisableLiveMode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pinnedInput by remember { mutableStateOf(BhcPrefs.getPinnedCourtsRaw(context)) }
    var liveMode by remember { mutableStateOf(BhcPrefs.isLiveModeEnabled(context)) }
    var rows by remember { mutableStateOf<List<CourtRow>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }

    suspend fun fetchAndSync(showSpinner: Boolean = false) {
        if (showSpinner) isLoading = true
        val fetched = BhcBoardWorker.refreshAllWidgets(context, resetPage = false)
        rows = fetched
        isLoading = false
    }

    // Auto-refresh every 15 seconds while the app is open
    LaunchedEffect(Unit) {
        fetchAndSync(showSpinner = true)
        while (isActive) {
            delay(15_000L)
            fetchAndSync(showSpinner = false)
        }
    }

    val headerTitle = when {
        rows.isEmpty() -> "No courts on board"
        rows.size == 1 -> "1 court on board"
        else -> "${rows.size} courts on board"
    }

    Scaffold(
        containerColor = Color(0xFF121317),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = headerTitle,
                            color = Color(0xFFF3F4F6),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "Auto-refreshes every 15s",
                            color = Color(0xFF9CA3AF),
                            fontSize = 11.sp
                        )
                    }
                },
                actions = {
                    Text(
                        text = "↻",
                        color = Color(0xFFD1D5DB),
                        fontSize = 22.sp,
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .clickable {
                                scope.launch { fetchAndSync(showSpinner = true) }
                            }
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF121317)
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            // Top action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            val pinned = GlanceAppWidgetManager(context)
                                .requestPinGlanceAppWidget(
                                    receiver = BhcBoardWidgetReceiver::class.java
                                )
                            if (!pinned) {
                                Toast.makeText(
                                    context,
                                    "Long-press Home Screen → Widgets → Bombay HC Display Board",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4A5272),
                        contentColor = Color.White
                    )
                ) {
                    Text("Add Widget", fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(BhcScraper.BOARD_URL))
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Official Site", color = Color(0xFFD1D5DB))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Settings card: Live 15s Background Sync + Courtroom Filter
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1B20)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Live 15-Second Widget Sync",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Keeps Home Screen widget live every 15s",
                                color = Color(0xFF9CA3AF),
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = liveMode,
                            onCheckedChange = { checked ->
                                liveMode = checked
                                if (checked) onEnableLiveMode() else onDisableLiveMode()
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = Color(0xFF2B2D36))
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = pinnedInput,
                            onValueChange = { pinnedInput = it },
                            placeholder = {
                                Text("Filter courts e.g. 2, 3, 6 (blank = all)", fontSize = 12.sp)
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                BhcPrefs.setPinnedCourtsRaw(context, pinnedInput)
                                scope.launch { fetchAndSync(showSpinner = true) }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF4A5272),
                                contentColor = Color.White
                            )
                        ) {
                            Text("Save")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Main Display Board Card (matching widget look)
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1B20)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (isLoading && rows.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = Color(0xFF4A5272))
                    }
                } else if (rows.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "No active courts right now (Court hours: 10:30 AM – 6:00 PM IST).",
                            color = Color(0xFF9CA3AF),
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(rows) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(BhcScraper.BOARD_URL))
                                        )
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Indigo "Court X" Badge
                                Column(
                                    modifier = Modifier
                                        .width(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF4A5272))
                                        .padding(vertical = 7.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Court",
                                        color = Color(0xFFD8DCEB),
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = item.crNo,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                // Judge Name + Case No.
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.judge,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.caseNo.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.caseNo,
                                            color = Color(0xFF9CA3AF),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                // Right-aligned "Sr. X"
                                Text(
                                    text = "Sr. ${item.srNo}",
                                    color = Color(0xFFF3F4F6),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
