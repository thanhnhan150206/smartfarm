package com.example.smartfarmapp2

import android.graphics.Color
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.firebase.database.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ActivityLogActivity : AppCompatActivity() {

    private lateinit var txtLogFilterStatus: TextView
    private lateinit var txtLog: TextView

    private lateinit var btnBackLog: MaterialButton
    private lateinit var btnLogAll: MaterialButton
    private lateinit var btnLogZoneA: MaterialButton
    private lateinit var btnLogZoneB: MaterialButton
    private lateinit var btnDemoLog: MaterialButton
    private lateinit var btnClearLog: MaterialButton

    private var currentFilter = "ALL"

    private val database = FirebaseDatabase.getInstance(
        "https://smartfarmapp-65ac8-default-rtdb.asia-southeast1.firebasedatabase.app/"
    )

    private val logsRef = database.getReference("smart_farm").child("logs")
    private var logListener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_log)

        txtLogFilterStatus = findViewById(R.id.txtLogFilterStatus)
        txtLog = findViewById(R.id.txtLog)

        btnBackLog = findViewById(R.id.btnBackLog)
        btnLogAll = findViewById(R.id.btnLogAll)
        btnLogZoneA = findViewById(R.id.btnLogZoneA)
        btnLogZoneB = findViewById(R.id.btnLogZoneB)
        btnDemoLog = findViewById(R.id.btnDemoLog)
        btnClearLog = findViewById(R.id.btnClearLog)

        btnBackLog.setOnClickListener {
            finish()
        }

        btnLogAll.setOnClickListener {
            currentFilter = "ALL"
            updateFilterButtons()
            listenLogs()
        }

        btnLogZoneA.setOnClickListener {
            currentFilter = "A"
            updateFilterButtons()
            listenLogs()
        }

        btnLogZoneB.setOnClickListener {
            currentFilter = "B"
            updateFilterButtons()
            listenLogs()
        }

        btnDemoLog.setOnClickListener {
            createDemoLog()
        }

        btnClearLog.setOnClickListener {
            clearLogs()
        }

        updateFilterButtons()
        listenLogs()
    }

    override fun onDestroy() {
        super.onDestroy()
        logListener?.let {
            logsRef.removeEventListener(it)
        }
    }

    private fun listenLogs() {
        logListener?.let {
            logsRef.removeEventListener(it)
        }

        logListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    txtLog.text = "Chưa có dữ liệu"
                    return
                }

                val logs = mutableListOf<String>()

                for (child in snapshot.children) {
                    val zone = child.child("zone").getValue(String::class.java) ?: "SYSTEM"
                    val action = child.child("action").getValue(String::class.java) ?: "Không có nội dung"
                    val time = child.child("time").getValue(String::class.java) ?: "Không rõ thời gian"

                    if (currentFilter == "ALL" || currentFilter == zone) {
                        logs.add("[$time]\nKhu: $zone\n$action\n")
                    }
                }

                if (logs.isEmpty()) {
                    txtLog.text = "Không có log phù hợp"
                } else {
                    txtLog.text = logs.reversed().joinToString("\n----------------------\n")
                }
            }

            override fun onCancelled(error: DatabaseError) {
                txtLog.text = "Lỗi đọc log: ${error.message}"
            }
        }

        logsRef.addValueEventListener(logListener!!)
    }

    private fun createDemoLog() {
        val zone = if (currentFilter == "ALL") "A" else currentFilter
        val time = SimpleDateFormat("HH:mm:ss dd/MM/yyyy", Locale.getDefault()).format(Date())

        val data = mapOf(
            "zone" to zone,
            "action" to "Tạo log demo cho Khu $zone",
            "time" to time
        )

        logsRef.push().setValue(data)
            .addOnSuccessListener {
                Toast.makeText(this, "Đã tạo log demo", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Lỗi tạo log", Toast.LENGTH_SHORT).show()
            }
    }

    private fun clearLogs() {
        logsRef.removeValue()
            .addOnSuccessListener {
                txtLog.text = "Chưa có dữ liệu"
                Toast.makeText(this, "Đã xóa toàn bộ log", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Lỗi xóa log", Toast.LENGTH_SHORT).show()
            }
    }

    private fun updateFilterButtons() {
        txtLogFilterStatus.text = when (currentFilter) {
            "A" -> "Đang xem: Khu A"
            "B" -> "Đang xem: Khu B"
            else -> "Đang xem: Tất cả"
        }

        setButtonInactive(btnLogAll)
        setButtonInactive(btnLogZoneA)
        setButtonInactive(btnLogZoneB)

        when (currentFilter) {
            "A" -> setButtonActive(btnLogZoneA)
            "B" -> setButtonActive(btnLogZoneB)
            else -> setButtonActive(btnLogAll)
        }
    }

    private fun setButtonActive(button: MaterialButton) {
        button.setBackgroundColor(Color.parseColor("#1B5E20"))
        button.setTextColor(Color.WHITE)
    }

    private fun setButtonInactive(button: MaterialButton) {
        button.setBackgroundColor(Color.parseColor("#C8E6C9"))
        button.setTextColor(Color.parseColor("#1B5E20"))
    }
}