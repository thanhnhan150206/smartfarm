package com.example.smartfarmapp2

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.database.FirebaseDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EditProfileActivity : AppCompatActivity() {

    private lateinit var edtEditName: TextInputEditText
    private lateinit var edtEditEmail: TextInputEditText
    private lateinit var edtEditPhone: TextInputEditText

    private lateinit var btnSaveProfile: MaterialButton
    private lateinit var btnBackEditProfile: MaterialButton

    private val database = FirebaseDatabase.getInstance(
        "https://smartfarmapp-65ac8-default-rtdb.asia-southeast1.firebasedatabase.app/"
    )

    private val userRef = database.getReference("smart_farm")
        .child("users")
        .child("admin")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_profile)

        edtEditName = findViewById(R.id.edtEditName)
        edtEditEmail = findViewById(R.id.edtEditEmail)
        edtEditPhone = findViewById(R.id.edtEditPhone)

        btnSaveProfile = findViewById(R.id.btnSaveProfile)
        btnBackEditProfile = findViewById(R.id.btnBackEditProfile)

        loadUserData()

        btnSaveProfile.setOnClickListener {
            saveUserData()
        }

        btnBackEditProfile.setOnClickListener {
            finish()
        }
    }

    private fun loadUserData() {
        userRef.get().addOnSuccessListener { snapshot ->
            edtEditName.setText(
                snapshot.child("name").getValue(String::class.java) ?: "Trần Thành Nhân"
            )

            edtEditEmail.setText(
                snapshot.child("email").getValue(String::class.java) ?: "tranthanhnhan@example.com"
            )

            edtEditPhone.setText(
                snapshot.child("phone").getValue(String::class.java) ?: "0901234567"
            )
        }
    }

    private fun saveUserData() {
        val name = edtEditName.text.toString().trim()
        val email = edtEditEmail.text.toString().trim()
        val phone = edtEditPhone.text.toString().trim()

        if (name.isEmpty() || email.isEmpty() || phone.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show()
            return
        }

        val updates = mapOf<String, Any>(
            "name" to name,
            "email" to email,
            "phone" to phone
        )

        userRef.updateChildren(updates)
            .addOnSuccessListener {
                addLog("Cập nhật hồ sơ người dùng")
                Toast.makeText(this, "Đã lưu hồ sơ", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Lỗi lưu hồ sơ: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun addLog(action: String) {
        val time = SimpleDateFormat("HH:mm:ss dd/MM/yyyy", Locale.getDefault()).format(Date())

        val logData = mapOf(
            "zone" to "SYSTEM",
            "action" to action,
            "time" to time
        )

        database.getReference("smart_farm")
            .child("logs")
            .push()
            .setValue(logData)
    }
}