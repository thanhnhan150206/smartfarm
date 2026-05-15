package com.example.smartfarmapp2

import android.graphics.Color
import android.os.Bundle
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private var selectedZone = "A"
    private var listeningZone = "A"

    private lateinit var txtSettingsZone: TextView
    private lateinit var btnSettingsZoneA: MaterialButton
    private lateinit var btnSettingsZoneB: MaterialButton

    private lateinit var switchSettingsAuto: SwitchMaterial
    private lateinit var seekSettingsTemp: SeekBar
    private lateinit var txtSettingsTempValue: TextView

    private lateinit var btnBackSettings: MaterialButton
    private lateinit var btnResetZone: MaterialButton
    private lateinit var btnResetAll: MaterialButton

    private var isUpdatingFromFirebase = false

    private val database = FirebaseDatabase.getInstance(
        "https://smartfarmapp-65ac8-default-rtdb.asia-southeast1.firebasedatabase.app/"
    )

    private var zoneListener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        selectedZone = getSharedPreferences("SMART_FARM", MODE_PRIVATE)
            .getString("selected_zone", "A") ?: "A"

        txtSettingsZone = findViewById(R.id.txtSettingsZone)
        btnSettingsZoneA = findViewById(R.id.btnSettingsZoneA)
        btnSettingsZoneB = findViewById(R.id.btnSettingsZoneB)

        switchSettingsAuto = findViewById(R.id.switchSettingsAuto)
        seekSettingsTemp = findViewById(R.id.seekSettingsTemp)
        txtSettingsTempValue = findViewById(R.id.txtSettingsTempValue)

        btnBackSettings = findViewById(R.id.btnBackSettings)
        btnResetZone = findViewById(R.id.btnResetZone)
        btnResetAll = findViewById(R.id.btnResetAll)

        btnBackSettings.setOnClickListener {
            finish()
        }

        btnSettingsZoneA.setOnClickListener {
            selectedZone = "A"
            saveSelectedZone()
            addLog("Cài đặt chuyển sang Khu A")
            listenCurrentZone()
        }

        btnSettingsZoneB.setOnClickListener {
            selectedZone = "B"
            saveSelectedZone()
            addLog("Cài đặt chuyển sang Khu B")
            listenCurrentZone()
        }

        btnResetZone.setOnClickListener {
            resetCurrentZone()
        }

        btnResetAll.setOnClickListener {
            resetAllZones()
        }

        setupControlListeners()
        listenCurrentZone()
    }

    override fun onResume() {
        super.onResume()
        selectedZone = getSharedPreferences("SMART_FARM", MODE_PRIVATE)
            .getString("selected_zone", "A") ?: "A"
        listenCurrentZone()
    }

    override fun onPause() {
        super.onPause()
        removeZoneListener()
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

    private fun listenCurrentZone() {
        removeZoneListener()
        listeningZone = selectedZone

        val ref = zoneRef()

        zoneListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val auto = snapshot.child("control")
                    .child("auto")
                    .getValue(Boolean::class.java) ?: false

                val threshold = snapshot.child("control")
                    .child("temp_threshold")
                    .getValue(Int::class.java) ?: 30

                updateUI(auto, threshold)
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(
                    this@SettingsActivity,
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

    private fun updateUI(auto: Boolean, threshold: Int) {
        isUpdatingFromFirebase = true

        txtSettingsZone.text = "Đang cấu hình: Khu $selectedZone"
        switchSettingsAuto.isChecked = auto
        seekSettingsTemp.progress = threshold
        txtSettingsTempValue.text = "Ngưỡng nhiệt độ: $threshold°C"

        updateZoneButtons()

        isUpdatingFromFirebase = false
    }

    private fun setupControlListeners() {
        switchSettingsAuto.setOnCheckedChangeListener { _, isChecked ->
            if (isUpdatingFromFirebase) return@setOnCheckedChangeListener

            controlRef().child("auto").setValue(isChecked)
                .addOnSuccessListener {
                    addLog("${if (isChecked) "Bật" else "Tắt"} Auto mode Khu $selectedZone từ Cài đặt")
                }
        }

        seekSettingsTemp.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                txtSettingsTempValue.text = "Ngưỡng nhiệt độ: $progress°C"

                if (fromUser && !isUpdatingFromFirebase) {
                    controlRef().child("temp_threshold").setValue(progress)
                        .addOnSuccessListener {
                            addLog("Đổi ngưỡng Khu $selectedZone thành $progress°C từ Cài đặt")
                        }
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}

            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    private fun resetCurrentZone() {
        val resetData = mapOf<String, Any>(
            "control/auto" to false,
            "control/fan" to false,
            "control/led" to false,
            "control/buzzer" to false,
            "control/temp_threshold" to 30,
            "sensor/temperature" to 25,
            "sensor/humidity" to 70,
            "stats/fan_on_count" to 0,
            "stats/alert_count" to 0,
            "status/level" to "safe",
            "status/message" to "Khu $selectedZone đang an toàn",
            "status/updated_at" to currentTime()
        )

        zoneRef().updateChildren(resetData)
            .addOnSuccessListener {
                addLog("Reset dữ liệu Khu $selectedZone")
                Toast.makeText(this, "Đã reset Khu $selectedZone", Toast.LENGTH_SHORT).show()
            }
    }

    private fun resetAllZones() {
        val updates = mapOf<String, Any>(
            "zones/A/control/auto" to false,
            "zones/A/control/fan" to false,
            "zones/A/control/led" to false,
            "zones/A/control/buzzer" to false,
            "zones/A/control/temp_threshold" to 30,
            "zones/A/sensor/temperature" to 25,
            "zones/A/sensor/humidity" to 70,
            "zones/A/stats/fan_on_count" to 0,
            "zones/A/stats/alert_count" to 0,
            "zones/A/status/level" to "safe",
            "zones/A/status/message" to "Khu A đang an toàn",
            "zones/A/status/updated_at" to currentTime(),

            "zones/B/control/auto" to false,
            "zones/B/control/fan" to false,
            "zones/B/control/led" to false,
            "zones/B/control/buzzer" to false,
            "zones/B/control/temp_threshold" to 30,
            "zones/B/sensor/temperature" to 25,
            "zones/B/sensor/humidity" to 70,
            "zones/B/stats/fan_on_count" to 0,
            "zones/B/stats/alert_count" to 0,
            "zones/B/status/level" to "safe",
            "zones/B/status/message" to "Khu B đang an toàn",
            "zones/B/status/updated_at" to currentTime(),

            "selected_zone" to "A"
        )

        database.getReference("smart_farm").updateChildren(updates)
            .addOnSuccessListener {
                selectedZone = "A"
                saveSelectedZone()
                addLog("Reset toàn bộ hệ thống")
                Toast.makeText(this, "Đã reset toàn bộ app", Toast.LENGTH_SHORT).show()
                listenCurrentZone()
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

    private fun updateZoneButtons() {
        if (selectedZone == "A") {
            btnSettingsZoneA.setBackgroundColor(Color.parseColor("#1B5E20"))
            btnSettingsZoneA.setTextColor(Color.WHITE)

            btnSettingsZoneB.setBackgroundColor(Color.parseColor("#C8E6C9"))
            btnSettingsZoneB.setTextColor(Color.parseColor("#1B5E20"))
        } else {
            btnSettingsZoneB.setBackgroundColor(Color.parseColor("#1B5E20"))
            btnSettingsZoneB.setTextColor(Color.WHITE)

            btnSettingsZoneA.setBackgroundColor(Color.parseColor("#C8E6C9"))
            btnSettingsZoneA.setTextColor(Color.parseColor("#1B5E20"))
        }
    }
}