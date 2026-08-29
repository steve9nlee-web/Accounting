package com.accounting.gl.excel

import android.content.Context
import com.accounting.gl.db.Db
import java.io.File

/**
 * Builds the five GL workbooks from the local database. Each book is one
 * .xlsx file: header row, one row per record, and a TOTAL row at the bottom
 * with live SUM() formulas over the money columns.
 */
object Books {

    const val ACCOUNTS = "GL_Accounts_Structure.xlsx"
    const val CASH_BOOK = "GL_Cash_Book.xlsx"
    const val JOURNAL = "GL_Journal_Entries.xlsx"
    const val AP_AR = "GL_AP_AR_Book.xlsx"
    const val BANK_REC = "GL_Bank_Reconciliation.xlsx"

    val ALL = listOf(ACCOUNTS, CASH_BOOK, JOURNAL, AP_AR, BANK_REC)

    fun dir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "GL").apply { mkdirs() }

    /** Regenerates every workbook and returns the files. */
    fun exportAll(context: Context, db: Db): List<File> {
        val out = dir(context)

        val accounts = Xlsx("Accounts Structure")
        accounts.header("Code", "Account Name", "Type", "Description")
        val accountList = db.accounts()
        for (a in accountList) accounts.row(a.code, a.name, a.type, a.description)
        accounts.row("", "", "", "")
        accounts.row("Total Accounts: ${accountList.size}", "", "", "")
        accounts.writeTo(File(out, ACCOUNTS))

        val cash = Xlsx("Cash Book")
        cash.header("Date", "Ref No", "Payee", "Description", "Account", "Payment Method", "Amount")
        for (e in db.cashEntries()) cash.row(e.date, e.refNo, e.payee, e.description, e.accountCode, e.method, e.amount)
        cash.totalRow("TOTAL", listOf(6))
        cash.writeTo(File(out, CASH_BOOK))

        val journal = Xlsx("Journal Entries")
        journal.header("Date", "Ref No", "Description", "Account", "Debit", "Credit")
        for (l in db.journalLines()) journal.row(l.date, l.refNo, l.description, l.accountCode,
            if (l.debit != 0.0) l.debit else null, if (l.credit != 0.0) l.credit else null)
        journal.totalRow("TOTAL", listOf(4, 5))
        journal.writeTo(File(out, JOURNAL))

        val apar = Xlsx("AP AR Book")
        apar.header("Date", "Type", "Party", "Invoice No", "Description", "Due Date", "Status", "Amount")
        for (e in db.apar()) apar.row(e.date, e.type, e.party, e.invoiceNo, e.description, e.dueDate, e.status, e.amount)
        apar.totalRow("TOTAL", listOf(7))
        apar.writeTo(File(out, AP_AR))

        val rec = Xlsx("Bank Reconciliation")
        rec.header("Statement", "Date", "Description", "Amount", "Status")
        val txns = db.bankTxns()
        for (t in txns) rec.row(t.statement, t.date, t.description, t.amount,
            if (t.matched == 1) "Matched" else "Unmatched")
        rec.totalRow("TOTAL", listOf(3))
        // Summary block under the total.
        val matched = txns.filter { it.matched == 1 }.sumOf { it.amount }
        val unmatched = txns.filter { it.matched != 1 }.sumOf { it.amount }
        rec.row("", "", "Matched total", matched, "")
        rec.row("", "", "Unmatched total", unmatched, "")
        rec.writeTo(File(out, BANK_REC))

        return ALL.map { File(out, it) }
    }
}
