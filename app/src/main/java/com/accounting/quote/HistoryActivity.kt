package com.accounting.quote

import android.annotation.SuppressLint
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.accounting.quote.db.Db
import com.accounting.quote.db.QuoteRow
import com.accounting.quote.excel.Book

class HistoryActivity : AppCompatActivity() {

    private lateinit var db: Db
    private lateinit var list: ListView
    private lateinit var header: TextView
    private var rows: List<QuoteRow> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)
        db = Db(this)
        list = findViewById(R.id.list)
        header = findViewById(R.id.header)

        list.setOnItemLongClickListener { _, _, position, _ ->
            val row = rows[position]
            AlertDialog.Builder(this)
                .setTitle("Delete row?")
                .setMessage("${row.quoteNo} · ${row.service} · ${MainActivity.money(row.amount)}")
                .setPositiveButton("Delete") { _, _ ->
                    db.delete(row.id)
                    Book.export(this, db)
                    refresh()
                }
                .setNegativeButton("Cancel", null)
                .show()
            true
        }
        refresh()
    }

    @SuppressLint("SetTextI18n")
    private fun refresh() {
        rows = db.all()
        header.text = "Saved rows: ${rows.size} · Grand total: ${MainActivity.money(rows.sumOf { it.amount })}\n" +
            "(long-press a row to delete)"
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, rows.map { r ->
            "${r.quoteNo} · ${r.date} · ${r.customer.ifEmpty { "-" }}\n" +
                "${r.service} · ${r.category.ifEmpty { "-" }} · ${r.timeSpend} hrs · Backup: ${r.backup} · ${r.plan}\n" +
                "${MainActivity.money(r.unitPrice)} × ${MainActivity.trim(r.qty)} = ${MainActivity.money(r.amount)}"
        })
    }
}
