package com.bhc.displayboard

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

val KEY_ROWS = stringPreferencesKey("bhc_rows")
val KEY_UPDATED_AT = stringPreferencesKey("bhc_updated_at")
val KEY_ERROR = stringPreferencesKey("bhc_error")
val KEY_FILTER_LABEL = stringPreferencesKey("bhc_filter_label")

class BhcBoardWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        refreshAllWidgets(context)
        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "bhc_display_board_periodic_sync"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<BhcBoardWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun enqueueImmediate(context: Context) {
            val request = OneTimeWorkRequestBuilder<BhcBoardWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        }

        suspend fun refreshAllWidgets(context: Context): List<CourtRow> {
            val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            val pinned = BhcPrefs.getPinnedCourtSet(context)
            var rows = emptyList<CourtRow>()
            var serialized = ""
            var errorMsg = ""

            try {
                rows = withContext(Dispatchers.IO) {
                    BhcScraper.fetchBoard(pinned)
                }
                serialized = rows.joinToString("\n") {
                    listOf(it.crNo, it.srNo, it.judge)
                        .joinToString("||") { cell -> cell.replace("\n", " ").replace("||", " ") }
                }
            } catch (e: Exception) {
                errorMsg = "Unable to reach Bombay HC server."
            }

            val filterLabel = if (pinned.isEmpty()) "" else "CR: ${pinned.joinToString(", ")}"

            val manager = GlanceAppWidgetManager(context)
            val glanceIds = manager.getGlanceIds(BhcBoardWidget::class.java)
            for (id in glanceIds) {
                updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { prefs ->
                    prefs.toMutablePreferences().apply {
                        this[KEY_ROWS] = serialized
                        this[KEY_UPDATED_AT] = timeStr
                        this[KEY_ERROR] = errorMsg
                        this[KEY_FILTER_LABEL] = filterLabel
                    }
                }
                BhcBoardWidget().update(context, id)
            }

            return rows
        }
    }
}
