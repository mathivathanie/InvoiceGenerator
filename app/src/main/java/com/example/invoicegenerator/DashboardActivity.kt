package com.example.invoicegenerator

import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.*
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar

class DashboardActivity : AppCompatActivity() {

    private lateinit var invoiceText: TextView
    private var isPaid = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        invoiceText = findViewById(R.id.tvInvoiceItem)
        invoiceText.isLongClickable = true
        registerForContextMenu(invoiceText)

        val createBtn = findViewById<Button>(R.id.btnCreateInvoice)
        createBtn.setOnClickListener {
            val intent = Intent(this, CreateInvoiceActivity::class.java)
            startActivity(intent)
        }

        val popupBtn = findViewById<Button>(R.id.btnPopup)

        popupBtn.setOnClickListener { view ->
            val popup = PopupMenu(this, view)
            popup.menuInflater.inflate(R.menu.popup_menu, popup.menu)

            popup.setOnMenuItemClickListener {
                when (it.itemId) {
                    R.id.menu_mark_paid -> {
                        isPaid = true
                        invoiceText.text = "Invoice #001 - Paid"
                        showNotification("Invoice marked as Paid")
                        true
                    }
                    R.id.menu_mark_unpaid -> {
                        isPaid = false
                        invoiceText.text = "Invoice #001 - Unpaid"
                        true
                    }
                    else -> false
                }
            }
            popup.show()
        }
    }

    // ✅ OPTIONS MENU (3 dots)
    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.options_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.menu_settings -> true
            R.id.menu_about -> true
            else -> super.onOptionsItemSelected(item)
        }
    }

    // ✅ CONTEXT MENU (Long Press)
    override fun onCreateContextMenu(
        menu: ContextMenu?,
        v: View?,
        menuInfo: ContextMenu.ContextMenuInfo?
    ) {
        super.onCreateContextMenu(menu, v, menuInfo)
        menuInflater.inflate(R.menu.context_menu, menu)
    }

    override fun onContextItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.menu_new -> true
            R.id.menu_edit -> true
            R.id.menu_delete -> {
                invoiceText.text = "No invoices available"
                true
            }
            else -> super.onContextItemSelected(item)
        }
    }


}
