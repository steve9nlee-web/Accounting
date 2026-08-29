package com.accounting.quote.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class QuoteRow(
    val id: Long,
    val date: String,
    val quoteNo: String,
    val customer: String,
    val service: String,      // Run Locally | n8n | Web Hosting
    val category: String,
    val timeSpend: Double,    // hours
    val backup: String,       // Yes | No
    val plan: String,         // One-Off | Yearly
    val unitPrice: Double,
    val qty: Double,
    val amount: Double,
)

class Db(context: Context) : SQLiteOpenHelper(context, "quotation.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE quote_rows (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                date TEXT NOT NULL,
                quote_no TEXT NOT NULL,
                customer TEXT NOT NULL,
                service TEXT NOT NULL,
                category TEXT NOT NULL,
                time_spend REAL NOT NULL,
                backup TEXT NOT NULL,
                plan TEXT NOT NULL,
                unit_price REAL NOT NULL,
                qty REAL NOT NULL,
                amount REAL NOT NULL
            )"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun insert(r: QuoteRow): Long = writableDatabase.insert("quote_rows", null, ContentValues().apply {
        put("date", r.date)
        put("quote_no", r.quoteNo)
        put("customer", r.customer)
        put("service", r.service)
        put("category", r.category)
        put("time_spend", r.timeSpend)
        put("backup", r.backup)
        put("plan", r.plan)
        put("unit_price", r.unitPrice)
        put("qty", r.qty)
        put("amount", r.amount)
    })

    fun all(): List<QuoteRow> {
        val out = mutableListOf<QuoteRow>()
        readableDatabase.rawQuery("SELECT * FROM quote_rows ORDER BY id", null).use { c ->
            while (c.moveToNext()) {
                out.add(
                    QuoteRow(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        date = c.getString(c.getColumnIndexOrThrow("date")),
                        quoteNo = c.getString(c.getColumnIndexOrThrow("quote_no")),
                        customer = c.getString(c.getColumnIndexOrThrow("customer")),
                        service = c.getString(c.getColumnIndexOrThrow("service")),
                        category = c.getString(c.getColumnIndexOrThrow("category")),
                        timeSpend = c.getDouble(c.getColumnIndexOrThrow("time_spend")),
                        backup = c.getString(c.getColumnIndexOrThrow("backup")),
                        plan = c.getString(c.getColumnIndexOrThrow("plan")),
                        unitPrice = c.getDouble(c.getColumnIndexOrThrow("unit_price")),
                        qty = c.getDouble(c.getColumnIndexOrThrow("qty")),
                        amount = c.getDouble(c.getColumnIndexOrThrow("amount")),
                    )
                )
            }
        }
        return out
    }

    fun delete(id: Long) {
        writableDatabase.delete("quote_rows", "id=?", arrayOf(id.toString()))
    }

    fun nextQuoteNo(datePart: String): String {
        readableDatabase.rawQuery(
            "SELECT COUNT(DISTINCT quote_no) FROM quote_rows WHERE quote_no LIKE ?",
            arrayOf("Q$datePart-%")
        ).use { c ->
            c.moveToFirst()
            return "Q$datePart-%03d".format(c.getInt(0) + 1)
        }
    }
}
