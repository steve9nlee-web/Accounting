package com.accounting.gl

import com.accounting.gl.db.ApArEntry
import com.accounting.gl.ui.BookActivity
import com.accounting.gl.ui.Form
import com.accounting.gl.ui.Row
import com.accounting.gl.ui.money
import com.accounting.gl.ui.today

/**
 * Captures Accounts Payable (supplier invoices) and Accounts Receivable
 * (customer invoices) and records them in one AP/AR book.
 */
class ApArActivity : BookActivity() {
    override val screenTitle = "AP / AR Book"

    override fun loadRows(): Pair<List<Row>, String> {
        val entries = db.apar()
        val rows = entries.map {
            Row("${it.date}  [${it.type}]  ${it.party}",
                "Inv ${it.invoiceNo} · ${it.description} · due ${it.dueDate} · ${it.status}",
                money(it.amount))
        }
        val ap = entries.filter { it.type == "AP" }.sumOf { it.amount }
        val ar = entries.filter { it.type == "AR" }.sumOf { it.amount }
        return rows to "AP ${money(ap)}   AR ${money(ar)}   TOTAL ${money(ap + ar)}"
    }

    override fun onAdd() {
        val f = Form(this)
        val type = f.spinner("Type", listOf("AP — Accounts Payable (we owe)", "AR — Accounts Receivable (owed to us)"))
        val date = f.text("Date (yyyy-mm-dd)", today())
        val party = f.text("Supplier / Customer name")
        val inv = f.text("Invoice no.")
        val desc = f.text("Description")
        val due = f.text("Due date (yyyy-mm-dd)")
        val status = f.spinner("Status", listOf("Open", "Partially Paid", "Paid"))
        val amount = f.number("Amount")
        f.show("Capture AP / AR") {
            val amt = amount.text.toString().toDoubleOrNull()
            if (party.text.isBlank() || amt == null || amt <= 0) {
                toast("Party and a positive amount are required"); return@show false
            }
            db.addApAr(ApArEntry(0, date.text.toString().trim(),
                if (type.selectedItemPosition == 0) "AP" else "AR",
                party.text.toString().trim(), inv.text.toString().trim(),
                desc.text.toString().trim(), due.text.toString().trim(),
                status.selectedItem.toString(), amt))
            refresh(); true
        }
    }
}
