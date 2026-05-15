package com.example.smartfarmapp2

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.card.MaterialCardView
import com.google.firebase.database.*

class ProfileActivity : AppCompatActivity() {

    private lateinit var txtUserName: TextView
    private lateinit var txtUserEmail: TextView
    private lateinit var txtUserPhone: TextView

    private lateinit var txtSystemSummary: TextView
    private lateinit var txtZoneAStatus: TextView
    private lateinit var txtZoneBStatus: TextView

    private lateinit var cardZoneA: MaterialCardView
    private lateinit var cardZoneB: MaterialCardView

    private lateinit var txtXaozhinAI: TextView
    private lateinit var txtEditProfile: TextView
    private lateinit var txtSettings: TextView
    private lateinit var txtManageZones: TextView
    private lateinit var txtActivityLog: TextView
    private lateinit var txtLogout: TextView

    private val database = FirebaseDatabase.getInstance(
        "https://smartfarmapp-65ac8-default-rtdb.asia-southeast1.firebasedatabase.app/"
    )

    private var farmListener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        txtUserName = findViewById(R.id.txtUserName)
        txtUserEmail = findViewById(R.id.txtUserEmail)
        txtUserPhone = findViewById(R.id.txtUserPhone)

        txtSystemSummary = findViewById(R.id.txtSystemSummary)
        txtZoneAStatus = findViewById(R.id.txtZoneAStatus)
        txtZoneBStatus = findViewById(R.id.txtZoneBStatus)

        cardZoneA = findViewById(R.id.cardZoneA)
        cardZoneB = findViewById(R.id.cardZoneB)

        txtXaozhinAI = findViewById(R.id.txtXaozhinAI)
        txtEditProfile = findViewById(R.id.txtEditProfile)
        txtSettings = findViewById(R.id.txtSettings)
        txtManageZones = findViewById(R.id.txtManageZones)
        txtActivityLog = findViewById(R.id.txtActivityLog)
        txtLogout = findViewById(R.id.txtLogout)

        txtXaozhinAI.setOnClickListener {
            startActivity(Intent(this, AIChatActivity::class.java))
        }

        txtEditProfile.setOnClickListener {
            startActivity(Intent(this, EditProfileActivity::class.java))
        }

        txtSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        txtManageZones.setOnClickListener {
            startActivity(Intent(this, ManageZonesActivity::class.java))
        }

        txtActivityLog.setOnClickListener {
            startActivity(Intent(this, ActivityLogActivity::class.java))
        }

        txtLogout.setOnClickListener {
            getSharedPreferences("SMART_FARM", MODE_PRIVATE)
                .edit()
                .clear()
                .apply()

            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }

        setupNavigation()
        listenProfileData()
    }

    override fun onDestroy() {
        super.onDestroy()

        farmListener?.let {
            database.getReference("smart_farm").removeEventListener(it)
        }
    }

    private fun listenProfileData() {
        val ref = database.getReference("smart_farm")

        farmListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val userSnapshot = snapshot.child("users").child("admin")

                val name = userSnapshot.child("name")
                    .getValue(String::class.java) ?: "Trần Thành Nhân"

                val email = userSnapshot.child("email")
                    .getValue(String::class.java) ?: "tranthanhnhan@example.com"

                val phone = userSnapshot.child("phone")
                    .getValue(String::class.java) ?: "0901234567"

                txtUserName.text = name
                txtUserEmail.text = email
                txtUserPhone.text = phone

                val zoneA = snapshot.child("zones").child("A")
                val zoneB = snapshot.child("zones").child("B")

                updateZoneStatus("A", zoneA, txtZoneAStatus, cardZoneA)
                updateZoneStatus("B", zoneB, txtZoneBStatus, cardZoneB)

                val totalZones = snapshot.child("zones").childrenCount.toInt()

                val dangerCount = snapshot.child("zones").children.count {
                    it.child("status").child("level").getValue(String::class.java) == "danger"
                }

                val warningCount = snapshot.child("zones").children.count {
                    it.child("status").child("level").getValue(String::class.java) == "warning"
                }

                txtSystemSummary.text = when {
                    dangerCount > 0 -> "⚠️ Tổng số khu: $totalZones\nCó $dangerCount khu đang nguy hiểm. Cần xử lý ngay."
                    warningCount > 0 -> "🟠 Tổng số khu: $totalZones\nCó $warningCount khu cần theo dõi."
                    else -> "✅ Tổng số khu: $totalZones\nTất cả khu vực đang hoạt động ổn định."
                }
            }

            override fun onCancelled(error: DatabaseError) {
                txtSystemSummary.text = "Lỗi Firebase: ${error.message}"
            }
        }

        ref.addValueEventListener(farmListener!!)
    }

    private fun updateZoneStatus(
        zoneName: String,
        snapshot: DataSnapshot,
        textView: TextView,
        card: MaterialCardView
    ) {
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

        val level = snapshot.child("status")
            .child("level")
            .getValue(String::class.java) ?: "safe"

        val levelText = when (level) {
            "danger" -> "Nguy hiểm"
            "warning" -> "Cảnh báo"
            else -> "An toàn"
        }

        val color = when (level) {
            "danger" -> "#D32F2F"
            "warning" -> "#F57C00"
            else -> "#43A047"
        }

        card.setStrokeColor(Color.parseColor(color))

        textView.text =
            "Khu $zoneName - $levelText\n" +
                    "Nhiệt độ: ${temp}°C | Độ ẩm: ${humidity}%\n" +
                    "Auto: ${if (auto) "ON" else "OFF"}\n" +
                    "Quạt: ${if (fan) "ON" else "OFF"} | LED: ${if (led) "ON" else "OFF"} | Còi: ${if (buzzer) "ON" else "OFF"}"
    }

    private fun setupNavigation() {
        val bottomNavigation = findViewById<BottomNavigationView>(R.id.bottomNavigation)
        bottomNavigation.selectedItemId = R.id.nav_profile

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

                R.id.nav_alerts -> {
                    startActivity(Intent(this, AlertsActivity::class.java))
                    finish()
                    true
                }

                R.id.nav_profile -> true

                else -> false
            }
        }
    }
}