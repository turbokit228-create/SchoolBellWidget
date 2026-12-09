
package com.schoolbell.widget

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.View
import android.widget.*
import android.content.Context
import org.json.JSONObject
import org.json.JSONArray

class MainActivity : Activity() {

    private val days = arrayOf(
        "Понедельник", "Вторник", "Среда",
        "Четверг", "Пятница", "Суббота",
        "Воскресенье"
    )

    private lateinit var daySpinner: Spinner
    private lateinit var subjectInput: EditText
    private lateinit var startInput: EditText
    private lateinit var endInput: EditText
    private lateinit var lessonList: LinearLayout

    private val prefs by lazy {
        getSharedPreferences("school_data", Context.MODE_PRIVATE)
    }

    private var schedule = JSONObject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        loadSchedule()
        buildInterface()
        renderLessons()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            setBackgroundColor(Color.rgb(16, 21, 34))
        }

        val title = TextView(this).apply {
            text = "🔔 Школьный звонок"
            textSize = 25f
            setTextColor(Color.WHITE)
        }
        root.addView(title)

        val dayLabel = makeLabel("Выбери день недели")
        root.addView(dayLabel)

        daySpinner = Spinner(this)
        daySpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            days
        )
        root.addView(daySpinner)

        daySpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) {}

                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    renderLessons()
                }
            }

        root.addView(makeLabel("Название предмета"))

        subjectInput = EditText(this).apply {
            hint = "Например: Математика"
            setSingleLine()
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        root.addView(subjectInput)

        root.addView(makeLabel("Начало урока (ЧЧ:ММ)"))

        startInput = EditText(this).apply {
            hint = "08:00"
            setSingleLine()
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        root.addView(startInput)

        root.addView(makeLabel("Конец урока (ЧЧ:ММ)"))

        endInput = EditText(this).apply {
            hint = "08:40"
            setSingleLine()
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        root.addView(endInput)

        val addButton = Button(this).apply {
            text = "＋ Добавить урок"
            setOnClickListener {
                addLesson()
            }
        }
        root.addView(addButton)

        root.addView(makeLabel("📚 Уроки выбранного дня"))

        lessonList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(lessonList)

        val scroll = ScrollView(this)
        scroll.addView(root)

        setContentView(scroll)
    }

    private fun makeLabel(textValue: String): TextView {
        return TextView(this).apply {
            text = textValue
            textSize = 16f
            setTextColor(Color.rgb(145, 162, 188))
            setPadding(0, 18, 0, 6)
        }
    }

    private fun currentDay(): String {
        return daySpinner.selectedItemPosition.toString()
    }

    private fun loadSchedule() {
        schedule = try {
            JSONObject(
                prefs.getString("schedule", "{}") ?: "{}"
            )
        } catch (e: Exception) {
            JSONObject()
        }
    }

    private fun saveSchedule() {
        prefs.edit()
            .putString("schedule", schedule.toString())
            .apply()

        SchoolWidgetProvider.updateAll(this)
    }

    private fun addLesson() {
        val name = subjectInput.text.toString().trim()
        val start = startInput.text.toString().trim()
        val end = endInput.text.toString().trim()

        if (name.isEmpty()) {
            toast("Введи название предмета")
            return
        }

        if (!validTime(start) || !validTime(end)) {
            toast("Введи время в формате ЧЧ:ММ")
            return
        }

        if (toMinutes(end) <= toMinutes(start)) {
            toast("Конец урока должен быть позже начала")
            return
        }

        val key = currentDay()
        val lessons = schedule.optJSONArray(key) ?: JSONArray()

        val lesson = JSONObject().apply {
            put("name", name)
            put("start", start)
            put("end", end)
        }

        lessons.put(lesson)
        schedule.put(key, lessons)

        saveSchedule()

        subjectInput.text.clear()
        startInput.text.clear()
        endInput.text.clear()

        renderLessons()
        toast("Урок добавлен!")
    }

    private fun removeLesson(index: Int) {
        val key = currentDay()
        val lessons = schedule.optJSONArray(key) ?: return

        val updated = JSONArray()

        for (i in 0 until lessons.length()) {
            if (i != index) {
                updated.put(lessons.getJSONObject(i))
            }
        }

        schedule.put(key, updated)
        saveSchedule()
        renderLessons()
    }

    private fun renderLessons() {
        if (!::lessonList.isInitialized) return

        lessonList.removeAllViews()

        val lessons = schedule.optJSONArray(currentDay())
            ?: JSONArray()

        for (i in 0 until lessons.length()) {
            val lesson = lessons.getJSONObject(i)

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(12, 12, 12, 12)
                setBackgroundColor(Color.rgb(41, 54, 75))
            }

            val text = TextView(this).apply {
                text = lesson.optString("name") +
                    "\n" + lesson.optString("start") +
                    " — " + lesson.optString("end")
                textSize = 17f
                setTextColor(Color.WHITE)
            }

            val delete = Button(this).apply {
                text = "Удалить"
                setOnClickListener {
                    removeLesson(i)
                }
            }

            row.addView(text)
            row.addView(delete)

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 8, 0, 8)

            lessonList.addView(row, params)
        }

        if (lessons.length() == 0) {
            val empty = TextView(this).apply {
                text = "На этот день уроков пока нет"
                setTextColor(Color.LTGRAY)
                setPadding(0, 12, 0, 12)
            }
            lessonList.addView(empty)
        }
    }

    private fun validTime(value: String): Boolean {
        return Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
            .matches(value)
    }

    private fun toMinutes(value: String): Int {
        val parts = value.split(":")
        return parts[0].toInt() * 60 + parts[1].toInt()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
