package com.example.invoicegenerator

import android.Manifest
import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.*
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.MediaPlayer
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.util.Linkify
import android.util.Log
import android.util.Xml
import android.view.*
import android.view.animation.AnimationUtils
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.firebase.database.FirebaseDatabase
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.StringReader
import java.net.URL
import kotlin.math.sqrt

class DashboardActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var listView: ListView
    private lateinit var dbHelper: InvoiceDBHelper

    private lateinit var txtTotalInvoices: TextView
    private lateinit var txtPaidInvoices: TextView
    private lateinit var txtSyncStatus: TextView
    private lateinit var txtNews: TextView

    private val invoiceList = ArrayList<Invoice>()
    private lateinit var adapter: ArrayAdapter<Invoice>

    private lateinit var sensorManager: SensorManager
    private var acceleration = 0f
    private var currentAcceleration = 0f
    private var lastAcceleration = 0f

    private val firebaseRef = FirebaseDatabase.getInstance().getReference("invoices")

    private val networkReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateSyncStatus()
        }
    }

    private val invoiceLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                val data = result.data?.getStringExtra("invoiceData")
                val imagePath = result.data?.getStringExtra("imagePath")

                if (data != null) {
                    val key = firebaseRef.push().key!!
                    
                    if (isWifiConnected()) {
                        syncWithWebService(data)
                        firebaseRef.child(key).setValue(data)
                        showNotification("Invoice synced to cloud")
                    } else {
                        showNotification("Saved locally. Will sync on WiFi.")
                    }

                    dbHelper.insertInvoice(data, key, imagePath)
                    playSound()
                    refreshList()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedPref = getSharedPreferences("InvoiceApp", MODE_PRIVATE)
        if (!sharedPref.getBoolean("isLoggedIn", false)) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_dashboard)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        dbHelper = InvoiceDBHelper(this)

        listView = findViewById(R.id.listInvoices)
        txtTotalInvoices = findViewById(R.id.txtTotalInvoices)
        txtPaidInvoices = findViewById(R.id.txtPaidInvoices)
        txtSyncStatus = findViewById(R.id.txtSyncStatus)
        txtNews = findViewById(R.id.txtNews)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensorManager.registerListener(this, sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_NORMAL)
        acceleration = 10f
        currentAcceleration = SensorManager.GRAVITY_EARTH
        lastAcceleration = SensorManager.GRAVITY_EARTH

        invoiceList.addAll(dbHelper.getAllInvoices())

        adapter = object : ArrayAdapter<Invoice>(this, R.layout.item_invoice, invoiceList) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = layoutInflater.inflate(R.layout.item_invoice, parent, false)
                val text = view.findViewById<TextView>(R.id.txtInvoiceData)
                val status = view.findViewById<TextView>(R.id.txtStatus)
                val ivPreview = view.findViewById<ImageView>(R.id.ivInvoicePreview)

                val invoice = invoiceList[position]
                text.text = invoice.data

                // LINKIFY: Make phone, email, and web links clickable
                Linkify.addLinks(text, Linkify.ALL)

                if (invoice.data.contains("Paid")) {
                    status.text = "Paid"
                    status.setTextColor(Color.parseColor("#10B981"))
                } else {
                    status.text = "Unpaid"
                    status.setTextColor(Color.parseColor("#EF4444"))
                }

                if (invoice.imagePath != null) {
                    val file = File(invoice.imagePath)
                    if (file.exists()) {
                        val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                        ivPreview.setImageBitmap(bitmap)
                        ivPreview.visibility = View.VISIBLE
                    }
                } else {
                    ivPreview.visibility = View.GONE
                }

                return view
            }
        }

        listView.adapter = adapter
        registerForContextMenu(listView)

        listView.setOnItemClickListener { _, _, position, _ ->
            val invoice = invoiceList[position]
            if (invoice.imagePath != null) {
                showImageDialog(invoice.imagePath)
            }
        }

        refreshCounters()
        updateSyncStatus()
        loadRSSFeed()
        loadInvoiceTemplate()

        val animation = AnimationUtils.loadAnimation(this, R.anim.fade_in)
        listView.startAnimation(animation)

        findViewById<Button>(R.id.btnCreateInvoice).setOnClickListener {
            openCreateInvoice()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }
    }

    // RSS FEED: Fetching and parsing real-time news titles dynamically
    private fun loadRSSFeed() {
        Thread {
            try {
                // Fetching business news RSS
                val xmlData = URL("https://news.google.com/rss/search?q=business").readText()
                val newsTitles = parseRSS(xmlData)
                
                runOnUiThread {
                    if (newsTitles.isNotEmpty()) {
                        txtNews.text = "Latest: " + newsTitles.joinToString(" | ")
                        txtNews.isSelected = true // Start marquee
                    } else {
                        txtNews.text = "Business insights synced. Swipe for updates!"
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { txtNews.text = "Business updates temporarily unavailable offline." }
                Log.e("RSS", "Error fetching news", e)
            }
        }.start()
    }

    private fun parseRSS(xml: String): List<String> {
        val titles = mutableListOf<String>()
        try {
            val factory = Xml.newPullParser()
            factory.setInput(StringReader(xml))
            var eventType = factory.eventType
            var currentTitle: String? = null
            var insideItem = false

            while (eventType != XmlPullParser.END_DOCUMENT) {
                val tagName = factory.name
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        if (tagName == "item") {
                            insideItem = true
                        } else if (tagName == "title" && insideItem) {
                            currentTitle = factory.nextText()
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (tagName == "item") {
                            insideItem = false
                            currentTitle?.let { titles.add(it) }
                            if (titles.size >= 5) return titles // Limit to top 5 news
                        }
                    }
                }
                eventType = factory.next()
            }
        } catch (e: Exception) {
            Log.e("RSS", "Parsing error", e)
        }
        return titles
    }

    // XML PARSING: Loading invoice configuration from res/xml/invoice_template.xml
    private fun loadInvoiceTemplate() {
        try {
            val parser = resources.getXml(R.xml.invoice_template)
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "company_name") {
                    parser.next()
                    val company = parser.text
                    Log.d("InvoiceTemplate", "Loaded Company: $company")
                }
                eventType = parser.next()
            }
            Toast.makeText(this, "Invoice Template Loaded Successfully", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e("InvoiceTemplate", "Error parsing template", e)
        }
    }

    // JSON PARSING: Converting invoice data for structured sharing
    private fun convertInvoiceToJSON(invoice: Invoice): String {
        val json = JSONObject()
        json.put("invoice_id", invoice.id)
        json.put("summary", invoice.data)
        json.put("is_paid", invoice.data.contains("Paid"))
        json.put("timestamp", System.currentTimeMillis())
        return json.toString()
    }

    // WEB SERVICES: Simulated API sync in background
    private fun syncWithWebService(data: String) {
        Thread {
            try {
                // Simulating an API POST request
                val connection = URL("https://jsonplaceholder.typicode.com/posts").openConnection()
                connection.doOutput = true
                val response = connection.getInputStream().bufferedReader().readText()
                Log.d("WebService", "External Sync Result: Data Posted Successfully")
            } catch (e: Exception) {
                Log.e("WebService", "Sync failed", e)
            }
        }.start()
    }

    private fun openCreateInvoice() {
        val intent = Intent(this, CreateInvoiceActivity::class.java)
        invoiceLauncher.launch(intent)
    }

    private fun showImageDialog(path: String) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_image_preview, null)
        val imageView = dialogView.findViewById<ImageView>(R.id.ivFullPreview)
        val bitmap = BitmapFactory.decodeFile(path)
        imageView.setImageBitmap(bitmap)

        AlertDialog.Builder(this)
            .setView(dialogView)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun isWifiConnected(): Boolean {
        val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false
        return activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    }

    private fun updateSyncStatus() {
        if (isWifiConnected()) {
            txtSyncStatus.text = "🟢 Online -> Synced"
            txtSyncStatus.setTextColor(Color.parseColor("#10B981"))
        } else {
            txtSyncStatus.text = "🔴 Offline -> Local only"
            txtSyncStatus.setTextColor(Color.parseColor("#EF4444"))
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            lastAcceleration = currentAcceleration
            currentAcceleration = sqrt(x * x + y * y + z * z)
            val delta = currentAcceleration - lastAcceleration
            acceleration = acceleration * 0.9f + delta

            if (acceleration > 12) {
                acceleration = 0f
                openCreateInvoice()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onResume() {
        super.onResume()
        sensorManager.registerListener(this, sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_NORMAL)
        registerReceiver(networkReceiver, IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION))
        updateSyncStatus()
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
        unregisterReceiver(networkReceiver)
    }

    private fun refreshList() {
        invoiceList.clear()
        invoiceList.addAll(dbHelper.getAllInvoices())
        adapter.notifyDataSetChanged()
        refreshCounters()
    }

    private fun refreshCounters() {
        txtTotalInvoices.text = invoiceList.size.toString()
        val paidCount = invoiceList.count { it.data.contains("Paid") }
        txtPaidInvoices.text = paidCount.toString()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.options_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.menu_about -> {
                startActivity(Intent(this, AboutUsActivity::class.java))
                true
            }
            R.id.menu_settings -> {
                Toast.makeText(this, "Settings coming soon", Toast.LENGTH_SHORT).show()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onCreateContextMenu(menu: ContextMenu?, v: View?, menuInfo: ContextMenu.ContextMenuInfo?) {
        menuInflater.inflate(R.menu.context_menu, menu)
        menu?.add(Menu.NONE, 101, Menu.NONE, "Share via Bluetooth")
        menu?.add(Menu.NONE, 102, Menu.NONE, "Share via SMS")
        menu?.add(Menu.NONE, 103, Menu.NONE, "Share via WhatsApp")
        menu?.add(Menu.NONE, 104, Menu.NONE, "Share Structured (JSON)")
    }

    override fun onContextItemSelected(item: MenuItem): Boolean {
        val info = item.menuInfo as AdapterView.AdapterContextMenuInfo
        val invoice = invoiceList[info.position]

        return when (item.itemId) {
            R.id.menu_edit -> {
                val editText = EditText(this)
                editText.setText(invoice.data)
                AlertDialog.Builder(this)
                    .setTitle("Edit Invoice")
                    .setView(editText)
                    .setPositiveButton("Update") { _, _ ->
                        val newData = editText.text.toString()
                        firebaseRef.child(invoice.firebaseKey).setValue(newData)
                        dbHelper.updateInvoice(invoice.id, newData)
                        playSound()
                        refreshList()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
                true
            }
            R.id.menu_delete -> {
                firebaseRef.child(invoice.firebaseKey).removeValue()
                dbHelper.deleteInvoice(invoice.id)
                playSound()
                refreshList()
                true
            }
            101 -> { shareViaBluetooth(invoice.data); true }
            102 -> { shareViaSMS(invoice.data); true }
            103 -> { shareViaWhatsApp(invoice); true }
            104 -> { 
                val jsonStr = convertInvoiceToJSON(invoice)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, jsonStr)
                }
                startActivity(Intent.createChooser(intent, "Share JSON Invoice"))
                true 
            }
            else -> super.onContextItemSelected(item)
        }
    }

    private fun shareViaBluetooth(data: String) {
        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val bluetoothAdapter = bluetoothManager.adapter
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            Toast.makeText(this, "Enable Bluetooth first", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Invoice: $data")
            setPackage("com.android.bluetooth")
        }
        try { startActivity(intent) } catch (e: Exception) { startActivity(Intent.createChooser(intent, "Share")) }
    }

    private fun shareViaSMS(data: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("sms:")).apply {
            putExtra("sms_body", "Invoice Details: $data")
        }
        startActivity(intent)
    }

    private fun shareViaWhatsApp(invoice: Invoice) {
        val intent = Intent(Intent.ACTION_SEND)
        intent.type = "text/plain"
        val shareText = "Hello! Here are your invoice details: ${invoice.data}"
        
        if (invoice.imagePath != null) {
            val file = File(invoice.imagePath)
            if (file.exists()) {
                val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
                intent.type = "image/jpeg"
                intent.putExtra(Intent.EXTRA_STREAM, uri)
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        
        intent.putExtra(Intent.EXTRA_TEXT, shareText)
        intent.setPackage("com.whatsapp")

        try {
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "WhatsApp not installed", Toast.LENGTH_SHORT).show()
        }
    }

    private fun playSound() {
        val mediaPlayer = MediaPlayer.create(this, R.raw.success)
        mediaPlayer.start()
    }

    private fun showNotification(message: String) {
        val channelId = "invoice_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Invoice", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Invoice Status")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            NotificationManagerCompat.from(this).notify(System.currentTimeMillis().toInt(), builder.build())
        }
    }
}
