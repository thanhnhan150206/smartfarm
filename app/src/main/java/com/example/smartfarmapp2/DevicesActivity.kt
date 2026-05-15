package com.example.smartfarmapp2

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DevicesActivity : AppCompatActivity() {

    private var selectedZone = "A"
    private var listeningZone = "A"
    private var selectedZoneName = "Khu A"

    private lateinit var txtCurrentZone: TextView
    private lateinit var layoutDeviceZones: LinearLayout

    private lateinit var switchAuto: SwitchMaterial
    private lateinit var switchFan: SwitchMaterial
    private lateinit var switchLed: SwitchMaterial
    private lateinit var switchBuzzer: SwitchMaterial

    private lateinit var seekTemp: SeekBar
    private lateinit var txtTempValue: TextView
    private lateinit var txtFanStatus: TextView
    private lateinit var txtLedStatus: TextView
    private lateinit var txtBuzzerStatus: TextView

    private var currentAutoMode = false
    private var isUpdatingFromFirebase = false
    private var isAutoWriting = false
    private var hasStarted = false

    private val database = FirebaseDatabase.getInstance(
        "https://smartfarmapp-65ac8-default-rtdb.asia-southeast1.firebasedatabase.app/"
    )

    private var zoneListener: ValueEventListener? = null
    private var zonesListListener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_devices)

        selectedZone = getSharedPreferences("SMART_FARM", MODE_PRIVATE)
            .getString("selected_zone", "A") ?: "A"

        txtCurrentZone = findViewById(R.id.txtCurrentZone)
        layoutDeviceZones = findViewById(R.id.layoutDeviceZones)

        switchAuto = findViewById(R.id.switchAuto)
        switchFan = findViewById(R.id.switchFan)
        switchLed = findViewById(R.id.switchLed)
        switchBuzzer = findViewById(R.id.switchBuzzer)

        seekTemp = findViewById(R.id.seekTemp)
        txtTempValue = findViewById(R.id.txtTempValue)
        txtFanStatus = findViewById(R.id.txtFanStatus)
        txtLedStatus = findViewById(R.id.txtLedStatus)
        txtBuzzerStatus = findViewById(R.id.txtBuzzerStatus)

        setupNavigation()
        attachControlListeners()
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

    private fun zoneRef() =
        database.getReference("smart_farm")
            .child("zones")
            .child(selectedZone)

    private fun controlRef() =
        zoneRef().child("control")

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
                layoutDeviceZones.removeAllViews()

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
                Log.e("DEVICES_ZONES", "Firebase Error: ${error.message}")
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
            listenZonesList()
            listenCurrentZone()
        }

        layoutDeviceZones.addView(button)
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    private fun listenCurrentZone() {
        removeZoneListener()
        listeningZone = selectedZone

        val ref = database.getReference("smart_farm")
            .child("zones")
            .child(selectedZone)

        Log.d("DEVICES_FIREBASE", "Đang lắng nghe: smart_farm/zones/$selectedZone")

        zoneListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (isAutoWriting) return

                if (!snapshot.exists()) {
                    txtCurrentZone.text = "Khu $selectedZone không tồn tại"
                    return
                }

                selectedZoneName = snapshot.child("name")
                    .getValue(String::class.java) ?: "Khu $selectedZone"

                val auto = snapshot.child("control").child("auto")
                    .getValue(Boolean::class.java) ?: false

                val fan = snapshot.child("control").child("fan")
                    .getValue(Boolean::class.java) ?: false

                val led = snapshot.child("control").child("led")
                    .getValue(Boolean::class.java) ?: false

                val buzzer = snapshot.child("control").child("buzzer")
                    .getValue(Boolean::class.java) ?: false

                val threshold = snapshot.child("control").child("temp_threshold")
                    .getValue(Int::class.java) ?: 30

                val temperature = snapshot.child("sensor").child("temperature")
                    .getValue(Int::class.java) ?: 0

                val humidity = snapshot.child("sensor").child("humidity")
                    .getValue(Int::class.java) ?: 0

                Log.d(
                    "DEVICES_FIREBASE",
                    "Zone=$selectedZone | auto=$auto | temp=$temperature | humidity=$humidity | fan=$fan | led=$led | buzzer=$buzzer | threshold=$threshold"
                )

                if (auto) {
                    handleAutoMode(
                        temperature = temperature,
                        humidity = humidity,
                        threshold = threshold,
                        oldFan = fan,
                        oldLed = led,
                        oldBuzzer = buzzer
                    )
                } else {
                    updateUIFromFirebase(auto, fan, led, buzzer, threshold)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(
                    this@DevicesActivity,
                    "Lỗi Firebase: ${error.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        ref.addValueEventListener(zoneListener!!)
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

    private fun handleAutoMode(
        temperature: Int,
        humidity: Int,
        threshold: Int,
        oldFan: Boolean,
        oldLed: Boolean,
        oldBuzzer: Boolean
    ) {
        val level = calculateLevel(temperature, humidity, threshold)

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

        updateUIFromFirebase(
            auto = true,
            fan = newFan,
            led = newLed,
            buzzer = newBuzzer,
            threshold = threshold
        )

        val hasChanged =
            newFan != oldFan ||
                    newLed != oldLed ||
                    newBuzzer != oldBuzzer

        if (hasChanged) {
            isAutoWriting = true

            val updates = mapOf<String, Any>(
                "fan" to newFan,
                "led" to newLed,
                "buzzer" to newBuzzer
            )

            controlRef().updateChildren(updates)
                .addOnSuccessListener {
                    addLog("Auto cập nhật $selectedZoneName: $level")
                    updateStatus(level, temperature, humidity)
                }
                .addOnCompleteListener {
                    isAutoWriting = false
                }
        } else {
            updateStatus(level, temperature, humidity)
        }
    }

    private fun calculateLevel(temp: Int, humidity: Int, threshold: Int): String {
        val danger = temp > threshold + 5 || humidity >= 90
        val warning = temp > threshold || humidity >= 80

        return when {
            danger -> "danger"
            warning -> "warning"
            else -> "safe"
        }
    }

    private fun updateStatus(level: String, temperature: Int, humidity: Int) {
        val message = when (level) {
            "danger" -> "Mức 3: $selectedZoneName nguy hiểm"
            "warning" -> "Mức 2: $selectedZoneName cần theo dõi"
            else -> "Mức 1: $selectedZoneName an toàn"
        }

        val data = mapOf(
            "level" to level,
            "message" to message,
            "temperature" to temperature,
            "humidity" to humidity,
            "updated_at" to currentTime()
        )

        zoneRef().child("status").updateChildren(data)
    }

    private fun updateUIFromFirebase(
        auto: Boolean,
        fan: Boolean,
        led: Boolean,
        buzzer: Boolean,
        threshold: Int
    ) {
        isUpdatingFromFirebase = true
        detachControlListeners()

        currentAutoMode = auto

        txtCurrentZone.text = "Đang chọn: $selectedZoneName"

        switchAuto.isChecked = auto
        switchFan.isChecked = fan
        switchLed.isChecked = led
        switchBuzzer.isChecked = buzzer

        seekTemp.progress = threshold
        txtTempValue.text = "Ngưỡng nhiệt độ: $threshold°C"

        txtFanStatus.text = if (auto) {
            "Trạng thái: ${if (fan) "ON" else "OFF"} - Auto đang điều khiển"
        } else {
            "Trạng thái: ${if (fan) "ON" else "OFF"}"
        }

        txtLedStatus.text = if (auto) {
            "Trạng thái: ${if (led) "ON" else "OFF"} - Auto đang điều khiển"
        } else {
            "Trạng thái: ${if (led) "ON" else "OFF"}"
        }

        txtBuzzerStatus.text = if (auto) {
            "Trạng thái: ${if (buzzer) "ON" else "OFF"} - Auto đang điều khiển"
        } else {
            "Trạng thái: ${if (buzzer) "ON" else "OFF"}"
        }

        switchFan.isEnabled = !auto
        switchLed.isEnabled = !auto
        switchBuzzer.isEnabled = !auto

        switchFan.alpha = if (auto) 0.45f else 1f
        switchLed.alpha = if (auto) 0.45f else 1f
        switchBuzzer.alpha = if (auto) 0.45f else 1f

        isUpdatingFromFirebase = false
        attachControlListeners()
    }

    private fun detachControlListeners() {
        switchAuto.setOnCheckedChangeListener(null)
        switchFan.setOnCheckedChangeListener(null)
        switchLed.setOnCheckedChangeListener(null)
        switchBuzzer.setOnCheckedChangeListener(null)
        seekTemp.setOnSeekBarChangeListener(null)
    }

    private fun attachControlListeners() {
        switchAuto.setOnCheckedChangeListener { _, isChecked ->
            if (isUpdatingFromFirebase) return@setOnCheckedChangeListener

            currentAutoMode = isChecked

            controlRef().child("auto")
                .setValue(isChecked)
                .addOnSuccessListener {
                    Log.d("DEVICES_FIREBASE", "AUTO UPDATED SUCCESS = $isChecked")

                    Toast.makeText(
                        this,
                        if (isChecked) "Đã bật Auto mode" else "Đã tắt Auto mode",
                        Toast.LENGTH_SHORT
                    ).show()

                    addLog("${if (isChecked) "Bật" else "Tắt"} Auto mode $selectedZoneName")
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Lỗi cập nhật Auto", Toast.LENGTH_SHORT).show()
                    switchAuto.isChecked = !isChecked
                }
        }

        switchFan.setOnCheckedChangeListener { _, isChecked ->
            if (isUpdatingFromFirebase) return@setOnCheckedChangeListener

            if (currentAutoMode) {
                Toast.makeText(this, "Auto mode đang bật", Toast.LENGTH_SHORT).show()
                switchFan.isChecked = !isChecked
                return@setOnCheckedChangeListener
            }

            controlRef().child("fan")
                .setValue(isChecked)
                .addOnSuccessListener {
                    Log.d("DEVICES_FIREBASE", "FAN UPDATED SUCCESS = $isChecked")
                    if (isChecked) increaseFanCount()
                    addLog("${if (isChecked) "Bật" else "Tắt"} quạt $selectedZoneName")
                }
                .addOnFailureListener {
                    switchFan.isChecked = !isChecked
                    Toast.makeText(this, "Lỗi cập nhật quạt", Toast.LENGTH_SHORT).show()
                }
        }

        switchLed.setOnCheckedChangeListener { _, isChecked ->
            if (isUpdatingFromFirebase) return@setOnCheckedChangeListener

            if (currentAutoMode) {
                Toast.makeText(this, "Auto mode đang bật", Toast.LENGTH_SHORT).show()
                switchLed.isChecked = !isChecked
                return@setOnCheckedChangeListener
            }

            controlRef().child("led")
                .setValue(isChecked)
                .addOnSuccessListener {
                    Log.d("DEVICES_FIREBASE", "LED UPDATED SUCCESS = $isChecked")
                    addLog("${if (isChecked) "Bật" else "Tắt"} LED $selectedZoneName")
                }
                .addOnFailureListener {
                    switchLed.isChecked = !isChecked
                    Toast.makeText(this, "Lỗi cập nhật LED", Toast.LENGTH_SHORT).show()
                }
        }

        switchBuzzer.setOnCheckedChangeListener { _, isChecked ->
            if (isUpdatingFromFirebase) return@setOnCheckedChangeListener

            if (currentAutoMode) {
                Toast.makeText(this, "Auto mode đang bật", Toast.LENGTH_SHORT).show()
                switchBuzzer.isChecked = !isChecked
                return@setOnCheckedChangeListener
            }

            controlRef().child("buzzer")
                .setValue(isChecked)
                .addOnSuccessListener {
                    Log.d("DEVICES_FIREBASE", "BUZZER UPDATED SUCCESS = $isChecked")
                    if (isChecked) increaseAlertCount()
                    addLog("${if (isChecked) "Bật" else "Tắt"} còi $selectedZoneName")
                }
                .addOnFailureListener {
                    switchBuzzer.isChecked = !isChecked
                    Toast.makeText(this, "Lỗi cập nhật còi", Toast.LENGTH_SHORT).show()
                }
        }

        seekTemp.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                txtTempValue.text = "Ngưỡng nhiệt độ: $progress°C"

                if (fromUser && !isUpdatingFromFirebase) {
                    controlRef().child("temp_threshold")
                        .setValue(progress)
                        .addOnSuccessListener {
                            addLog("Đổi ngưỡng $selectedZoneName thành $progress°C")
                        }
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}

            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    private fun increaseFanCount() {
        val ref = zoneRef().child("stats").child("fan_on_count")

        ref.get().addOnSuccessListener {
            val current = it.getValue(Int::class.java) ?: 0
            ref.setValue(current + 1)
        }
    }

    private fun increaseAlertCount() {
        val ref = zoneRef().child("stats").child("alert_count")

        ref.get().addOnSuccessListener {
            val current = it.getValue(Int::class.java) ?: 0
            ref.setValue(current + 1)
        }
    }

    private fun addLog(action: String) {
        val logData = mapOf(
            "zone" to selectedZone,
            "action" to action,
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

    private fun setupNavigation() {
        val bottomNavigation = findViewById<BottomNavigationView>(R.id.bottomNavigation)
        bottomNavigation.selectedItemId = R.id.nav_devices

        bottomNavigation.setOnItemSelectedListener {
            when (it.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, HomeActivity::class.java))
                    finish()
                    true
                }

                R.id.nav_devices -> true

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