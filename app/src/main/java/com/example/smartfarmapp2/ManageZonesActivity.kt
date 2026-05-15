package com.example.smartfarmapp2

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.database.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ManageZonesActivity : AppCompatActivity() {

    private lateinit var edtZoneId: TextInputEditText
    private lateinit var edtZoneName: TextInputEditText

    private lateinit var btnAddZone: MaterialButton
    private lateinit var btnBackManageZones: MaterialButton

    private lateinit var recyclerZones: RecyclerView
    private lateinit var adapter: ZoneAdapter

    private val zoneList = mutableListOf<ZoneModel>()
    private var selectedZone = "A"

    private val database = FirebaseDatabase.getInstance(
        "https://smartfarmapp-65ac8-default-rtdb.asia-southeast1.firebasedatabase.app/"
    )

    private val zonesRef = database.getReference("smart_farm")
        .child("zones")

    private var zonesListener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_manage_zones)

        selectedZone = getSharedPreferences("SMART_FARM", MODE_PRIVATE)
            .getString("selected_zone", "A") ?: "A"

        initViews()
        setupRecycler()
        setupButtons()
        listenZones()
    }

    override fun onDestroy() {
        super.onDestroy()

        zonesListener?.let {
            zonesRef.removeEventListener(it)
        }
    }

    private fun initViews() {
        edtZoneId = findViewById(R.id.edtZoneId)
        edtZoneName = findViewById(R.id.edtZoneName)

        btnAddZone = findViewById(R.id.btnAddZone)
        btnBackManageZones = findViewById(R.id.btnBackManageZones)

        recyclerZones = findViewById(R.id.recyclerZones)
    }

    private fun setupRecycler() {
        adapter = ZoneAdapter(
            zones = zoneList,
            getSelectedZone = { selectedZone },
            onSelect = { zone ->
                selectZone(zone)
            },
            onDelete = { zone ->
                showDeleteDialog(zone)
            }
        )

        recyclerZones.layoutManager = LinearLayoutManager(this)
        recyclerZones.adapter = adapter
    }

    private fun setupButtons() {
        btnBackManageZones.setOnClickListener {
            finish()
        }

        btnAddZone.setOnClickListener {
            addNewZone()
        }
    }

    private fun listenZones() {
        zonesListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                zoneList.clear()

                for (zoneSnap in snapshot.children) {
                    val id = zoneSnap.key ?: continue

                    val name = zoneSnap.child("name")
                        .getValue(String::class.java) ?: "Khu $id"

                    val temp = zoneSnap.child("sensor")
                        .child("temperature")
                        .getValue(Int::class.java) ?: 0

                    val humidity = zoneSnap.child("sensor")
                        .child("humidity")
                        .getValue(Int::class.java) ?: 0

                    zoneList.add(
                        ZoneModel(
                            id = id,
                            name = name,
                            temperature = temp,
                            humidity = humidity
                        )
                    )
                }

                zoneList.sortBy { it.id }
                adapter.notifyDataSetChanged()
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(
                    this@ManageZonesActivity,
                    "Lỗi Firebase: ${error.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        zonesRef.addValueEventListener(zonesListener!!)
    }

    private fun addNewZone() {
        val zoneId = edtZoneId.text.toString()
            .trim()
            .uppercase()

        val zoneNameInput = edtZoneName.text.toString()
            .trim()

        if (zoneId.isEmpty()) {
            Toast.makeText(this, "Nhập mã khu", Toast.LENGTH_SHORT).show()
            return
        }

        if (!zoneId.matches(Regex("^[A-Z0-9_]{1,10}$"))) {
            Toast.makeText(
                this,
                "Mã khu chỉ gồm chữ, số hoặc dấu _",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val finalName = if (zoneNameInput.isEmpty()) {
            "Khu $zoneId"
        } else {
            zoneNameInput
        }

        zonesRef.child(zoneId)
            .get()
            .addOnSuccessListener {
                if (it.exists()) {
                    Toast.makeText(
                        this,
                        "Khu $zoneId đã tồn tại",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@addOnSuccessListener
                }

                val data = hashMapOf<String, Any>(
                    "name" to finalName,

                    "hardware_enabled" to false,

                    "sensor/temperature" to 25,
                    "sensor/humidity" to 70,

                    "control/auto" to false,
                    "control/fan" to false,
                    "control/led" to false,
                    "control/buzzer" to false,
                    "control/temp_threshold" to 30,

                    "status/level" to "safe",
                    "status/message" to "$finalName đang an toàn",
                    "status/updated_at" to currentTime(),

                    "stats/alert_count" to 0,
                    "stats/fan_on_count" to 0
                )

                zonesRef.child(zoneId)
                    .updateChildren(data)
                    .addOnSuccessListener {
                        addLog("Thêm khu mới: $finalName ($zoneId)")

                        edtZoneId.setText("")
                        edtZoneName.setText("")

                        Toast.makeText(
                            this,
                            "Đã thêm $finalName",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    .addOnFailureListener { error ->
                        Toast.makeText(
                            this,
                            "Lỗi thêm khu: ${error.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            }
    }

    private fun selectZone(zone: ZoneModel) {
        selectedZone = zone.id

        getSharedPreferences("SMART_FARM", MODE_PRIVATE)
            .edit()
            .putString("selected_zone", selectedZone)
            .apply()

        database.getReference("smart_farm")
            .child("selected_zone")
            .setValue(selectedZone)

        addLog("Chọn khu đang sử dụng: ${zone.name} (${zone.id})")

        adapter.notifyDataSetChanged()

        Toast.makeText(
            this,
            "Đã chọn ${zone.name}",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun showDeleteDialog(zone: ZoneModel) {
        if (zone.id == "A" || zone.id == "B") {
            Toast.makeText(
                this,
                "Không thể xóa Khu A/B vì đang gắn ESP32",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Xóa khu")
            .setMessage("Bạn chắc chắn muốn xóa ${zone.name}?")
            .setPositiveButton("Xóa") { _, _ ->
                deleteZone(zone)
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun deleteZone(zone: ZoneModel) {
        zonesRef.child(zone.id)
            .removeValue()
            .addOnSuccessListener {
                addLog("Xóa khu: ${zone.name} (${zone.id})")

                if (selectedZone == zone.id) {
                    selectedZone = "A"

                    getSharedPreferences("SMART_FARM", MODE_PRIVATE)
                        .edit()
                        .putString("selected_zone", "A")
                        .apply()

                    database.getReference("smart_farm")
                        .child("selected_zone")
                        .setValue("A")
                }

                Toast.makeText(
                    this,
                    "Đã xóa ${zone.name}",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .addOnFailureListener { error ->
                Toast.makeText(
                    this,
                    "Lỗi xóa khu: ${error.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun addLog(action: String) {
        val logData = mapOf(
            "zone" to "SYSTEM",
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
}