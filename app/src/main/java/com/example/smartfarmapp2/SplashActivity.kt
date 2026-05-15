package com.example.smartfarmapp2

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.database.FirebaseDatabase

class SplashActivity : AppCompatActivity() {

    private val database = FirebaseDatabase.getInstance(
        "https://smartfarmapp-65ac8-default-rtdb.asia-southeast1.firebasedatabase.app/"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        createFirebaseStructure()

        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }, 2000)
    }

    private fun createFirebaseStructure() {
        val data = mapOf(
            "selected_zone" to "A",
            "zones" to mapOf(
                "A" to mapOf(
                    "name" to "Khu A",
                    "sensor" to mapOf(
                        "temperature" to 40,
                        "humidity" to 79
                    ),
                    "control" to mapOf(
                        "auto" to false,
                        "fan" to false,
                        "led" to false,
                        "buzzer" to false,
                        "temp_threshold" to 30
                    ),
                    "stats" to mapOf(
                        "fan_on_count" to 0,
                        "alert_count" to 0
                    )
                ),
                "B" to mapOf(
                    "name" to "Khu B",
                    "sensor" to mapOf(
                        "temperature" to 35,
                        "humidity" to 82
                    ),
                    "control" to mapOf(
                        "auto" to false,
                        "fan" to false,
                        "led" to false,
                        "buzzer" to false,
                        "temp_threshold" to 30
                    ),
                    "stats" to mapOf(
                        "fan_on_count" to 0,
                        "alert_count" to 0
                    )
                )
            )
        )

        database.getReference("smart_farm")
            .setValue(data)
            .addOnSuccessListener {
                Log.d("FIREBASE_INIT", "Tạo cấu trúc Firebase thành công")
            }
            .addOnFailureListener {
                Log.e("FIREBASE_INIT", "Lỗi tạo Firebase: ${it.message}")
            }
    }
}