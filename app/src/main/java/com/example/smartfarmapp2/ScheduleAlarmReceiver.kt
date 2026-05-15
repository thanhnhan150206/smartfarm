package com.example.smartfarmapp2

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.firebase.database.FirebaseDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScheduleAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getStringExtra("schedule_id") ?: return
        val zone = intent.getStringExtra("zone") ?: return
        val device = intent.getStringExtra("device") ?: return
        val action = intent.getBooleanExtra("action", false)

        val database = FirebaseDatabase.getInstance(
            "https://smartfarmapp-65ac8-default-rtdb.asia-southeast1.firebasedatabase.app/"
        )

        database.getReference("smart_farm")
            .child("zones")
            .child(zone)
            .child("control")
            .child(device)
            .setValue(action)

        database.getReference("smart_farm")
            .child("schedules")
            .child(scheduleId)
            .child("status")
            .setValue("done")

        database.getReference("smart_farm")
            .child("schedules")
            .child(scheduleId)
            .child("done_at")
            .setValue(currentTime())

        val deviceName = when (device) {
            "fan" -> "quạt"
            "led" -> "đèn LED"
            "buzzer" -> "còi"
            "auto" -> "auto mode"
            else -> device
        }

        val actionText = if (action) "bật" else "tắt"

        val logData = mapOf(
            "zone" to "SCHEDULE",
            "action" to "Đã thực hiện lịch: $actionText $deviceName Khu $zone",
            "time" to currentTime()
        )

        database.getReference("smart_farm")
            .child("logs")
            .push()
            .setValue(logData)
    }

    private fun currentTime(): String {
        return SimpleDateFormat("HH:mm:ss dd/MM/yyyy", Locale.getDefault()).format(Date())
    }
}