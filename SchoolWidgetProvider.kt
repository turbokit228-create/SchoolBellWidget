
package com.schoolbell.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import org.json.JSONObject
import java.util.Calendar

class SchoolWidgetProvider : AppWidgetProvider() {

    companion object {
        private const val ACTION_TICK =
            "com.schoolbell.widget.UPDATE_TIMER"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(
                context,
                SchoolWidgetProvider::class.java
            )

            val ids = manager.getAppWidgetIds(component)

            for (id in ids) {
                updateWidget(context, manager, id)
            }

            scheduleUpdates(context)
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            id: Int
        ) {
            val views = RemoteViews(
                context.packageName,
                R.layout.school_widget
            )

            val prefs = context.getSharedPreferences(
                "school_data",
                Context.MODE_PRIVATE
            )

            val schedule = try {
                JSONObject(
                    prefs.getString("schedule", "{}") ?: "{}"
                )
            } catch (e: Exception) {
                JSONObject()
            }

            val calendar = Calendar.getInstance()
            val day = calendar.get(Calendar.DAY_OF_WEEK) - 2
            val today = if (day < 0) 6 else day

            val current =
                calendar.get(Calendar.HOUR_OF_DAY) * 60 +
                calendar.get(Calendar.MINUTE)

            val second = calendar.get(Calendar.SECOND)

            val lessons = schedule.optJSONArray(today.toString())
            val list = mutableListOf<JSONObject>()

            if (lessons != null) {
                for (i in 0 until lessons.length()) {
                    val lesson = lessons.optJSONObject(i) ?: continue
                    val start = toMinutes(lesson.optString("start"))
                    val end = toMinutes(lesson.optString("end"))

                    if (start >= 0 && end > start) {
                        list.add(lesson)
                    }
                }
            }

            list.sortBy {
                toMinutes(it.optString("start"))
            }

            val active = list.firstOrNull {
                current >= toMinutes(it.optString("start")) &&
                current < toMinutes(it.optString("end"))
            }

            val next = list.firstOrNull {
                toMinutes(it.optString("start")) > current
            }

            var title = "Выходной"
            var status = "ШКОЛЬНЫЙ ДЕНЬ"
            var nextText = "До завтра!"
            var target: Int? = null

            if (active != null) {
                title = active.optString("name")
                status = "ИДЁТ УРОК"

                target = toMinutes(
                    active.optString("end")
                )

                nextText = next?.let {
                    "Следующий: ${it.optString("name")} · ${it.optString("start")}"
                } ?: "Уроки закончились"

            } else if (next != null) {
                title = if (list.any {
                    toMinutes(it.optString("end")) <= current
                }) "Перемена" else "До начала уроков"

                status = "СЛЕДУЮЩИЙ УРОК"
                target = toMinutes(next.optString("start"))

                nextText =
                    "Следующий: ${next.optString("name")}"

            } else if (list.isNotEmpty()) {
                title = "Уроки окончены"
                status = "ШКОЛЬНЫЙ ДЕНЬ"
            }

            views.setTextViewText(
                R.id.widget_status,
                status
            )

            views.setTextViewText(
                R.id.widget_subject,
                title
            )

            views.setTextViewText(
                R.id.widget_next,
                nextText
            )

            if (target != null) {
                val remaining = (
                    target * 60 - current * 60 - second
                ).coerceAtLeast(0)

                val hours = remaining / 3600
                val minutes = (remaining % 3600) / 60
                val seconds = remaining % 60

                val timer = String.format(
                    "%02d:%02d:%02d",
                    hours,
                    minutes,
                    seconds
                )

                views.setTextViewText(
                    R.id.widget_timer,
                    timer
                )
            } else {
                views.setTextViewText(
                    R.id.widget_timer,
                    "--:--:--"
                )
            }

            val openApp = Intent(context, MainActivity::class.java)

            val pending = PendingIntent.getActivity(
                context,
                id,
                openApp,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
            )

            views.setOnClickPendingIntent(
                R.id.widget_subject,
                pending
            )

            manager.updateAppWidget(id, views)
        }

        private fun toMinutes(value: String): Int {
            return try {
                val parts = value.split(":")
                if (parts.size != 2) return -1

                val h = parts[0].toInt()
                val m = parts[1].toInt()

                if (h !in 0..23 || m !in 0..59) -1
                else h * 60 + m
            } catch (e: Exception) {
                -1
            }
        }

        fun scheduleUpdates(context: Context) {
            val intent = Intent(context, SchoolWidgetProvider::class.java)
            intent.action = ACTION_TICK

            val pending = PendingIntent.getBroadcast(
                context,
                500,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
            )

            val alarm = context.getSystemService(
                Context.ALARM_SERVICE
            ) as AlarmManager

            alarm.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + 60000,
                60000,
                pending
            )
        }
    }

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray
    ) {
        for (id in ids) {
            updateWidget(context, manager, id)
        }
        scheduleUpdates(context)
    }

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {
        super.onReceive(context, intent)

        if (intent.action == ACTION_TICK) {
            updateAll(context)
        }
    }

    override fun onEnabled(context: Context) {
        scheduleUpdates(context)
    }

    override fun onDisabled(context: Context) {
        val intent = Intent(context, SchoolWidgetProvider::class.java)
        intent.action = ACTION_TICK

        val pending = PendingIntent.getBroadcast(
            context,
            500,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val alarm = context.getSystemService(
            Context.ALARM_SERVICE
        ) as AlarmManager

        alarm.cancel(pending)
    }
}
