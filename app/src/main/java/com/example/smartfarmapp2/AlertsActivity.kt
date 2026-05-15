package com.example.smartfarmapp2

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class AlertsActivity : AppCompatActivity() {

    private var selectedZone = "A"
    private var listeningZone = "A"
    private var selectedZoneName = "Khu A"

    private lateinit var txtAlertZone: TextView
    private lateinit var layoutAlertZones: LinearLayout

    private lateinit var cardTempAlert: MaterialCardView
    private lateinit var cardHumidityAlert: MaterialCardView
    private lateinit var cardSystemStatus: MaterialCardView

    private lateinit var txtTempAlertTitle: TextView
    private lateinit var txtTempAlertDesc: TextView
    private lateinit var txtHumidityAlertTitle: TextView
    private lateinit var txtHumidityAlertDesc: TextView
    private lateinit var txtSystemTitle: TextView
    private lateinit var txtSystemDesc: TextView

    private val database = FirebaseDatabase.getInstance(
        "https://smartfarmapp-65ac8-default-rtdb.asia-southeast1.firebasedatabase.app/"
    )

    private var zoneListener: ValueEventListener? = null
    private var zonesListListener: ValueEventListener? = null
    private var hasStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_alerts)

        selectedZone = getSharedPreferences("SMART_FARM", MODE_PRIVATE)
            .getString("selected_zone", "A") ?: "A"

        txtAlertZone = findViewById(R.id.txtAlertZone)
        layoutAlertZones = findViewById(R.id.layoutAlertZones)

        cardTempAlert = findViewById(R.id.cardTempAlert)
        cardHumidityAlert = findViewById(R.id.cardHumidityAlert)
        cardSystemStatus = findViewById(R.id.cardSystemStatus)

        txtTempAlertTitle = findViewById(R.id.txtTempAlertTitle)
        txtTempAlertDesc = findViewById(R.id.txtTempAlertDesc)
        txtHumidityAlertTitle = findViewById(R.id.txtHumidityAlertTitle)
        txtHumidityAlertDesc = findViewById(R.id.txtHumidityAlertDesc)
        txtSystemTitle = findViewById(R.id.txtSystemTitle)
        txtSystemDesc = findViewById(R.id.txtSystemDesc)

        setupNavigation()
        listenZonesList()
        listenCurrentZone()

        hasStarted = true
    }

    override fun onResume() {
        super.onResume()

        if (hasStarted) {
            selectedZone = getSharedPreferences("SMART_FARM", MODE_PRIVATE)
                .getString("selected_zone", "A") ?: "A"

            listenZonesList()
            listenCurrentZone()
        }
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
                layoutAlertZones.removeAllViews()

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

            override fun onCancelled(error: DatabaseError) {}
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
            listenZonesList()
            listenCurrentZone()
        }

        layoutAlertZones.addView(button)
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
                if (!snapshot.exists()) {
                    txtAlertZone.text = "Khu $selectedZone không tồn tại"
                    txtSystemTitle.text = "Không có dữ liệu"
                    txtSystemTitle.setTextColor(Color.parseColor("#D32F2F"))
                    txtSystemDesc.text = "Vui lòng chọn lại khu hợp lệ."
                    cardSystemStatus.setStrokeColor(Color.parseColor("#D32F2F"))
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

                val threshold = snapshot.child("control")
                    .child("temp_threshold")
                    .getValue(Int::class.java) ?: 30

                val fan = snapshot.child("control")
                    .child("fan")
                    .getValue(Boolean::class.java) ?: false

                val led = snapshot.child("control")
                    .child("led")
                    .getValue(Boolean::class.java) ?: false

                val buzzer = snapshot.child("control")
                    .child("buzzer")
                    .getValue(Boolean::class.java) ?: false

                updateAlerts(
                    temp = temp,
                    humidity = humidity,
                    threshold = threshold,
                    fan = fan,
                    led = led,
                    buzzer = buzzer
                )
            }

            override fun onCancelled(error: DatabaseError) {
                txtSystemTitle.text = "Lỗi Firebase"
                txtSystemTitle.setTextColor(Color.parseColor("#D32F2F"))
                txtSystemDesc.text = error.message
                cardSystemStatus.setStrokeColor(Color.parseColor("#D32F2F"))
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

    private fun updateAlerts(
        temp: Int,
        humidity: Int,
        threshold: Int,
        fan: Boolean,
        led: Boolean,
        buzzer: Boolean
    ) {
        txtAlertZone.text = "Đang xem: $selectedZoneName"

        val tempWarning = temp > threshold
        val tempDanger = temp > threshold + 5

        val humidityWarning = humidity >= 80
        val humidityDanger = humidity >= 90

        val level = when {
            tempDanger || humidityDanger || buzzer -> "danger"
            tempWarning || humidityWarning -> "warning"
            else -> "safe"
        }

        updateTemperatureCard(
            temp = temp,
            threshold = threshold,
            warning = tempWarning,
            danger = tempDanger
        )

        updateHumidityCard(
            humidity = humidity,
            warning = humidityWarning,
            danger = humidityDanger
        )

        updateSystemCard(
            level = level,
            fan = fan,
            led = led,
            buzzer = buzzer
        )
    }

    private fun updateTemperatureCard(
        temp: Int,
        threshold: Int,
        warning: Boolean,
        danger: Boolean
    ) {
        when {
            danger -> {
                cardTempAlert.setStrokeColor(Color.parseColor("#D32F2F"))
                txtTempAlertTitle.text = "$selectedZoneName - Nhiệt độ nguy hiểm"
                txtTempAlertTitle.setTextColor(Color.parseColor("#D32F2F"))
                txtTempAlertDesc.text =
                    "Nhiệt độ hiện tại ${temp}°C, vượt mức nguy hiểm so với ngưỡng ${threshold}°C."
            }

            warning -> {
                cardTempAlert.setStrokeColor(Color.parseColor("#F57C00"))
                txtTempAlertTitle.text = "$selectedZoneName - Nhiệt độ cảnh báo"
                txtTempAlertTitle.setTextColor(Color.parseColor("#F57C00"))
                txtTempAlertDesc.text =
                    "Nhiệt độ hiện tại ${temp}°C, đã vượt ngưỡng ${threshold}°C."
            }

            else -> {
                cardTempAlert.setStrokeColor(Color.parseColor("#43A047"))
                txtTempAlertTitle.text = "$selectedZoneName - Nhiệt độ ổn định"
                txtTempAlertTitle.setTextColor(Color.parseColor("#2E7D32"))
                txtTempAlertDesc.text =
                    "Nhiệt độ hiện tại ${temp}°C, đang ở mức an toàn."
            }
        }
    }

    private fun updateHumidityCard(
        humidity: Int,
        warning: Boolean,
        danger: Boolean
    ) {
        when {
            danger -> {
                cardHumidityAlert.setStrokeColor(Color.parseColor("#D32F2F"))
                txtHumidityAlertTitle.text = "$selectedZoneName - Độ ẩm nguy hiểm"
                txtHumidityAlertTitle.setTextColor(Color.parseColor("#D32F2F"))
                txtHumidityAlertDesc.text =
                    "Độ ẩm hiện tại ${humidity}%, đã đạt mức nguy hiểm."
            }

            warning -> {
                cardHumidityAlert.setStrokeColor(Color.parseColor("#F57C00"))
                txtHumidityAlertTitle.text = "$selectedZoneName - Độ ẩm cao"
                txtHumidityAlertTitle.setTextColor(Color.parseColor("#F57C00"))
                txtHumidityAlertDesc.text =
                    "Độ ẩm hiện tại ${humidity}%, cần theo dõi thêm."
            }

            else -> {
                cardHumidityAlert.setStrokeColor(Color.parseColor("#43A047"))
                txtHumidityAlertTitle.text = "$selectedZoneName - Độ ẩm ổn định"
                txtHumidityAlertTitle.setTextColor(Color.parseColor("#2E7D32"))
                txtHumidityAlertDesc.text =
                    "Độ ẩm hiện tại ${humidity}%, đang ở mức bình thường."
            }
        }
    }

    private fun updateSystemCard(
        level: String,
        fan: Boolean,
        led: Boolean,
        buzzer: Boolean
    ) {
        when (level) {
            "danger" -> {
                cardSystemStatus.setStrokeColor(Color.parseColor("#D32F2F"))
                txtSystemTitle.text = "$selectedZoneName - Mức 3 nguy hiểm"
                txtSystemTitle.setTextColor(Color.parseColor("#D32F2F"))
                txtSystemDesc.text =
                    "Quạt: ${if (fan) "ON" else "OFF"} | LED: ${if (led) "ON" else "OFF"} | Còi: ${if (buzzer) "ON" else "OFF"}"
            }

            "warning" -> {
                cardSystemStatus.setStrokeColor(Color.parseColor("#F57C00"))
                txtSystemTitle.text = "$selectedZoneName - Mức 2 cảnh báo"
                txtSystemTitle.setTextColor(Color.parseColor("#F57C00"))
                txtSystemDesc.text =
                    "Hệ thống cần theo dõi. Quạt và LED sẽ được kích hoạt khi Auto mode bật."
            }

            else -> {
                cardSystemStatus.setStrokeColor(Color.parseColor("#43A047"))
                txtSystemTitle.text = "$selectedZoneName - Mức 1 an toàn"
                txtSystemTitle.setTextColor(Color.parseColor("#2E7D32"))
                txtSystemDesc.text =
                    "Không có cảnh báo nào. Môi trường đang ổn định."
            }
        }
    }

    private fun setupNavigation() {
        val bottomNavigation =
            findViewById<BottomNavigationView>(R.id.bottomNavigation)

        bottomNavigation.selectedItemId = R.id.nav_alerts

        bottomNavigation.setOnItemSelectedListener {
            when (it.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, HomeActivity::class.java))
                    finish()
                    true
                }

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

                R.id.nav_alerts -> true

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