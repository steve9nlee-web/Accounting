package com.accounting.gl

import com.accounting.gl.db.JournalLine
import com.accounting.gl.ui.BookActivity
import com.accounting.gl.ui.Form
import com.accounting.gl.ui.Row
import com.accounting.gl.ui.money
import com.accounting.gl.ui.today

class JournalActivity : BookActivity() {
    override val screenTitle = "Journal Entries"

    override fun loadRows(): Pair<List<Row>, String> {
        val lines = db.journalLines()
        val rows = lines.map {
            val side = if (it.debit != 0.0) "DR ${money(it.debit)}" else "CR ${money(it.credit)}"
            Row("${it.date}  ${it.refNo}", "${it.description} · A/C ${it.accountCode}", side)
        }
        val dr = lines.sumOf { it.debit }
        val cr = lines.sumOf { it.credit }
        return rows to "TOTAL   DR ${money(dr)}   CR ${money(cr)}"
    }

    override fun onAdd() {
        val accounts = db.accounts()
        if (accounts.isEmpty()) { toast("Add accounts first"); return }
        val names = accounts.map { "${it.code} ${it.name}" }
        val f = Form(this)
        val date = f.text("Date (yyyy-mm-dd)", today())
        val ref = f.text("Reference no.")
        val desc = f.text("Description / narration")
        val debitAc = f.spinner("Debit account", names)
        val creditAc = f.spinner("Credit account", names)
        val amount = f.number("Amount")
        f.show("New Journal Entry") {
            val amt = amount.text.toString().toDoubleOrNull()
            if (amt == null || amt <= 0) { toast("A positive amount is required"); return@show false }
            if (debitAc.selectedItemPosition == creditAc.selectedItemPosition) {
                toast("Debit and credit accounts must differ"); return@show false
            }
            val d = date.text.toString().trim(); val r = ref.text.toString().trim()
            val n = desc.text.toString().trim()
            // Double entry: one debit line, one credit line, always balanced.
            db.addJournal(JournalLine(0, d, r, n, accounts[debitAc.selectedItemPosition].code, amt, 0.0))
            db.addJournal(JournalLine(0, d, r, n, accounts[creditAc.selectedItemPosition].code, 0.0, amt))
            refresh(); true
        }
    }
}
