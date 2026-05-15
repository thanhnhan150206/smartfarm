package com.example.smartfarmapp2

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText

class RegisterActivity : AppCompatActivity() {

    private lateinit var edtFullName: TextInputEditText
    private lateinit var edtRegisterEmail: TextInputEditText
    private lateinit var edtPhone: TextInputEditText
    private lateinit var edtRegisterPassword: TextInputEditText
    private lateinit var edtConfirmPassword: TextInputEditText
    private lateinit var btnRegister: MaterialButton
    private lateinit var txtBackToLogin: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        edtFullName = findViewById(R.id.edtFullName)
        edtRegisterEmail = findViewById(R.id.edtRegisterEmail)
        edtPhone = findViewById(R.id.edtPhone)
        edtRegisterPassword = findViewById(R.id.edtRegisterPassword)
        edtConfirmPassword = findViewById(R.id.edtConfirmPassword)
        btnRegister = findViewById(R.id.btnRegister)
        txtBackToLogin = findViewById(R.id.txtBackToLogin)

        txtBackToLogin.setOnClickListener {
            finish()
        }

        btnRegister.setOnClickListener {
            validateRegister()
        }
    }

    private fun validateRegister() {
        val fullName = edtFullName.text.toString().trim()
        val email = edtRegisterEmail.text.toString().trim()
        val phone = edtPhone.text.toString().trim()
        val password = edtRegisterPassword.text.toString().trim()
        val confirmPassword = edtConfirmPassword.text.toString().trim()

        if (fullName.isEmpty()) {
            edtFullName.error = "Vui lòng nhập họ tên"
            edtFullName.requestFocus()
            return
        }

        if (email.isEmpty()) {
            edtRegisterEmail.error = "Vui lòng nhập email"
            edtRegisterEmail.requestFocus()
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            edtRegisterEmail.error = "Email không hợp lệ"
            edtRegisterEmail.requestFocus()
            return
        }

        if (phone.isEmpty()) {
            edtPhone.error = "Vui lòng nhập số điện thoại"
            edtPhone.requestFocus()
            return
        }

        if (phone.length < 10) {
            edtPhone.error = "Số điện thoại không hợp lệ"
            edtPhone.requestFocus()
            return
        }

        if (password.isEmpty()) {
            edtRegisterPassword.error = "Vui lòng nhập mật khẩu"
            edtRegisterPassword.requestFocus()
            return
        }

        if (password.length < 6) {
            edtRegisterPassword.error = "Mật khẩu phải từ 6 ký tự"
            edtRegisterPassword.requestFocus()
            return
        }

        if (confirmPassword.isEmpty()) {
            edtConfirmPassword.error = "Vui lòng xác nhận mật khẩu"
            edtConfirmPassword.requestFocus()
            return
        }

        if (password != confirmPassword) {
            edtConfirmPassword.error = "Mật khẩu xác nhận không khớp"
            edtConfirmPassword.requestFocus()
            return
        }

        // ✅ Thành công
        Toast.makeText(this, "Đăng ký thành công 🎉", Toast.LENGTH_SHORT).show()

        // 👉 Quay về Login
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}