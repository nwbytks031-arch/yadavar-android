package com.example.yadavar

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import android.app.Activity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var list: LinearLayout
    private var selectedTime = System.currentTimeMillis() + 60_000

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermissionIfNeeded()
        buildScreen()
        renderReminders()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 16)
            setBackgroundColor(0xFFF5F7FB.toInt())
        }

        val heading = TextView(this).apply {
            text = "یادآور"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(0xFF173B70.toInt())
        }
        root.addView(heading, match(ViewGroup.LayoutParams.MATCH_PARENT, 54))

        status = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(10, 12, 10, 12)
        }
        root.addView(status, match(ViewGroup.LayoutParams.MATCH_PARENT, 48))
        updateInternetStatus()

        val titleInput = EditText(this).apply {
            hint = "عنوان کار را وارد کن"
            textSize = 16f
            singleLine = true
        }
        root.addView(titleInput, match(ViewGroup.LayoutParams.MATCH_PARENT, 56))

        val dateButton = Button(this).apply { text = "انتخاب تاریخ و ساعت" }
        root.addView(dateButton, match(ViewGroup.LayoutParams.MATCH_PARENT, 52))
        dateButton.setOnClickListener { chooseDateTime(dateButton) }

        val addButton = Button(this).apply { text = "ثبت یادآور" }
        root.addView(addButton, match(ViewGroup.LayoutParams.MATCH_PARENT, 52))
        addButton.setOnClickListener {
            val title = titleInput.text.toString().trim()
            if (title.isEmpty()) {
                Toast.makeText(this, "عنوان کار را وارد کن", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (selectedTime <= System.currentTimeMillis()) {
                Toast.makeText(this, "زمان انتخاب‌شده باید در آینده باشد", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val reminders = ReminderStore.get(this)
            val id = (reminders.maxOfOrNull { it.id } ?: 0) + 1
            val reminder = Reminder(id, title, selectedTime)
            reminders.add(reminder)
            ReminderStore.save(this, reminders)
            ReminderScheduler.schedule(this, reminder)
            titleInput.text.clear()
            Toast.makeText(this, "یادآور ثبت شد", Toast.LENGTH_SHORT).show()
            renderReminders()
        }

        val sub = TextView(this).apply {
            text = "یادآورهای ثبت‌شده"
            textSize = 18f
            setTextColor(0xFF222222.toInt())
            setPadding(0, 18, 0, 8)
        }
        root.addView(sub)

        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
    }

    private fun chooseDateTime(button: Button) {
        val now = Calendar.getInstance()
        DatePickerDialog(this, { _, year, month, day ->
            val picked = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
            }
            TimePickerDialog(this, { _, hour, minute ->
                picked.set(Calendar.HOUR_OF_DAY, hour)
                picked.set(Calendar.MINUTE, minute)
                picked.set(Calendar.SECOND, 0)
                selectedTime = picked.timeInMillis
                button.text = SimpleDateFormat("yyyy/MM/dd - HH:mm", Locale.getDefault())
                    .format(Date(selectedTime))
            }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), DateFormat.is24HourFormat(this)).show()
        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun renderReminders() {
        if (!::list.isInitialized) return
        list.removeAllViews()
        ReminderStore.get(this).sortedBy { it.timeMillis }.forEach { reminder ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(14, 12, 14, 12)
                setBackgroundColor(0xFFFFFFFF.toInt())
            }
            val title = TextView(this).apply {
                text = reminder.title
                textSize = 17f
                setTextColor(0xFF202020.toInt())
            }
            val time = TextView(this).apply {
                text = SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.getDefault()).format(Date(reminder.timeMillis))
                textSize = 13f
                setTextColor(0xFF666666.toInt())
            }
            val delete = Button(this).apply { text = "حذف" }
            delete.setOnClickListener {
                ReminderScheduler.cancel(this@MainActivity, reminder)
                val all = ReminderStore.get(this@MainActivity)
                all.removeAll { it.id == reminder.id }
                ReminderStore.save(this@MainActivity, all)
                renderReminders()
            }
            row.addView(title)
            row.addView(time)
            row.addView(delete)
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 12 }
            list.addView(row, params)
        }
        if (list.childCount == 0) {
            list.addView(TextView(this).apply {
                text = "هنوز یادآوری ثبت نکرده‌ای."
                gravity = Gravity.CENTER
                setPadding(12, 30, 12, 30)
            })
        }
    }

    private fun updateInternetStatus() {
        val connected = hasInternet(this)
        status.text = if (connected) "● اتصال اینترنت برقرار است" else "● اینترنت متصل نیست"
        status.setTextColor(if (connected) 0xFF16834A.toInt() else 0xFFB3261E.toInt())
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) updateInternetStatus()
        if (::list.isInitialized) renderReminders()
    }

    private fun hasInternet(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(ALARM_SERVICE) as android.app.AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                try { startActivity(android.content.Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)) }
                catch (_: Exception) { }
            }
        }
    }

    private fun match(width: Int, height: Int) =
        LinearLayout.LayoutParams(width, height)
}
