package com.bhc.displayboard

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

private const val PAGE_SIZE = 4

class BhcBoardWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = currentState<Preferences>()
            val rawRows = prefs[KEY_ROWS].orEmpty()
            val errorMsg = prefs[KEY_ERROR].orEmpty()
            val currentPage = prefs[KEY_PAGE] ?: 0

            val rows = if (rawRows.isBlank()) {
                emptyList()
            } else {
                rawRows.lines().mapNotNull { line ->
                    val parts = line.split("||")
                    when {
                        parts.size >= 4 -> CourtRow(
                            crNo = parts[0],
                            srNo = parts[1],
                            caseNo = parts[2],
                            judge = parts[3]
                        )
                        parts.size == 3 -> CourtRow(
                            crNo = parts[0],
                            srNo = parts[1],
                            caseNo = "",
                            judge = parts[2]
                        )
                        else -> null
                    }
                }
            }

            BoardWidgetContent(
                rows = rows,
                currentPage = currentPage,
                errorMsg = errorMsg
            )
        }
    }
}

@Composable
private fun BoardWidgetContent(
    rows: List<CourtRow>,
    currentPage: Int,
    errorMsg: String
) {
    val openBoardIntent = Intent(Intent.ACTION_VIEW, Uri.parse(BhcScraper.BOARD_URL))
    val totalPages = if (rows.isEmpty()) 1 else ((rows.size - 1) / PAGE_SIZE) + 1
    val safePage = currentPage.coerceIn(0, totalPages - 1)
    val pageRows = rows.drop(safePage * PAGE_SIZE).take(PAGE_SIZE)

    val headerTitle = when {
        rows.isEmpty() -> "No courts on board"
        rows.size == 1 -> "1 court on board"
        else -> "${rows.size} courts on board"
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Color(0xFF1A1B20))
            .cornerRadius(24.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Header Row: "29 courts on board"   <   >   ↻
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = headerTitle,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFF3F4F6)),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                ),
                modifier = GlanceModifier.clickable(actionStartActivity(openBoardIntent))
            )

            Spacer(modifier = GlanceModifier.defaultWeight())

            Text(
                text = "‹",
                style = TextStyle(
                    color = ColorProvider(
                        if (safePage > 0) Color(0xFFD1D5DB) else Color(0xFF52525B)
                    ),
                    fontSize = 22.sp
                ),
                modifier = GlanceModifier
                    .padding(horizontal = 8.dp)
                    .clickable(actionRunCallback<PrevPageAction>())
            )

            Text(
                text = "›",
                style = TextStyle(
                    color = ColorProvider(
                        if (safePage < totalPages - 1) Color(0xFFD1D5DB) else Color(0xFF52525B)
                    ),
                    fontSize = 22.sp
                ),
                modifier = GlanceModifier
                    .padding(horizontal = 8.dp)
                    .clickable(actionRunCallback<NextPageAction>())
            )

            Text(
                text = "↻",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFD1D5DB)),
                    fontSize = 19.sp
                ),
                modifier = GlanceModifier
                    .padding(start = 6.dp)
                    .clickable(actionRunCallback<RefreshAction>())
            )
        }

        Spacer(modifier = GlanceModifier.height(12.dp))

        when {
            errorMsg.isNotEmpty() -> {
                Text(
                    text = "$errorMsg Tap ↻ to retry.",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFF87171)),
                        fontSize = 13.sp
                    ),
                    modifier = GlanceModifier.clickable(actionRunCallback<RefreshAction>())
                )
            }
            pageRows.isEmpty() -> {
                Text(
                    text = "Board inactive (Court hours: 10:30 AM – 6:00 PM). Tap ↻ to refresh.",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF9CA3AF)),
                        fontSize = 13.sp
                    ),
                    modifier = GlanceModifier.clickable(actionRunCallback<RefreshAction>())
                )
            }
            else -> {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    pageRows.forEachIndexed { index, item ->
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .clickable(actionStartActivity(openBoardIntent)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Indigo "Court X" Badge
                            Column(
                                modifier = GlanceModifier
                                    .width(52.dp)
                                    .background(Color(0xFF4A5272))
                                    .cornerRadius(10.dp)
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Court",
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(Color(0xFFD8DCEB)),
                                        fontSize = 11.sp
                                    )
                                )
                                Text(
                                    text = item.crNo,
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = ColorProvider(Color.White),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }

                            Spacer(modifier = GlanceModifier.width(12.dp))

                            // Judge Name + Case No.
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = item.judge,
                                    maxLines = 2,
                                    style = TextStyle(
                                        color = ColorProvider(Color.White),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                if (item.caseNo.isNotBlank()) {
                                    Spacer(modifier = GlanceModifier.height(2.dp))
                                    Text(
                                        text = item.caseNo,
                                        maxLines = 1,
                                        style = TextStyle(
                                            color = ColorProvider(Color(0xFF9CA3AF)),
                                            fontSize = 12.sp
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = GlanceModifier.width(8.dp))

                            // Right-aligned "Sr. X"
                            Text(
                                text = "Sr. ${item.srNo}",
                                maxLines = 1,
                                style = TextStyle(
                                    color = ColorProvider(Color(0xFFF3F4F6)),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        if (index < pageRows.lastIndex) {
                            Spacer(modifier = GlanceModifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        BhcBoardWorker.refreshAllWidgets(context, resetPage = false)
    }
}

class PrevPageAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            val current = prefs[KEY_PAGE] ?: 0
            prefs.toMutablePreferences().apply {
                this[KEY_PAGE] = (current - 1).coerceAtLeast(0)
            }
        }
        BhcBoardWidget().update(context, glanceId)
    }
}

class NextPageAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            val rawRows = prefs[KEY_ROWS].orEmpty()
            val count = if (rawRows.isBlank()) 0 else rawRows.lines().size
            val maxPage = if (count == 0) 0 else (count - 1) / PAGE_SIZE
            val current = prefs[KEY_PAGE] ?: 0
            prefs.toMutablePreferences().apply {
                this[KEY_PAGE] = (current + 1).coerceAtMost(maxPage)
            }
        }
        BhcBoardWidget().update(context, glanceId)
    }
}

class BhcBoardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BhcBoardWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        BhcBoardWorker.schedulePeriodic(context)
        BhcBoardWorker.enqueueImmediate(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        BhcBoardWorker.enqueueImmediate(context)
    }
}
