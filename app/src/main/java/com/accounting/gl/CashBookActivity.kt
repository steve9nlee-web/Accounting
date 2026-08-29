package com.accounting.gl

import com.accounting.gl.db.CashEntry
import com.accounting.gl.ui.BookActivity
import com.accounting.gl.ui.Form
import com.accounting.gl.ui.Row
import com.accounting.gl.ui.money
import com.accounting.gl.ui.today

class CashBookActivity : BookActivity() {
    override val screenTitle = "Cash Book — Expenses"

    override fun loadRows(): Pair<List<Row>, String> {
        val entries = db.cashEntries()
        val rows = entries.map {
            Row("${it.date}  ${it.payee}", "${it.refNo} · ${it.description} · A/C ${it.accountCode} · ${it.method}",
                money(it.amount))
        }
        return rows to "TOTAL: ${money(entries.sumOf { it.amount })}"
    }

    override fun onAdd() {
        val expenseAccounts = db.accounts().filter { it.type == "Expense" }
        val f = Form(this)
        val date = f.text("Date (yyyy-mm-dd)", today())
        val ref = f.text("Reference no.")
        val payee = f.text("Paid to (payee)")
        val desc = f.text("Description")
        val account = f.spinner("Expense account", expenseAccounts.map { "${it.code} ${it.name}" })
        val method = f.spinner("Payment method", listOf("Cash", "Bank Transfer", "Cheque", "Mobile Money", "Card"))
        val amount = f.number("Amount")
        f.show("New Expense") {
            val amt = amount.text.toString().toDoubleOrNull()
            if (payee.text.isBlank() || amt == null || amt <= 0) {
                toast("Payee and a positive amount are required"); return@show false
            }
            if (expenseAccounts.isEmpty()) { toast("Add an expense account first"); return@show false }
            db.addCash(CashEntry(0, date.text.toString().trim(), ref.text.toString().trim(),
                payee.text.toString().trim(), desc.text.toString().trim(),
                expenseAccounts[account.selectedItemPosition].code,
                method.selectedItem.toString(), amt))
            refresh(); true
        }
    }
}
