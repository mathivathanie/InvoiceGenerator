package com.example.invoicegenerator

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class LoginActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        val loginBtn = findViewById<Button>(R.id.loginButton)

        loginBtn.setOnClickListener {

            val builder = androidx.appcompat.app.AlertDialog.Builder(this)
            builder.setTitle("Login Successful")
            builder.setMessage("Welcome to Invoice Generator")
            builder.setPositiveButton("OK") { _, _ ->
                val intent = Intent(this, DashboardActivity::class.java)
                startActivity(intent)
            }
            builder.setNegativeButton("Cancel", null)
            builder.show()
        }
        val sharedPref = getSharedPreferences("InvoiceApp", MODE_PRIVATE)
        val editor = sharedPref.edit()
        editor.putBoolean("isLoggedIn", true)
        editor.apply()

    }
}
