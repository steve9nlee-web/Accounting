package com.accounting.gl

import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import com.accounting.gl.db.BankTxn
import com.accounting.gl.pdf.StatementParser
import com.accounting.gl.ui.BookActivity
import com.accounting.gl.ui.Row
import com.accounting.gl.ui.money
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Bank Reconciliation.
 *
 * The + button uploads a bank statement PDF. Transactions are extracted from
 * the PDF and auto-matched against the Cash Book and Journal by amount
 * (a bank debit matches a recorded expense of the same value). Tap any
 * transaction to toggle Matched/Unmatched manually.
 */
class BankRecActivity : BookActivity() {
    override val screenTitle = "Bank Reconciliation"

    private val pickPdf =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) importStatement(uri)
        }

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        adapter.onClick = { pos ->
            val txns = db.bankTxns()
            if (pos in txns.indices) {
                val t = txns[pos]
                db.setMatched(t.id, t.matched != 1)
                refresh()
            }
        }
    }

    override fun loadRows(): Pair<List<Row>, String> {
        val txns = db.bankTxns()
        val rows = txns.map {
            Row("${it.date}  ${if (it.matched == 1) "✓ Matched" else "✗ Unmatched"}",
                "${it.description} · ${it.statement}", money(it.amount))
        }
        val matched = txns.count { it.matched == 1 }
        return rows to if (txns.isEmpty())
            "Tap + to upload a bank statement PDF"
        else
            "$matched of ${txns.size} matched · Statement total ${money(txns.sumOf { it.amount })}"
    }

    override fun onAdd() {
        pickPdf.launch(arrayOf("application/pdf"))
    }

    private fun importStatement(uri: Uri) {
        toast("Reading statement…")
        CoroutineScope(Dispatchers.IO).launch {
            val result = try {
                val name = "Statement ${com.accounting.gl.ui.today()}"
                val txns = StatementParser.parse(this@BankRecActivity, uri, name)
                if (txns.isEmpty()) "No transactions recognized in this PDF"
                else {
                    // Auto-match by amount against cash book and journal records.
                    val bookAmounts = (db.cashEntries().map { it.amount } +
                        db.journalLines().flatMap { listOf(it.debit, it.credit) })
                        .filter { it > 0 }.toMutableList()
                    var matched = 0
                    for (t in txns) {
                        val hit = bookAmounts.indexOfFirst { abs(it - abs(t.amount)) < 0.005 }
                        val isMatched = hit >= 0
                        if (isMatched) { bookAmounts.removeAt(hit); matched++ }
                        db.addBankTxn(BankTxn(0, t.statement, t.date, t.description, t.amount,
                            if (isMatched) 1 else 0))
                    }
                    "Imported ${txns.size} transactions, auto-matched $matched"
                }
            } catch (e: Exception) {
                "Failed to read PDF: ${e.message}"
            }
            withContext(Dispatchers.Main) { toast(result); refresh() }
        }
    }
}
