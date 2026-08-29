package com.accounting.quote.excel

import android.content.Context
import com.accounting.quote.db.Db
import java.io.File

/**
 * Exports every saved quotation row to a single Quotations.xlsx workbook —
 * one row per line item, with a TOTAL row (live SUM formula) at the bottom.
 */
object Book {

    const val FILE_NAME = "Quotations.xlsx"

    fun dir(context: Context): File =
        File(context.getExternalFilesDir(null), "Quotations").apply { mkdirs() }

    fun export(context: Context, db: Db): File {
        val x = Xlsx("Quotations")
        x.header(
            "Date", "Quote No", "Customer",
            "Service (Run Locally / n8n / Web Hosting)", "Category",
            "Time Spend (hrs)", "Backup Service", "One-Off / Yearly",
            "Unit Price", "Qty", "Amount"
        )
        for (r in db.all()) {
            x.row(
                r.date, r.quoteNo, r.customer,
                r.service, r.category,
                r.timeSpend, r.backup, r.plan,
                r.unitPrice, r.qty, r.amount
            )
        }
        x.totalRow("TOTAL", listOf(10))   // SUM over the Amount column
        val file = File(dir(context), FILE_NAME)
        x.writeTo(file)
        return file
    }
}
