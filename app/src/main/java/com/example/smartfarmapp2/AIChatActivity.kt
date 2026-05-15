package com.example.smartfarmapp2

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.firebase.database.FirebaseDatabase
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AIChatActivity : AppCompatActivity() {

    private lateinit var btnBackAI: MaterialButton
    private lateinit var txtAiStatus: TextView
    private lateinit var recyclerChat: RecyclerView
    private lateinit var edtChatMessage: EditText
    private lateinit var btnSendChat: MaterialButton

    private val messages = mutableListOf<ChatMessage>()
    private lateinit var adapter: ChatAdapter

    private var selectedZone = "A"

    private val database = FirebaseDatabase.getInstance(
        "https://smartfarmapp-65ac8-default-rtdb.asia-southeast1.firebasedatabase.app/"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ai_chat)

        selectedZone = getSharedPreferences("SMART_FARM", MODE_PRIVATE)
            .getString("selected_zone", "A") ?: "A"

        btnBackAI = findViewById(R.id.btnBackAI)
        txtAiStatus = findViewById(R.id.txtAiStatus)
        recyclerChat = findViewById(R.id.recyclerChat)
        edtChatMessage = findViewById(R.id.edtChatMessage)
        btnSendChat = findViewById(R.id.btnSendChat)

        adapter = ChatAdapter(messages)
        recyclerChat.layoutManager = LinearLayoutManager(this)
        recyclerChat.adapter = adapter

        btnBackAI.setOnClickListener {
            finish()
        }

        addBotMessage(
            "Xin chào, tôi là Xaozhin AI.\n" +
                    "Bạn có thể ra lệnh như:\n" +
                    "- Bật quạt khu A\n" +
                    "- Tắt đèn khu B\n" +
                    "- Bật auto khu C\n" +
                    "- Đặt ngưỡng khu A là 32 độ\n" +
                    "- Sau 10 giây bật quạt khu A\n" +
                    "- Sau 1 phút tắt đèn khu B\n" +
                    "- Khu A hiện tại thế nào?"
        )

        btnSendChat.setOnClickListener {
            val text = edtChatMessage.text.toString().trim()

            if (text.isNotEmpty()) {
                edtChatMessage.setText("")
                addUserMessage(text)
                handleCommand(text)
            }
        }
    }

    private fun addUserMessage(message: String) {
        messages.add(ChatMessage(message, true))
        adapter.notifyItemInserted(messages.size - 1)
        recyclerChat.scrollToPosition(messages.size - 1)
        saveChat("user", message)
    }

    private fun addBotMessage(message: String) {
        messages.add(ChatMessage(message, false))
        adapter.notifyItemInserted(messages.size - 1)
        recyclerChat.scrollToPosition(messages.size - 1)
        saveChat("ai", message)
    }

    private fun handleCommand(rawText: String) {
        val text = normalize(rawText)
        val zone = detectZone(text) ?: selectedZone

        when {
            isScheduleCommand(text) -> {
                handleScheduleCommand(text, zone)
            }

            isStatusQuestion(text) -> {
                readZoneStatus(zone)
            }

            text.contains("nguong") -> {
                val threshold = extractNumber(text)

                if (threshold != null) {
                    setThreshold(zone, threshold)
                } else {
                    addBotMessage("Tôi chưa thấy số ngưỡng nhiệt độ. Ví dụ: Đặt ngưỡng khu A là 32 độ.")
                }
            }

            text.contains("auto") -> {
                val action = detectAction(text)

                if (action != null) {
                    setDevice(zone, "auto", action)
                } else {
                    addBotMessage("Bạn muốn bật hay tắt auto mode?")
                }
            }

            detectDevice(text) != null -> {
                val device = detectDevice(text)
                val action = detectAction(text)

                if (device != null && action != null) {
                    setDevice(zone, device, action)
                } else {
                    addBotMessage("Tôi hiểu thiết bị, nhưng chưa rõ bạn muốn bật hay tắt.")
                }
            }

            else -> {
                addBotMessage(
                    "Tôi chưa hiểu lệnh này.\n" +
                            "Bạn có thể thử:\n" +
                            "- Bật quạt khu A\n" +
                            "- Tắt đèn khu B\n" +
                            "- Bật còi khu C\n" +
                            "- Sau 10 giây bật quạt khu A\n" +
                            "- Sau 1 phút tắt đèn khu B\n" +
                            "- Đặt ngưỡng khu A là 32 độ\n" +
                            "- Khu A hiện tại thế nào?"
                )
            }
        }
    }

    private fun isScheduleCommand(text: String): Boolean {
        return text.contains("sau") ||
                text.contains("hen gio") ||
                text.contains("hen") ||
                text.contains("giay") ||
                text.contains("giây") ||
                text.contains("phut") ||
                text.contains("phút") ||
                text.contains("gio")
    }

    private fun handleScheduleCommand(text: String, zone: String) {
        val device = detectDevice(text)
        val action = detectAction(text)
        val delayMs = extractScheduleDelayMs(text)

        if (device == null) {
            addBotMessage("Bạn muốn hẹn giờ thiết bị nào? Ví dụ: Sau 10 giây bật quạt khu A.")
            return
        }

        if (action == null) {
            addBotMessage("Bạn muốn hẹn giờ bật hay tắt thiết bị?")
            return
        }

        if (delayMs == null || delayMs < 10_000L) {
            addBotMessage("Thời gian hẹn tối thiểu là 10 giây. Ví dụ: Sau 10 giây bật quạt khu A.")
            return
        }

        createSchedule(zone, device, action, delayMs)
    }

    private fun extractScheduleDelayMs(text: String): Long? {
        val number = extractNumber(text) ?: return null

        return when {
            text.contains("giay") || text.contains("giây") -> number * 1000L
            text.contains("phut") || text.contains("phút") -> number * 60 * 1000L
            text.contains("gio") -> number * 60 * 60 * 1000L
            else -> number * 1000L
        }
    }

    private fun createSchedule(
        zone: String,
        device: String,
        action: Boolean,
        delayMs: Long
    ) {
        val executeAt = System.currentTimeMillis() + delayMs

        val deviceName = getDeviceName(device)
        val actionText = if (action) "bật" else "tắt"
        val delayText = formatDelay(delayMs)

        val scheduleRef = database.getReference("smart_farm")
            .child("schedules")
            .push()

        val scheduleId = scheduleRef.key ?: return

        val data = mapOf(
            "zone" to zone,
            "device" to device,
            "action" to action,
            "execute_at" to executeAt,
            "execute_time_text" to formatTime(executeAt),
            "status" to "pending",
            "created_at" to currentTime(),
            "created_by" to "Xaozhin AI"
        )

        scheduleRef.setValue(data)
            .addOnSuccessListener {
                scheduleAlarm(
                    scheduleId = scheduleId,
                    zone = zone,
                    device = device,
                    action = action,
                    executeAt = executeAt
                )

                addBotMessage(
                    "Đã hẹn giờ: sau $delayText sẽ $actionText $deviceName cho Khu $zone.\n" +
                            "Thời gian thực hiện: ${formatTime(executeAt)}"
                )

                addLog("Xaozhin AI hẹn giờ sau $delayText sẽ $actionText $deviceName Khu $zone")
            }
            .addOnFailureListener {
                addBotMessage("Lỗi khi tạo lịch hẹn giờ. Vui lòng thử lại.")
            }
    }

    private fun scheduleAlarm(
        scheduleId: String,
        zone: String,
        device: String,
        action: Boolean,
        executeAt: Long
    ) {
        val intent = Intent(this, ScheduleAlarmReceiver::class.java).apply {
            putExtra("schedule_id", scheduleId)
            putExtra("zone", zone)
            putExtra("device", device)
            putExtra("action", action)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            this,
            scheduleId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        executeAt,
                        pendingIntent
                    )
                } else {
                    Toast.makeText(
                        this,
                        "Cần cấp quyền hẹn giờ chính xác cho app",
                        Toast.LENGTH_LONG
                    ).show()

                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))

                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        executeAt,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    executeAt,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            alarmManager.set(
                AlarmManager.RTC_WAKEUP,
                executeAt,
                pendingIntent
            )

            Toast.makeText(
                this,
                "App chưa có quyền hẹn giờ chính xác, đã dùng hẹn giờ thường",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun readZoneStatus(zone: String) {
        val ref = database.getReference("smart_farm")
            .child("zones")
            .child(zone)

        ref.get().addOnSuccessListener { snapshot ->
            if (!snapshot.exists()) {
                addBotMessage("Không tìm thấy Khu $zone.")
                return@addOnSuccessListener
            }

            val name = snapshot.child("name").getValue(String::class.java) ?: "Khu $zone"
            val temp = snapshot.child("sensor").child("temperature").getValue(Int::class.java) ?: 0
            val humidity = snapshot.child("sensor").child("humidity").getValue(Int::class.java) ?: 0
            val auto = snapshot.child("control").child("auto").getValue(Boolean::class.java) ?: false
            val fan = snapshot.child("control").child("fan").getValue(Boolean::class.java) ?: false
            val led = snapshot.child("control").child("led").getValue(Boolean::class.java) ?: false
            val buzzer = snapshot.child("control").child("buzzer").getValue(Boolean::class.java) ?: false
            val threshold = snapshot.child("control").child("temp_threshold").getValue(Int::class.java) ?: 30
            val level = snapshot.child("status").child("level").getValue(String::class.java) ?: "safe"

            val levelText = when (level) {
                "danger" -> "Nguy hiểm"
                "warning" -> "Cảnh báo"
                else -> "An toàn"
            }

            addBotMessage(
                "$name hiện tại:\n" +
                        "- Trạng thái: $levelText\n" +
                        "- Nhiệt độ: ${temp}°C\n" +
                        "- Độ ẩm: ${humidity}%\n" +
                        "- Ngưỡng: ${threshold}°C\n" +
                        "- Auto: ${if (auto) "ON" else "OFF"}\n" +
                        "- Quạt: ${if (fan) "ON" else "OFF"}\n" +
                        "- LED: ${if (led) "ON" else "OFF"}\n" +
                        "- Còi: ${if (buzzer) "ON" else "OFF"}"
            )
        }
    }

    private fun setDevice(zone: String, device: String, value: Boolean) {
        database.getReference("smart_farm")
            .child("zones")
            .child(zone)
            .child("control")
            .child(device)
            .setValue(value)
            .addOnSuccessListener {
                val deviceName = getDeviceName(device)
                val actionText = if (value) "bật" else "tắt"

                addBotMessage("Đã $actionText $deviceName cho Khu $zone.")
                addLog("Xaozhin AI đã $actionText $deviceName Khu $zone")
            }
            .addOnFailureListener {
                addBotMessage("Lỗi khi cập nhật thiết bị. Vui lòng thử lại.")
            }
    }

    private fun setThreshold(zone: String, threshold: Int) {
        database.getReference("smart_farm")
            .child("zones")
            .child(zone)
            .child("control")
            .child("temp_threshold")
            .setValue(threshold)
            .addOnSuccessListener {
                addBotMessage("Đã đặt ngưỡng nhiệt độ Khu $zone là ${threshold}°C.")
                addLog("Xaozhin AI đặt ngưỡng Khu $zone là ${threshold}°C")
            }
            .addOnFailureListener {
                addBotMessage("Lỗi khi đặt ngưỡng nhiệt độ.")
            }
    }

    private fun detectZone(text: String): String? {
        val regex = Regex("khu\\s*([a-z0-9_]+)")
        val match = regex.find(text)
        return match?.groupValues?.get(1)?.uppercase()
    }

    private fun detectDevice(text: String): String? {
        return when {
            text.contains("quat") || text.contains("fan") -> "fan"
            text.contains("den") || text.contains("led") -> "led"
            text.contains("coi") || text.contains("buzzer") -> "buzzer"
            else -> null
        }
    }

    private fun getDeviceName(device: String): String {
        return when (device) {
            "fan" -> "quạt"
            "led" -> "đèn LED"
            "buzzer" -> "còi"
            "auto" -> "auto mode"
            else -> device
        }
    }

    private fun detectAction(text: String): Boolean? {
        return when {
            text.contains("bat") || text.contains("mo") -> true
            text.contains("tat") || text.contains("dong") -> false
            else -> null
        }
    }

    private fun isStatusQuestion(text: String): Boolean {
        return text.contains("hien tai") ||
                text.contains("the nao") ||
                text.contains("trang thai") ||
                text.contains("kiem tra")
    }

    private fun extractNumber(text: String): Int? {
        val regex = Regex("\\d+")
        return regex.find(text)?.value?.toIntOrNull()
    }

    private fun normalize(input: String): String {
        val temp = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
        return temp.replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
            .replace("đ", "d")
    }

    private fun saveChat(sender: String, message: String) {
        val data = mapOf(
            "sender" to sender,
            "message" to message,
            "time" to currentTime()
        )

        database.getReference("smart_farm")
            .child("ai_chat")
            .push()
            .setValue(data)
    }

    private fun addLog(action: String) {
        val data = mapOf(
            "zone" to "AI",
            "action" to action,
            "time" to currentTime()
        )

        database.getReference("smart_farm")
            .child("logs")
            .push()
            .setValue(data)
    }

    private fun currentTime(): String {
        return SimpleDateFormat("HH:mm:ss dd/MM/yyyy", Locale.getDefault()).format(Date())
    }

    private fun formatTime(timestamp: Long): String {
        return SimpleDateFormat("HH:mm:ss dd/MM/yyyy", Locale.getDefault()).format(Date(timestamp))
    }

    private fun formatDelay(delayMs: Long): String {
        val seconds = delayMs / 1000

        return when {
            seconds < 60 -> "$seconds giây"
            seconds < 3600 -> "${seconds / 60} phút"
            else -> "${seconds / 3600} giờ"
        }
    }
}