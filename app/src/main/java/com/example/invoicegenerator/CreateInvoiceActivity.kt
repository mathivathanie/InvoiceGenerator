package com.example.invoicegenerator

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream
import java.util.*

class CreateInvoiceActivity : AppCompatActivity() {

    private var imagePath: String? = null
    private lateinit var ivProof: ImageView

    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val bitmap = result.data?.extras?.get("data") as? Bitmap
            if (bitmap != null) {
                ivProof.setImageBitmap(bitmap)
                imagePath = saveImageToInternalStorage(bitmap)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_invoice)

        val etDueDate = findViewById<EditText>(R.id.etDueDate)
        val etTime = findViewById<EditText>(R.id.etTime)
        val btnGenerate = findViewById<Button>(R.id.btnGenerate)
        val btnCapture = findViewById<Button>(R.id.btnCapture)
        ivProof = findViewById(R.id.ivProof)
        val progressBar = findViewById<ProgressBar>(R.id.progressBar)

        // CAMERA CAPTURE
        btnCapture.setOnClickListener {
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            cameraLauncher.launch(intent)
        }

        // DATE PICKER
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

        // TIME PICKER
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

        // PROGRESS BAR + GENERATE BUTTON
        btnGenerate.setOnClickListener {
            progressBar.visibility = View.VISIBLE
            btnGenerate.postDelayed({
                progressBar.visibility = View.GONE
                val amount = findViewById<EditText>(R.id.etAmount).text.toString()
                val client = findViewById<EditText>(R.id.etClient).text.toString()

                val resultIntent = Intent()
                resultIntent.putExtra("invoiceData", "Invoice - ₹$amount - $client - Unpaid")
                resultIntent.putExtra("imagePath", imagePath)
                setResult(RESULT_OK, resultIntent)
                finish()
            }, 2000)
        }
    }

    private fun saveImageToInternalStorage(bitmap: Bitmap): String {
        val fileName = "invoice_${System.currentTimeMillis()}.jpg"
        val file = File(filesDir, fileName)
        FileOutputStream(file).use {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)
        }
        return file.absolutePath
    }
}
