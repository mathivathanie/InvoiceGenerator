package com.example.invoicegenerator

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.util.*

class CreateInvoiceActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_invoice)

        val etDueDate = findViewById<EditText>(R.id.etDueDate)
        val etTime = findViewById<EditText>(R.id.etTime)
        val btnGenerate = findViewById<Button>(R.id.btnGenerate)
        val progressBar = findViewById<ProgressBar>(R.id.progressBar)

        // ✅ DATE PICKER
        etDueDate.setOnClickListener {

            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            val datePicker = DatePickerDialog(this,
                { _, selectedYear, selectedMonth, selectedDay ->
                    etDueDate.setText("$selectedDay/${selectedMonth + 1}/$selectedYear")
                },
                year, month, day)

            datePicker.show()
        }

        // ✅ TIME PICKER
        etTime.setOnClickListener {

            val calendar = Calendar.getInstance()
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            val minute = calendar.get(Calendar.MINUTE)

            val timePicker = TimePickerDialog(this,
                { _, selectedHour, selectedMinute ->
                    etTime.setText("$selectedHour:$selectedMinute")
                },
                hour, minute, true)

            timePicker.show()
        }

        // ✅ PROGRESS BAR + GENERATE BUTTON
        btnGenerate.setOnClickListener {

            progressBar.visibility = View.VISIBLE

            btnGenerate.postDelayed({
                progressBar.visibility = View.GONE
                Toast.makeText(this, "QR Code Generated", Toast.LENGTH_SHORT).show()
            }, 2000)
        }
    }
}
