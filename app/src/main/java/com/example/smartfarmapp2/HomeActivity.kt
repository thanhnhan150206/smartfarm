package com.example.smartfarmapp2

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HomeActivity : AppCompatActivity() {

    private var selectedZone = "A"
    private var listeningZone = "A"
    private var selectedZoneName = "Khu A"

    private lateinit var txtHomeZone: TextView
    private lateinit var txtSmartStatus: TextView
    private lateinit var txtSmartTitle: TextView
    private lateinit var txtSmartDesc: TextView
    private lateinit var cardSmartStatus: MaterialCardView

    private lateinit var layoutHomeZones: LinearLayout
    private lateinit var btnGoDevices: MaterialButton

    private lateinit var txtTemperature: TextView
    private lateinit var txtHumidity: TextView
    private lateinit var txtFan: TextView
    private lateinit var txtLed: TextView
    private lateinit var txtBuzzer: TextView

    private val database = FirebaseDatabase.getInstance(
        "https://smartfarmapp-65ac8-default-rtdb.asia-southeast1.firebasedatabase.app/"
    )

    private var zoneListener: ValueEventListener? = null
    private var zonesListListener: ValueEventListener? = null

    private var isWritingAutoState = false
    private var lastStatusLevel = ""
    private var lastHistoryTemp: Int? = null
    private var lastHistoryHumidity: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        requestNotificationPermissionIfNeeded()

        selectedZone = getSharedPreferences("SMART_FARM", MODE_PRIVATE)
            .getString("selected_zone", "A") ?: "A"

        txtHomeZone = findViewById(R.id.txtHomeZone)
        txtSmartStatus = findViewById(R.id.txtSmartStatus)
        txtSmartTitle = findViewById(R.id.txtSmartTitle)
        txtSmartDesc = findViewById(R.id.txtSmartDesc)
        cardSmartStatus = findViewById(R.id.cardSmartStatus)

        layoutHomeZones = findViewById(R.id.layoutHomeZones)
        btnGoDevices = findViewById(R.id.btnGoDevices)

        txtTemperature = findViewById(R.id.txtTemperature)
        txtHumidity = findViewById(R.id.txtHumidity)
        txtFan = findViewById(R.id.txtFan)
        txtLed = findViewById(R.id.txtLed)
        txtBuzzer = findViewById(R.id.txtBuzzer)

        btnGoDevices.setOnClickListener {
            saveSelectedZone()
            startActivity(Intent(this, DevicesActivity::class.java))
        }

        setupNavigation()
        listenZonesList()
        listenCurrentZone()
    }

    override fun onResume() {
        super.onResume()

        selectedZone = getSharedPreferences("SMART_FARM", MODE_PRIVATE)
            .getString("selected_zone", "A") ?: "A"

        resetLocalTrackers()
        listenZonesList()
        listenCurrentZone()
    }

    override fun onPause() {
        super.onPause()
        removeZoneListener()
    }

    override fun onDestroy() {
        super.onDestroy()
        removeZoneListener()
        removeZonesListListener()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

            if (!granted) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
    }

    private fun resetLocalTrackers() {
        lastStatusLevel = ""
        lastHistoryTemp = null
        lastHistoryHumidity = null
    }

    private fun saveSelectedZone() {
        getSharedPreferences("SMART_FARM", MODE_PRIVATE)
            .edit()
            .putString("selected_zone", selectedZone)
            .apply()

        database.getReference("smart_farm")
            .child("selected_zone")
            .setValue(selectedZone)
    }

    private fun listenZonesList() {
        removeZonesListListener()

        val zonesRef = database.getReference("smart_farm")
            .child("zones")

        zonesListListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                layoutHomeZones.removeAllViews()

                val zones = mutableListOf<Pair<String, String>>()

                for (zoneSnap in snapshot.children) {
                    val id = zoneSnap.key ?: continue

                    val name = zoneSnap.child("name")
                        .getValue(String::class.java) ?: "Khu $id"

                    zones.add(id to name)
                }

                zones.sortBy { it.first }

                for ((id, name) in zones) {
                    addZoneButton(id, name)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("HOME_ZONES", "Firebase Error: ${error.message}")
            }
        }

        zonesRef.addValueEventListener(zonesListListener!!)
    }

    private fun removeZonesListListener() {
        zonesListListener?.let {
            database.getReference("smart_farm")
                .child("zones")
                .removeEventListener(it)
        }

        zonesListListener = null
    }

    private fun addZoneButton(zoneId: String, zoneName: String) {
        val button = MaterialButton(this)

        button.text = zoneName
        button.isAllCaps = false
        button.cornerRadius = dpToPx(18)
        button.minWidth = dpToPx(95)
        button.minimumWidth = dpToPx(95)
        button.setPadding(dpToPx(18), 0, dpToPx(18), 0)

        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        params.setMargins(0, 0, dpToPx(10), 0)
        button.layoutParams = params

        if (zoneId == selectedZone) {
            button.setBackgroundColor(Color.parseColor("#1B5E20"))
            button.setTextColor(Color.WHITE)
        } else {
            button.setBackgroundColor(Color.parseColor("#C8E6C9"))
            button.setTextColor(Color.parseColor("#1B5E20"))
        }

        button.setOnClickListener {
            selectedZone = zoneId
            selectedZoneName = zoneName
            saveSelectedZone()
            resetLocalTrackers()
            listenZonesList()
            listenCurrentZone()
        }

        layoutHomeZones.addView(button)
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    private fun listenCurrentZone() {
        removeZoneListener()

        listeningZone = selectedZone

        val zoneRef = database.getReference("smart_farm")
            .child("zones")
            .child(selectedZone)

        zoneListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (isWritingAutoState) return

                if (!snapshot.exists()) {
                    txtHomeZone.text = "Khu $selectedZone không tồn tại"
                    txtSmartStatus.text = "Trạng thái: Không có dữ liệu"
                    txtSmartTitle.text = "Vui lòng chọn lại khu"
                    txtSmartDesc.text = "Hãy vào Profile → Quản lý khu để chọn khu hợp lệ."
                    return
                }

                selectedZoneName = snapshot.child("name")
                    .getValue(String::class.java) ?: "Khu $selectedZone"

                val temp = snapshot.child("sensor")
                    .child("temperature")
                    .getValue(Int::class.java) ?: 0

                val humidity = snapshot.child("sensor")
                    .child("humidity")
                    .getValue(Int::class.java) ?: 0

                val fan = snapshot.child("control")
                    .child("fan")
                    .getValue(Boolean::class.java) ?: false

                val led = snapshot.child("control")
                    .child("led")
                    .getValue(Boolean::class.java) ?: false

                val buzzer = snapshot.child("control")
                    .child("buzzer")
                    .getValue(Boolean::class.java) ?: false

                val auto = snapshot.child("control")
                    .child("auto")
                    .getValue(Boolean::class.java) ?: false

                val threshold = snapshot.child("control")
                    .child("temp_threshold")
                    .getValue(Int::class.java) ?: 30

                Log.d(
                    "HOME_FIREBASE",
                    "Zone=$selectedZone Temp=$temp Humidity=$humidity Auto=$auto Fan=$fan Led=$led Buzzer=$buzzer"
                )

                saveSensorHistoryIfNeeded(temp, humidity)

                if (auto) {
                    runAutoMode(temp, humidity, threshold, fan, led, buzzer)
                } else {
                    updateUI(temp, humidity, threshold, fan, led, buzzer)
                    updateStatusInFirebase(temp, humidity, threshold)

                    val level = calculateLevel(temp, humidity, threshold)
                    addWarningLogIfNeeded(level, temp, humidity)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("HOME_FIREBASE", "Firebase Error: ${error.message}")
            }
        }

        zoneRef.addValueEventListener(zoneListener!!)
    }

    private fun removeZoneListener() {
        zoneListener?.let {
            database.getReference("smart_farm")
                .child("zones")
                .child(listeningZone)
                .removeEventListener(it)
        }

        zoneListener = null
    }

    private fun runAutoMode(
        temp: Int,
        humidity: Int,
        threshold: Int,
        oldFan: Boolean,
        oldLed: Boolean,
        oldBuzzer: Boolean
    ) {
        val level = calculateLevel(temp, humidity, threshold)

        val newFan: Boolean
        val newLed: Boolean
        val newBuzzer: Boolean

        when (level) {
            "danger" -> {
                newFan = true
                newLed = true
                newBuzzer = true
            }

            "warning" -> {
                newFan = true
                newLed = true
                newBuzzer = false
            }

            else -> {
                newFan = false
                newLed = false
                newBuzzer = false
            }
        }

        val hasChanged =
            newFan != oldFan ||
                    newLed != oldLed ||
                    newBuzzer != oldBuzzer

        if (hasChanged) {
            isWritingAutoState = true

            val updates = mapOf<String, Any>(
                "fan" to newFan,
                "led" to newLed,
                "buzzer" to newBuzzer
            )

            database.getReference("smart_farm")
                .child("zones")
                .child(selectedZone)
                .child("control")
                .updateChildren(updates)
                .addOnCompleteListener {
                    isWritingAutoState = false
                }
        }

        updateUI(temp, humidity, threshold, newFan, newLed, newBuzzer)
        updateStatusInFirebase(temp, humidity, threshold)
        addWarningLogIfNeeded(level, temp, humidity)
    }

    private fun calculateLevel(temp: Int, humidity: Int, threshold: Int): String {
        val warningLevel = temp > threshold || humidity >= 80
        val dangerLevel = temp > threshold + 5 || humidity >= 90

        return when {
            dangerLevel -> "danger"
            warningLevel -> "warning"
            else -> "safe"
        }
    }

    private fun saveSensorHistoryIfNeeded(temp: Int, humidity: Int) {
        if (lastHistoryTemp == temp && lastHistoryHumidity == humidity) return

        lastHistoryTemp = temp
        lastHistoryHumidity = humidity

        val historyData = mapOf(
            "temperature" to temp,
            "humidity" to humidity,
            "time" to SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date()),
            "date" to SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date()),
            "timestamp" to System.currentTimeMillis()
        )

        val historyRef = database.getReference("smart_farm")
            .child("zones")
            .child(selectedZone)
            .child("sensor_history")

        val newItemRef = historyRef.push()

        newItemRef.setValue(historyData).addOnSuccessListener {
            historyRef.get().addOnSuccessListener { snapshot ->
                if (snapshot.childrenCount > 20) {
                    val extraCount = snapshot.childrenCount - 20

                    snapshot.children
                        .take(extraCount.toInt())
                        .forEach {
                            it.ref.removeValue()
                        }
                }
            }
        }
    }

    private fun updateStatusInFirebase(
        temp: Int,
        humidity: Int,
        threshold: Int
    ) {
        val level = calculateLevel(temp, humidity, threshold)

        val message = when (level) {
            "danger" -> "Mức 3: $selectedZoneName nguy hiểm"
            "warning" -> "Mức 2: $selectedZoneName cần theo dõi"
            else -> "Mức 1: $selectedZoneName an toàn"
        }

        val statusData = mapOf(
            "level" to level,
            "message" to message,
            "updated_at" to currentDateTime()
        )

        database.getReference("smart_farm")
            .child("zones")
            .child(selectedZone)
            .child("status")
            .updateChildren(statusData)
    }

    private fun addWarningLogIfNeeded(level: String, temp: Int, humidity: Int) {
        if (level == lastStatusLevel) return

        lastStatusLevel = level

        val action = when (level) {
            "danger" -> "Mức 3 nguy hiểm: $selectedZoneName - Nhiệt độ ${temp}°C, độ ẩm ${humidity}%. Bật quạt, LED và còi."
            "warning" -> "Mức 2 cảnh báo: $selectedZoneName - Nhiệt độ ${temp}°C, độ ẩm ${humidity}%. Bật quạt và LED."
            else -> "Mức 1 an toàn: $selectedZoneName - Nhiệt độ ${temp}°C, độ ẩm ${humidity}%. Tắt toàn bộ thiết bị."
        }

        addSystemLog(selectedZone, action)

        if (level == "danger") {
            NotificationHelper.showAlert(
                this,
                "⚠️ Cảnh báo nguy hiểm $selectedZoneName",
                "Nhiệt độ ${temp}°C, độ ẩm ${humidity}%. Quạt, LED và còi đã được kích hoạt."
            )
        }
    }

    private fun addSystemLog(zone: String, action: String) {
        val logData = mapOf(
            "zone" to zone,
            "action" to action,
            "time" to currentDateTime()
        )

        database.getReference("smart_farm")
            .child("logs")
            .push()
            .setValue(logData)
    }

    private fun currentDateTime(): String {
        return SimpleDateFormat("HH:mm:ss dd/MM/yyyy", Locale.getDefault()).format(Date())
    }

    private fun updateUI(
        temp: Int,
        humidity: Int,
        threshold: Int,
        fan: Boolean,
        led: Boolean,
        buzzer: Boolean
    ) {
        txtHomeZone.text = "Đang xem: $selectedZoneName"

        txtTemperature.text = "${temp}°C"
        txtHumidity.text = "${humidity}%"

        txtFan.text = "$selectedZoneName - Quạt: " + if (fan) "ON" else "OFF"
        txtLed.text = "$selectedZoneName - LED: " + if (led) "ON" else "OFF"
        txtBuzzer.text = "$selectedZoneName - Còi: " + if (buzzer) "ON" else "OFF"

        updateSmartStatus(temp, humidity, threshold)
    }

    private fun updateSmartStatus(
        temp: Int,
        humidity: Int,
        threshold: Int
    ) {
        val level = calculateLevel(temp, humidity, threshold)

        when (level) {
            "danger" -> {
                cardSmartStatus.setStrokeColor(Color.parseColor("#D32F2F"))

                txtSmartStatus.text = "Trạng thái: Nguy hiểm"
                txtSmartTitle.text = "$selectedZoneName cần xử lý ngay"
                txtSmartDesc.text = "Mức 3: Quạt, LED và còi đã được kích hoạt."

                txtSmartTitle.setTextColor(Color.parseColor("#D32F2F"))
            }

            "warning" -> {
                cardSmartStatus.setStrokeColor(Color.parseColor("#F57C00"))

                txtSmartStatus.text = "Trạng thái: Cảnh báo"
                txtSmartTitle.text = "$selectedZoneName cần theo dõi"
                txtSmartDesc.text = "Mức 2: Quạt và LED đã được kích hoạt."

                txtSmartTitle.setTextColor(Color.parseColor("#F57C00"))
            }

            else -> {
                cardSmartStatus.setStrokeColor(Color.parseColor("#43A047"))

                txtSmartStatus.text = "Trạng thái: An toàn"
                txtSmartTitle.text = "$selectedZoneName đang an toàn"
                txtSmartDesc.text = "Mức 1: Môi trường ổn định, không có cảnh báo."

                txtSmartTitle.setTextColor(Color.parseColor("#2E7D32"))
            }
        }
    }

    private fun setupNavigation() {
        val bottomNavigation =
            findViewById<BottomNavigationView>(R.id.bottomNavigation)

        bottomNavigation.selectedItemId = R.id.nav_home

        bottomNavigation.setOnItemSelectedListener {
            when (it.itemId) {
                R.id.nav_home -> true

                R.id.nav_devices -> {
                    startActivity(Intent(this, DevicesActivity::class.java))
                    finish()
                    true
                }

                R.id.nav_analytics -> {
                    startActivity(Intent(this, AnalyticsActivity::class.java))
                    finish()
                    true
                }

                R.id.nav_alerts -> {
                    startActivity(Intent(this, AlertsActivity::class.java))
                    finish()
                    true
                }

                R.id.nav_profile -> {
                    startActivity(Intent(this, ProfileActivity::class.java))
                    finish()
                    true
                }

                else -> false
            }
        }
    }
}