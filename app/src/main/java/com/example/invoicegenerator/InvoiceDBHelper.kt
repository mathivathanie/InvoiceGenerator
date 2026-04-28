package com.example.invoicegenerator

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Invoice(
    val id: Int,
    val data: String,
    val firebaseKey: String,
    val imagePath: String? = null
)

class InvoiceDBHelper(context: Context) :
    SQLiteOpenHelper(context, "InvoiceDB", null, 3) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE invoices (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "data TEXT, " +
                    "firebaseKey TEXT, " +
                    "imagePath TEXT)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE invoices ADD COLUMN imagePath TEXT")
        }
    }

    fun insertInvoice(data: String, firebaseKey: String, imagePath: String? = null) {
        val db = writableDatabase
        val values = ContentValues()
        values.put("data", data)
        values.put("firebaseKey", firebaseKey)
        values.put("imagePath", imagePath)
        db.insert("invoices", null, values)
        db.close()
    }

    fun updateInvoice(id: Int, newData: String, imagePath: String? = null) {
        val db = writableDatabase
        val values = ContentValues()
        values.put("data", newData)
        if (imagePath != null) {
            values.put("imagePath", imagePath)
        }
        db.update("invoices", values, "id=?", arrayOf(id.toString()))
        db.close()
    }

    fun deleteInvoice(id: Int) {
        val db = writableDatabase
        db.delete("invoices", "id=?", arrayOf(id.toString()))
        db.close()
    }

    fun getAllInvoices(): ArrayList<Invoice> {
        val list = ArrayList<Invoice>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM invoices", null)

        while (cursor.moveToNext()) {
            list.add(
                Invoice(
                    id = cursor.getInt(0),
                    data = cursor.getString(1),
                    firebaseKey = cursor.getString(2),
                    imagePath = cursor.getString(3)
                )
            )
        }

        cursor.close()
        db.close()
        return list
    }
}