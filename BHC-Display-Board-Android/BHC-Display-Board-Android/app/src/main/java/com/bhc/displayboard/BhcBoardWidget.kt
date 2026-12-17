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
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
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

class BhcBoardWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = currentState<Preferences>()
            val rawRows = prefs[KEY_ROWS].orEmpty()
            val updatedAt = prefs[KEY_UPDATED_AT] ?: "--:--"
            val errorMsg = prefs[KEY_ERROR].orEmpty()
            val filterLabel = prefs[KEY_FILTER_LABEL].orEmpty()

            val rows = if (rawRows.isBlank()) {
                emptyList()
            } else {
                rawRows.lines().mapNotNull { line ->
                    val parts = line.split("||")
                    if (parts.size >= 3) {
                        CourtRow(
                            crNo = parts[0],
                            srNo = parts[1],
                            caseNo = "",
                            judge = parts[2]
                        )
                    } else null
                }
            }

            BoardWidgetContent(
                rows = rows,
                updatedAt = updatedAt,
                errorMsg = errorMsg,
                filterLabel = filterLabel
            )
        }
    }
}

@Composable
private fun BoardWidgetContent(
    rows: List<CourtRow>,
    updatedAt: String,
    errorMsg: String,
    filterLabel: String
) {
    val openBoardIntent = Intent(Intent.ACTION_VIEW, Uri.parse(BhcScraper.BOARD_URL))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .cornerRadius(16.dp)
            .padding(12.dp)
    ) {
        // Header Row
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "BHC DISPLAY BOARD",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFF59E0B)),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier.clickable(actionStartActivity(openBoardIntent))
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = updatedAt,
                style = TextStyle(
                    color = ColorProvider(Color(0xFF94A3B8)),
                    fontSize = 10.sp
                )
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Text(
                text = "↻",
                style = TextStyle(
                    color = ColorProvider(Color(0xFF38BDF8)),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .padding(horizontal = 4.dp)
                    .clickable(actionRunCallback<RefreshAction>())
            )
        }

        if (filterLabel.isNotEmpty()) {
            Text(
                text = "Pinned $filterLabel",
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(Color(0xFF94A3B8)),
                    fontSize = 9.sp
                )
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Column Headers
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Text(
                text = "CR",
                modifier = GlanceModifier.width(44.dp),
                style = TextStyle(
                    color = ColorProvider(Color(0xFF64748B)),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = "SR NO",
                modifier = GlanceModifier.width(48.dp),
                style = TextStyle(
                    color = ColorProvider(Color(0xFF64748B)),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = "JUDGE (CORAM)",
                style = TextStyle(
                    color = ColorProvider(Color(0xFF64748B)),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        Spacer(modifier = GlanceModifier.height(4.dp))

        when {
            errorMsg.isNotEmpty() -> {
                Text(
                    text = "$errorMsg Tap ↻ to retry.",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFF87171)),
                        fontSize = 12.sp
                    ),
                    modifier = GlanceModifier.clickable(actionRunCallback<RefreshAction>())
                )
            }
            rows.isEmpty() -> {
                val emptyText = if (filterLabel.isNotEmpty()) {
                    "No active matters for $filterLabel. Tap ↻ to refresh."
                } else {
                    "Board inactive (Court hours: 10:30 AM – 6:00 PM). Tap ↻ to refresh."
                }
                Text(
                    text = emptyText,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFCBD5E1)),
                        fontSize = 12.sp
                    ),
                    modifier = GlanceModifier.clickable(actionRunCallback<RefreshAction>())
                )
            }
            else -> {
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    items(rows) { item ->
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clickable(actionStartActivity(openBoardIntent)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.crNo,
                                modifier = GlanceModifier.width(44.dp),
                                maxLines = 1,
                                style = TextStyle(
                                    color = ColorProvider(Color.White),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = item.srNo,
                                modifier = GlanceModifier.width(48.dp),
                                maxLines = 1,
                                style = TextStyle(
                                    color = ColorProvider(Color(0xFF34D399)),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = item.judge,
                                maxLines = 1,
                                style = TextStyle(
                                    color = ColorProvider(Color(0xFFE2E8F0)),
                                    fontSize = 11.sp
                                )
                            )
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
        BhcBoardWorker.refreshAllWidgets(context)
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
